package com.healthdiary.app.data.fonts

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.text.font.FontFamily
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.zip.ZipException

data class FontFace(val id: String, val name: String, val style: String, val reading: Boolean, val url: String,
    val sha256: String, val size: Long, val license: String, val source: String, val script: String, val asset: String, val preview: String)
data class FontDownload(val progress: Int = -1, val error: String? = null)

/** Downloaded font files live in filesDir, not evictable cacheDir. */
class FontRepository private constructor(private val context: Context) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val changes = MutableStateFlow(0)
    val downloads = MutableStateFlow<Map<String, FontDownload>>(emptyMap())
    val faces: List<FontFace> by lazy {
        val json = JSONArray(context.assets.open("fonts/catalog.json").bufferedReader().use { it.readText() })
        (0 until json.length()).map { i -> json.getJSONObject(i).let {
            FontFace(it.getString("id"), it.getString("name"), it.getString("style"), it.optBoolean("reading"),
                it.optString("url"), it.getString("sha256"), it.getLong("size"), it.getString("license"),
                it.getString("source"), it.optString("script"), it.optString("asset"), it.optString("preview"))
        } }
    }
    private val root = File(context.filesDir, "font-library").apply { mkdirs() }
    private val customNames = context.getSharedPreferences("imported_font_names", Context.MODE_PRIVATE)
    private val locks = ConcurrentHashMap<String, Mutex>()
    private val loaded = ConcurrentHashMap<String, Typeface>()
    private val client = OkHttpClient.Builder().connectTimeout(25, TimeUnit.SECONDS).readTimeout(90, TimeUnit.SECONDS).build()
    fun file(id: String): File {
        val safe = id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        // Preserve revisioned downloads after their catalog entries leave the APK.
        if (!id.startsWith("local_") && faces.none { it.id == id }) {
            root.listFiles().orEmpty().filter { it.isFile && fontIdFromFileName(it.name) == safe }
                .maxByOrNull { it.lastModified() }?.let { return it }
        }
        val revision = if (id.startsWith("local_")) "" else faces.firstOrNull { it.id == id }?.sha256?.take(12)?.let { "_" + it }.orEmpty()
        return File(root, safe + revision + ".ttf")
    }
    fun ready(id: String): Boolean = id == "system" || BundledFonts.resource(id) != null || file(id).isFile
    fun typeface(id: String): Typeface? = when {
        id == "system" -> null
        else -> BundledFonts.bundledTypeface(context, id) ?: loaded[id] ?: if (id.startsWith("local_")) loadLocalCached(id) else null
    }
    fun family(id: String): FontFamily = BundledFonts.family(id) ?: typeface(id)?.let { FontFamily(it) } ?: FontFamily.Default
    fun refresh(id: String) {
        scope.launch {
            if (id == "system") return@launch
            if (BundledFonts.resource(id) != null) {
                runCatching {
                    BundledFonts.bundledTypeface(context, id)?.let { face ->
                        loaded[id] = face
                        changes.update { it + 1 }
                    }
                }
                return@launch
            }
            val face = faces.firstOrNull { it.id == id }
            if (face?.asset?.isNotBlank() == true && !ready(id)) obtain(id)
            else if (loadCached(id) != null) changes.update { it + 1 }
        }
    }
    private fun state(id: String, status: FontDownload?) = synchronized(downloads) {
        downloads.value = downloads.value.toMutableMap().apply { if (status == null) remove(id) else put(id, status) }
    }
    suspend fun obtain(id: String): Result<Typeface> = withContext(Dispatchers.IO) {
        BundledFonts.bundledTypeface(context, id)?.let { return@withContext Result.success(it) }
        locks.getOrPut(id) { Mutex() }.withLock {
            runCatching {
                loaded[id]?.let { return@runCatching it }
                val face = faces.first { it.id == id }
                val target = file(id)
                if (!target.isFile) {
                    state(id, FontDownload(0))
                    val temporary = File(root, id + ".part")
                    try {
                        if (face.asset.isNotBlank()) context.assets.open(face.asset).use { input -> temporary.outputStream().use { input.copyTo(it) } }
                        else {
                            require(face.url.startsWith("https://"))
                            client.newCall(Request.Builder().url(face.url).build()).execute().use { response ->
                                check(response.isSuccessful) { "下载失败 · HTTP ${response.code}" }
                                val body = response.body ?: error("字体文件为空")
                                body.byteStream().use { input -> temporary.outputStream().use { output ->
                                    val buffer = ByteArray(32768); var count = 0L; var last = -1
                                    while (true) {
                                        val n = input.read(buffer); if (n < 0) break
                                        output.write(buffer, 0, n); count += n
                                        check(count <= face.size + 1024) { "文件大小不匹配" }
                                        val progress = (100L * count / face.size.coerceAtLeast(1)).toInt().coerceIn(0, 99)
                                        if (progress != last) { state(id, FontDownload(progress)); last = progress }
                                    }
                                } }
                            }
                        }
                        val digest = MessageDigest.getInstance("SHA-256")
                        temporary.inputStream().use { input -> val buf = ByteArray(32768); while (true) { val n = input.read(buf); if (n < 0) break; digest.update(buf, 0, n) } }
                        check(digest.digest().joinToString("") { "%02x".format(it) } == face.sha256) { "文件校验失败 · 请重试" }
                        Typeface.createFromFile(temporary) // Validate before committing.
                        check(temporary.renameTo(target)) { "字体保存失败" }
                    } finally { temporary.delete() }
                }
                val font = Typeface.createFromFile(target); loaded[id] = font
                state(id, null); changes.update { it + 1 }; font
            }.onFailure { state(id, FontDownload(error = it.message ?: "字体下载失败 · 请重试")) }
        }
    }
    private fun queryUriDisplayName(uri: Uri): String {
        val fromCursor = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
        return cleanFontDisplayName(fromCursor ?: uri.lastPathSegment)
    }

    fun customName(id: String): String? =
        customNames.getString(id, null)?.trim()?.takeIf { it.isNotEmpty() }

    fun displayName(id: String): String =
        customName(id) ?: if (id.startsWith("local_")) "已导入 · ${id.takeLast(8)}" else "已保留 · $id"

    suspend fun renameImportedFont(id: String, name: String): Result<Unit> = withContext(Dispatchers.IO) {
        val cleaned = name.trim().take(32)
        if (cleaned.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("字体名称不能为空"))
        }
        runCatching {
            customNames.edit().putString(id, cleaned).apply()
            changes.update { it + 1 }
        }
    }

    suspend fun importFont(uri: Uri, customName: String? = null): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val temp = File.createTempFile("import-", ".part", root)
            var extracted: File? = null
            var extractedName = ""
            try {
                val input = context.contentResolver.openInputStream(uri) ?: error("无法读取所选文件")
                input.use { copyFontImport(it, temp) }
                val source = if (isFontArchive(temp)) {
                    val fontFile = File.createTempFile("import-", ".part", root)
                    extracted = fontFile
                    try {
                        extractedName = unpackFontImport(temp, fontFile)
                    } catch (error: ZipException) {
                        throw IllegalArgumentException("无法读取 ZIP，请检查压缩包是否损坏", error)
                    }
                    fontFile
                } else temp
                val font = Typeface.Builder(source).build() ?: error("无法读取字体，请选择有效的 TTF 或 OTF 文件")
                val digest = MessageDigest.getInstance("SHA-256")
                source.inputStream().use { input ->
                    val buffer = ByteArray(32768)
                    while (true) {
                        ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        digest.update(buffer, 0, count)
                    }
                }
                val id = "local_" + digest.digest().joinToString("") { "%02x".format(it) }.take(20)
                val preferredName = cleanFontDisplayName(customName)
                    .ifEmpty { extractedName }
                    .ifEmpty { queryUriDisplayName(uri) }
                locks.getOrPut(id) { Mutex() }.withLock {
                    if (!ready(id)) check(source.renameTo(file(id))) { "字体保存失败" }
                    if (preferredName.isNotEmpty() && (customName != null || customName(id) == null)) {
                        customNames.edit().putString(id, preferredName).apply()
                    }
                    loaded[id] = font
                    changes.update { it + 1 }
                }
                id
            } finally {
                extracted?.delete()
                temp.delete()
            }
        }.onFailure { if (it is CancellationException) throw it }
    }
    /** Loads ONLY locally imported disk fonts; never calls back into BundledFonts. */
    fun loadLocalCached(id: String): Typeface? {
        if (!id.startsWith("local_")) return null
        return synchronized(loaded) {
            val source = file(id)
            if (!source.isFile) null else loaded[id] ?: runCatching {
                Typeface.Builder(source).build()?.also { loaded[id] = it }
            }.getOrNull()
        }
    }

    fun loadCached(id: String): Typeface? {
        BundledFonts.bundledTypeface(context, id)?.let { return it }
        if (id == "legacy") return loaded[id] ?: runCatching {
            androidx.core.content.res.ResourcesCompat.getFont(context, com.healthdiary.app.R.font.lxgw_neoxihei)?.also { loaded[id] = it }
        }.getOrNull()
        if (id.startsWith("local_")) return loadLocalCached(id)
        if (!ready(id)) return null
        return loaded[id] ?: runCatching {
            Typeface.createFromFile(file(id)).also { loaded[id] = it }
        }.getOrNull()
    }

    suspend fun deleteImportedFont(id: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (!Regex("local_[a-zA-Z0-9_-]+").matches(id)) {
            return@withContext Result.failure(IllegalArgumentException("只能删除导入的字体"))
        }
        locks.getOrPut(id) { Mutex() }.withLock {
            runCatching {
                synchronized(loaded) {
                    val source = file(id)
                    check(!source.exists() || source.delete()) { "字体删除失败，请重试" }
                    loaded.remove(id)
                    customNames.edit().remove(id).apply()
                }
                changes.update { it + 1 }
            }
        }
    }
    fun localIds(): List<String> = root.listFiles().orEmpty().filter { it.isFile }
        .mapNotNull { fontIdFromFileName(it.name) }.filter(FontChoicePolicy::selectable).distinct().sorted()
    companion object {
        @Volatile var interfaceFontId: String = BundledFonts.NEOXIHEI
        @Volatile private var instance: FontRepository? = null
        fun getExportTypeface(id: String): Typeface? = instance?.loadCached(id)
        fun get(context: Context): FontRepository = instance ?: synchronized(this) { instance ?: FontRepository(context.applicationContext).also { instance = it } }
    }
}
