package com.healthdiary.app.util

import com.healthdiary.app.data.dao.stageIntimacyPhotos
import com.healthdiary.app.data.dao.reattachIntimacyPhotos

import android.content.Context
import android.database.Cursor
import android.util.Base64
import androidx.room.withTransaction
import com.healthdiary.app.data.AppDatabase
import com.healthdiary.app.data.SettingsStore
import com.healthdiary.app.data.nutrition.source.NutritionSourceStore
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/** One complete format for local backups and cloud transfers. No account tokens or runtime caches. */
class CompleteDataArchive(private val context: Context, private val db: AppDatabase, private val settings: SettingsStore, private val nutrition: NutritionSourceStore = NutritionSourceStore(context)) {
    companion object {
        private val transferMutex = Mutex()
        // Room 56 adds only device-bound encrypted photos. The portable table schema is unchanged.
        private const val PORTABLE_SCHEMA = 55
        const val VERSION = 5
        private val sharedStores = listOf("ease_locale", "food_units", "eating_window_v1", "plan_figure_appearance")
        private val retiredSharedStores = setOf("gym_characters_v1", "gym_supporters_v1")
        private const val ROUTINE_STORE = "routine_schedule"
        private const val SHARE_FONTS_STORE = "share_fonts"
        private val retiredPrivateAssetDirs = setOf("gym_characters", "gym_supporters")
        fun sha256(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input -> val bytes = ByteArray(65536); while (true) { val n = input.read(bytes); if (n < 0) break; digest.update(bytes, 0, n) } }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }
        fun canonical(value: Any?): String = when (value) {
            is JSONObject -> value.keys().asSequence().sorted().joinToString(",", "{", "}") { JSONObject.quote(it) + ":" + canonical(value.get(it)) }
            is JSONArray -> (0 until value.length()).joinToString(",", "[", "]") { canonical(value.get(it)) }
            null, JSONObject.NULL -> "null"
            is String -> JSONObject.quote(value)
            else -> value.toString()
        }
        fun fingerprint(manifest: JSONObject): String = MessageDigest.getInstance("SHA-256")
            .digest(canonical(manifest).toByteArray()).joinToString("") { "%02x".format(it) }
    }

    private fun tableNames(): List<String> = db.query("SELECT name FROM sqlite_master WHERE type='table' ORDER BY name", null).use { c ->
        buildList { while (c.moveToNext()) { val name = c.getString(0)
            if (!name.startsWith("sqlite_") && name !in setOf("android_metadata", "room_master_table", "intimacy_photo")) {
                require(name.matches(Regex("[a-zA-Z0-9_]+"))); add(name)
            }
        } }
    }
    private fun portable(text: String) = text.replace(context.filesDir.absolutePath, "@ease-files@").replace(context.noBackupFilesDir.absolutePath, "@ease-private@")
    private fun local(text: String) = text.replace("@ease-files@", context.filesDir.absolutePath).replace("@ease-private@", context.noBackupFilesDir.absolutePath)
    private fun portableJson(value: JSONObject) = JSONObject(portable(value.toString()))
    private fun localJson(value: JSONObject) = JSONObject(local(value.toString()))

    private suspend fun databaseSnapshot(): JSONObject = db.withTransaction {
        JSONObject().also { tables -> tableNames().forEach { name ->
            val rows = JSONArray()
            db.query("SELECT * FROM `$name` ORDER BY rowid", null).use { c ->
                while (c.moveToNext()) {
                    val row = JSONObject()
                    for (i in 0 until c.columnCount) row.put(c.getColumnName(i), when (c.getType(i)) {
                        Cursor.FIELD_TYPE_NULL -> JSONObject.NULL
                        Cursor.FIELD_TYPE_INTEGER -> c.getLong(i)
                        Cursor.FIELD_TYPE_FLOAT -> c.getDouble(i)
                        Cursor.FIELD_TYPE_BLOB -> JSONObject().put("blob", Base64.encodeToString(c.getBlob(i), Base64.NO_WRAP))
                        else -> portable(c.getString(i))
                    })
                    rows.put(row)
                }
            }
            tables.put(name, rows)
        } }
    }

    private fun assets(): List<Pair<String, File>> = buildList {
        context.filesDir.walkTopDown().onEnter { it.name !in setOf("datastore", "models") }.filter { it.isFile && !it.name.endsWith(".tmp") && !it.name.endsWith(".bak") }.forEach { file ->
            require(file.canonicalPath.startsWith(context.filesDir.canonicalPath + File.separator))
            val path = "files/" + file.relativeTo(context.filesDir).invariantSeparatorsPath
            if (path != "files/greet_bg_custom") add(path to file)
        }
    }.sortedBy { it.first }

    /** Returns a stable manifest fingerprint; ZIP timestamps never affect change detection. */
    suspend fun create(destination: File, accountEmail: String = "", skipZipIfMatching: String? = null): String =
        transferMutex.withLock { withContext(Dispatchers.IO) {
        val stage = File(context.cacheDir, "full_export_" + UUID.randomUUID()).apply { mkdirs() }
        try {
            val files = JSONObject()
            for ((path, source) in assets()) {
                val copy = File(stage, path).apply { parentFile?.mkdirs() }
                val hash = MessageDigest.getInstance("SHA-256")
                java.security.DigestInputStream(source.inputStream(), hash).use { input ->
                    copy.outputStream().use { output -> input.copyTo(output, 65536) }
                }
                val checksum = hash.digest().joinToString("") { "%02x".format(it) }
                files.put(path, JSONObject().put("size", copy.length()).put("sha256", checksum))
            }
            val prefs = JSONObject()
            sharedStores.forEach { name -> prefs.put(name, encodePreferences(context.getSharedPreferences(name, Context.MODE_PRIVATE).all.filterValues { it != null }.mapValues { portableValue(it.value!!) })) }
            val manifest = JSONObject().put("app", "健康日记").put("version", VERSION)
                .put("schema", PORTABLE_SCHEMA).put("tables", databaseSnapshot())
                .put("preferences", portableJson(settings.exportPortablePreferences())).put("sharedPreferences", prefs)
                .put("nutritionSources", nutrition.exportPortable()).put("files", files)
            val owner = accountEmail.ifBlank { settings.localOwnerKey() }
            val additional = JSONObject()
            if (owner.isNotBlank()) {
                val routine = readShared(ROUTINE_STORE).filterKeys { it in routineKeys(owner) }
                if (routine.isNotEmpty()) additional.put(ROUTINE_STORE, encodePreferences(routine.mapValues { portableValue(it.value) }))
            }
            val fonts = readShared(SHARE_FONTS_STORE)
            if (fonts.isNotEmpty()) additional.put(SHARE_FONTS_STORE, encodePreferences(fonts.mapValues { portableValue(it.value) }))
            if (additional.length() > 0) manifest.put("additionalPreferences", additional)
            val encoded = canonical(manifest).toByteArray()
            val fingerprint = MessageDigest.getInstance("SHA-256").digest(encoded).joinToString("") { "%02x".format(it) }
            // Only sync callers may opt out of writing an already published snapshot.
            if (fingerprint == skipZipIfMatching) return@withContext fingerprint
            ZipOutputStream(destination.outputStream().buffered()).use { zip ->
                zip.putNextEntry(ZipEntry("manifest.json").apply { time = 0 })
                zip.write(encoded); zip.closeEntry()
                zip.setLevel(java.util.zip.Deflater.BEST_SPEED)
                files.keys().asSequence().sorted().forEach { path ->
                    zip.putNextEntry(ZipEntry(path).apply { time = 0 }); File(stage, path).inputStream().use { it.copyTo(zip) }; zip.closeEntry()
                }
            }
            fingerprint
        } finally { stage.deleteRecursively() }
    } }
    private fun portableValue(value: Any): Any = if (value is String) portable(value) else value

    fun manifest(file: File): JSONObject = ZipFile(file).use { zip ->
        val entry = zip.getEntry("manifest.json") ?: error("备份缺少清单")
        require(entry.size in 1..(64L * 1024 * 1024)) { "备份清单过大" }
        JSONObject(zip.getInputStream(entry).bufferedReader().use { it.readText() })
    }

    private fun target(path: String): File {
        require(!path.contains('\\') && path.split('/').none { it.isEmpty() || it == "." || it == ".." }) { "素材路径无效" }
        val root = when {
            path.startsWith("files/") -> context.filesDir
            path.startsWith("private/") && path.substringAfter("private/").substringBefore('/') in retiredPrivateAssetDirs -> context.noBackupFilesDir
            else -> error("素材目录不支持")
        }
        val relative = path.substringAfter('/')
        require(relative.substringBefore('/') !in setOf("datastore", "models"))
        return File(root, relative).also { require(it.canonicalPath.startsWith(root.canonicalPath + File.separator)) }
    }

    suspend fun restore(file: File, accountEmail: String = ""): Int = transferMutex.withLock { withContext(Dispatchers.IO) {
        val manifest = manifest(file)
        require(manifest.getString("app") == "健康日记" && manifest.getInt("version") == VERSION) { "备份版本不支持" }
        require(manifest.getInt("schema") == PORTABLE_SCHEMA) { "请使用相同或兼容版本的 APP 恢复完整备份" }
        val tables = localJson(manifest.getJSONObject("tables"))
        val names = tableNames()
        require(tables.keys().asSequence().toSet() == names.toSet()) { "备份数据表不完整" }
        names.forEach { table ->
            val columns = db.query("SELECT * FROM `$table` LIMIT 0", null).use { it.columnNames.toSet() }
            val rows = tables.getJSONArray(table)
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                require(row.keys().asSequence().toSet() == columns) { "备份字段不完整：$table" }
                row.keys().forEach { key -> val v = row.get(key); require(v === JSONObject.NULL || v is Number || v is String || (v is JSONObject && v.has("blob"))) }
            }
        }
        val prefs = localJson(manifest.getJSONObject("preferences"))
        decodePreferences(prefs)
        val shared = localJson(manifest.getJSONObject("sharedPreferences"))
        require(shared.keys().asSequence().all { it in sharedStores || it in retiredSharedStores })
        shared.keys().forEach { decodePreferences(shared.getJSONObject(it)) }
        val owner = accountEmail.ifBlank { settings.localOwnerKey() }
        val additional = manifest.optJSONObject("additionalPreferences") ?: JSONObject()
        val routine = additional.optJSONObject(ROUTINE_STORE)?.let { decodePreferences(localJson(it)) }
        val fonts = additional.optJSONObject(SHARE_FONTS_STORE)?.let { decodePreferences(localJson(it)) }
        val originalRoutine = readShared(ROUTINE_STORE).filterKeys { it in routineKeys(owner) }
        val originalFonts = readShared(SHARE_FONTS_STORE)
        val stage = File(context.cacheDir, "full_restore_" + UUID.randomUUID()).apply { mkdirs() }
        val originalPrefs = settings.exportPortablePreferences()
        val originalNutrition = nutrition.exportPortable()
        val originalShared = sharedStores.associateWith { context.getSharedPreferences(it, Context.MODE_PRIVATE).all }
        val installed = mutableListOf<Pair<File, File?>>()
        var count = 0
        try {
            val files = manifest.getJSONObject("files")
            require(files.length() <= 50000)
            ZipFile(file).use { zip ->
                val seen = HashSet<String>(); var total = 0L
                zip.entries().asSequence().forEach { require(seen.add(it.name)) { "备份有重复文件" } }
                files.keys().forEach { path ->
                    target(path)
                    val entry = zip.getEntry(path) ?: error("备份缺少素材：$path")
                    val meta = files.getJSONObject(path)
                    require(entry.size == meta.getLong("size") && entry.size in 0..(256L * 1024 * 1024)) { "素材大小不正确" }
                    total += entry.size; require(total <= 2L * 1024 * 1024 * 1024)
                    val staged = File(stage, "incoming/$path").apply { parentFile?.mkdirs() }
                    zip.getInputStream(entry).use { input -> staged.outputStream().use { out ->
                        val buffer = ByteArray(8192); var copied = 0L
                        while (true) { val n = input.read(buffer); if (n < 0) break; copied += n; require(copied <= entry.size); out.write(buffer, 0, n) }
                    } }
                    require(sha256(staged) == meta.getString("sha256")) { "素材校验失败：$path" }
                }
            }
            db.withTransaction {
                db.openHelper.writableDatabase.execSQL("PRAGMA defer_foreign_keys = ON")
                db.openHelper.writableDatabase.stageIntimacyPhotos()
                names.asReversed().forEach { db.openHelper.writableDatabase.execSQL("DELETE FROM `$it`") }
                names.forEach { table ->
                    val rows = tables.getJSONArray(table)
                    for (i in 0 until rows.length()) {
                        val row = rows.getJSONObject(i); val columns = row.keys().asSequence().toList()
                        val values = columns.map { key -> when (val v = row.get(key)) {
                            JSONObject.NULL -> null
                            is JSONObject -> Base64.decode(v.getString("blob"), Base64.NO_WRAP)
                            else -> v
                        } }.toTypedArray()
                        db.openHelper.writableDatabase.execSQL("INSERT INTO `$table` (${columns.joinToString { "`$it`" }}) VALUES (${columns.joinToString { "?" }})", values)
                        count++
                    }
                }
                db.openHelper.writableDatabase.reattachIntimacyPhotos()
                db.query("PRAGMA foreign_key_check", null).use { require(!it.moveToFirst()) { "备份关联数据不完整" } }
                // Stage and validate everything before touching live assets; keep rollback copies.
                assets().filter { !files.has(it.first) }.forEach { (path, dest) ->
                    val old = File(stage, "rollback/$path").apply { parentFile?.mkdirs(); dest.copyTo(this) }
                    installed.add(dest to old)
                    check(dest.delete()) { "旧素材无法替换" }
                }
                files.keys().forEach { path ->
                    if (path == "files/greet_bg_custom" || path.startsWith("private/")) return@forEach
                    val dest = target(path)
                    val old = if (dest.isFile) File(stage, "rollback/$path").apply { parentFile?.mkdirs(); dest.copyTo(this) } else null
                    installed.add(dest to old)
                    dest.parentFile?.mkdirs(); File(stage, "incoming/$path").copyTo(dest, overwrite = true)
                }
                settings.restorePortablePreferences(prefs)
                sharedStores.filter(shared::has).forEach { name -> restoreShared(name, decodePreferences(shared.getJSONObject(name))) }
                if (routine != null && owner.isNotBlank()) restoreRoutine(owner, routine)
                if (fonts != null) restoreShared(SHARE_FONTS_STORE, fonts)
                nutrition.restorePortable(manifest.getJSONObject("nutritionSources"))
            }
            runCatching { com.healthdiary.app.ui.life.LifeCompanion.refresh(context) }
            count
        } catch (e: Exception) {
            installed.asReversed().forEach { (dest, old) -> if (old == null) dest.delete() else old.copyTo(dest, overwrite = true) }
            settings.restorePortablePreferences(originalPrefs)
            originalShared.forEach { (name, values) -> restoreShared(name, values.filterValues { it != null }.mapValues { it.value!! }) }
            if (routine != null && owner.isNotBlank()) restoreRoutine(owner, originalRoutine)
            if (fonts != null) restoreShared(SHARE_FONTS_STORE, originalFonts)
            nutrition.restorePortable(originalNutrition)
            throw e
        } finally { stage.deleteRecursively() }
    } }
    private fun readShared(name: String): Map<String, Any> =
        context.getSharedPreferences(name, Context.MODE_PRIVATE).all.mapNotNull { (name, value) ->
            value?.let { name to it }
        }.toMap()

    private fun routineKeys(owner: String): Set<String> =
        setOf("timetables_$owner", "routine_$owner", "routine_${owner}_visible", "routine_${owner}_allow_ai")

    private fun restoreRoutine(owner: String, values: Map<String, Any>) {
        val keys = routineKeys(owner)
        val edit = context.getSharedPreferences(ROUTINE_STORE, Context.MODE_PRIVATE).edit()
        keys.forEach { edit.remove(it) }
        writeShared(edit, values.filterKeys { it in keys })
    }

    private fun restoreShared(name: String, values: Map<String, Any>) =
        writeShared(context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear(), values)

    private fun writeShared(edit: android.content.SharedPreferences.Editor, values: Map<String, Any>) {
        values.forEach { (key, v) -> when (v) {
            is Boolean -> edit.putBoolean(key, v); is Int -> edit.putInt(key, v); is Long -> edit.putLong(key, v)
            is Float -> edit.putFloat(key, v); is Set<*> -> edit.putStringSet(key, v.map { it.toString() }.toSet())
            is String -> edit.putString(key, v)
        } }
        check(edit.commit()) { "设置恢复失败" }
    }
}
