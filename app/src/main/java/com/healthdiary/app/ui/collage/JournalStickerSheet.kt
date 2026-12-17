package com.healthdiary.app.ui.collage

import com.healthdiary.app.ui.components.EaseActivityDots
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.AtomicFile
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.EaseAlertDialog
import com.healthdiary.app.ui.components.EaseLazyVerticalGrid
import com.healthdiary.app.ui.components.EasePrimaryButton
import com.healthdiary.app.ui.components.EaseSegmentedTabs
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.SheetHeader
import com.healthdiary.app.ui.diet.CutoutEditor
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.util.RmbgCutout
import com.healthdiary.app.util.SubjectBitmap
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private data class StickerChoice(val path: String, val label: String, val removable: Boolean = false)
private data class JournalStickerDraft(val original: Bitmap, val subject: Bitmap?, val preview: Bitmap?)
private val customFilename = Regex("journal_[a-f0-9-]{36}\\.png")
private val stickerFilesLock = Mutex()

private val BuiltInStickers = listOf(
    "tape" to "格纹胶带", "memo" to "方格便签", "clip" to "复古夹子", "leaves" to "植物标本",
    "frame" to "胶片相框", "glass" to "彩色海玻璃", "cat" to "三花猫"
).map { (name, label) -> StickerChoice("asset://journal_stickers/$name.webp", label) }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
internal fun JournalStickerSheet(onDismiss: () -> Unit, onInsert: suspend (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var working by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var draft by remember { mutableStateOf<JournalStickerDraft?>(null) }
    var editingCutout by remember { mutableStateOf(false) }
    var savedPreview by remember { mutableStateOf<String?>(null) }
    var removing by remember { mutableStateOf<StickerChoice?>(null) }
    var libraryRevision by remember { mutableIntStateOf(0) }
    val original = draft?.original
    val subject = draft?.subject
    val cutout = draft?.preview
    DisposableEffect(original) { onDispose { original?.recycle() } }
    DisposableEffect(subject) { onDispose { if (subject !== original) subject?.recycle() } }
    DisposableEffect(cutout) { onDispose { if (cutout !== subject && cutout !== original) cutout?.recycle() } }
    val personal by produceState(emptyList<StickerChoice>(), libraryRevision) {
        value = withContext(Dispatchers.IO) {
            val folders = listOf("stickers", "collage").map { File(context.filesDir, it) }
            folders.flatMap { it.listFiles().orEmpty().toList() }
                .filter { it.isFile && !it.name.startsWith("bg_") && it.extension.lowercase() in setOf("png", "jpg", "jpeg", "webp") }
                .sortedByDescending { it.lastModified() }
                .mapIndexed { index, file ->
                    StickerChoice(file.absolutePath, "我的贴纸 ${index + 1}",
                        customStickerFile(context, file.absolutePath) != null)
                }
        }
    }
    val food by produceState(emptyList<StickerChoice>(), tab) {
        if (tab == 1 && value.isEmpty()) value = withContext(Dispatchers.IO) {
            context.assets.list("food_stickers").orEmpty().filter { it.endsWith(".webp") }
                .map { StickerChoice("asset://food_stickers/$it", "食物贴纸") }
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            draft = null
            editingCutout = false
            savedPreview = null
            error = null
            working = true
            scope.launch {
                try {
                    draft = loadJournalStickerDraft(context, uri)
                    if (draft?.subject == null) error = if (draft == null) "图片读取失败，请重选。"
                        else "没能自动分离主体。可手动修改或重选照片。"
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    error = "图片读取失败 请重选"
                } finally {
                    working = false
                }
            }
        }
    }
    fun pickPhoto() = picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    fun insert(path: String?, bitmap: Bitmap? = null) {
        if (saving) return
        saving = true
        error = null
        scope.launch {
            try {
                val chosen = path ?: savedPreview ?: saveJournalSticker(context, checkNotNull(bitmap)).also {
                    savedPreview = it
                    libraryRevision++
                }
                onInsert(chosen)
                onDismiss()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                error = "没能添加贴纸 请重试"
            } finally {
                saving = false
            }
        }
    }
    AppBottomSheet(onDismiss = onDismiss, dismissOnBackPress = !saving, dismissOnClickOutside = !saving) {
        SheetHeader(if (original != null || working) "制作贴纸" else "贴纸", onDismiss)
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).navigationBarsPadding().padding(bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            when {
                working -> Box(Modifier.fillMaxWidth().height(158.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        EaseActivityDots(Modifier.size(24.dp))
                        Text("正在本机抠图", style = MaterialTheme.typography.bodySmall)
                    }
                }
                original != null -> {
                    val bitmap = remember(cutout, original) { (cutout ?: original).asImageBitmap() }
                    Box(Modifier.fillMaxWidth().height(152.dp).clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                        Image(bitmap, if (cutout == null) "原图" else "抠图预览", Modifier.fillMaxSize().padding(10.dp))
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = ::pickPhoto, enabled = !saving) { Text("重选") }
                        TextButton(onClick = { editingCutout = true }, enabled = !saving) { Text("手动修改") }
                        if (cutout != null) EasePrimaryButton(if (saving) "正在添加" else "保存并添加",
                            { insert(null, cutout) }, Modifier.weight(1f), enabled = !saving)
                    }
                }
                else -> {
                    EaseSegmentedTabs(listOf("手账", "食物", "我的贴纸"), tab, { tab = it }, Modifier.fillMaxWidth())
                    val stickers = when (tab) {
                        1 -> food
                        2 -> personal
                        else -> BuiltInStickers + personal.filter { it.removable }
                    }
                    EaseLazyVerticalGrid(GridCells.Fixed(4), modifier = Modifier.align(Alignment.CenterHorizontally)
                        .widthIn(max = 440.dp).fillMaxWidth().heightIn(max = 222.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        item(key = "add-photo") {
                            Box(stickerTile().clickable(enabled = !saving, role = Role.Button, onClick = ::pickPhoto),
                                contentAlignment = Alignment.Center) {
                                Icon(EaseIcons.Add, "用照片制作贴纸", Modifier.size(23.dp), tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                        items(stickers, key = { it.path }) { sticker ->
                            val bitmap by produceState<ImageBitmap?>(null, sticker.path) {
                                value = withContext(Dispatchers.IO) { decodeFile(sticker.path, 185, context)?.asImageBitmap() }
                            }
                            Box(stickerTile().combinedClickable(enabled = !saving && bitmap != null, role = Role.Button,
                                onClickLabel = "添加${sticker.label}",
                                onLongClickLabel = if (sticker.removable) "删除贴纸" else null,
                                onLongClick = if (sticker.removable) ({ removing = sticker }) else null,
                                onClick = { insert(sticker.path) }), contentAlignment = Alignment.Center) {
                                bitmap?.let { Image(it, sticker.label, Modifier.fillMaxSize().padding(7.dp)) }
                            }
                        }
                    }
                    if (tab == 2 && stickers.any { it.removable }) {
                        Text("长按自制贴纸可删除", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
    if (editingCutout && original != null) {
        CutoutEditor(original, subject ?: original, onApply = { edited ->
            val (full, trimmed) = withContext(Dispatchers.Default) {
                val full = checkNotNull(edited.copy(Bitmap.Config.ARGB_8888, false))
                try { full to SubjectBitmap.trim(full) }
                catch (failure: Throwable) { full.recycle(); throw failure }
            }
            draft = JournalStickerDraft(original, full, trimmed)
            savedPreview = null
            error = null
        }, onDismiss = { editingCutout = false })
    }
    removing?.let { sticker ->
        EaseAlertDialog(
            onDismissRequest = { if (!saving) removing = null },
            title = { Text("删除这枚贴纸？") },
            text = { Text("已贴进作品或笔记的贴纸会保留") },
            confirmButton = {
                TextButton(enabled = !saving, onClick = {
                    saving = true
                    scope.launch {
                        try {
                            deleteJournalSticker(context, sticker.path)
                            libraryRevision++
                            removing = null
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            removing = null
                            error = "没能删除贴纸 请重试"
                        } finally {
                            saving = false
                        }
                    }
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(enabled = !saving, onClick = { removing = null }) { Text("取消") } }
        )
    }
}

@Composable
private fun stickerTile() = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp))
    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .50f))

internal suspend fun prepareJournalSticker(context: Context, uri: Uri): Bitmap? {
    val result = loadJournalStickerDraft(context, uri) ?: return null
    if (result.original !== result.preview) result.original.recycle()
    if (result.subject !== result.original && result.subject !== result.preview) result.subject?.recycle()
    return result.preview
}

private suspend fun loadJournalStickerDraft(context: Context, uri: Uri): JournalStickerDraft? = withContext(Dispatchers.IO) {
    val photo = if (Build.VERSION.SDK_INT >= 28) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val scale = (1200f / maxOf(info.size.width, info.size.height)).coerceAtMost(1f)
            decoder.setTargetSize((info.size.width * scale).toInt().coerceAtLeast(1),
                (info.size.height * scale).toInt().coerceAtLeast(1))
        }
    } else decodeUri(context, uri, 1200) ?: return@withContext null
    var subject: Bitmap? = null
    try {
        subject = RmbgCutout.runSubject(context, photo)
        JournalStickerDraft(photo, subject, subject?.let(SubjectBitmap::trim))
    } catch (failure: Throwable) {
        if (subject !== photo) subject?.recycle()
        photo.recycle()
        throw failure
    }
}

internal suspend fun saveJournalSticker(context: Context, bitmap: Bitmap): String = withContext(Dispatchers.IO) {
    val folder = File(context.filesDir, "stickers").apply { mkdirs() }
    val file = File(folder, "journal_${UUID.randomUUID()}.png")
    writeSticker(file) { stream -> check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) }
    file.absolutePath
}

private fun customStickerFile(context: Context, path: String): File? {
    val file = File(path)
    return file.takeIf { it.parentFile == File(context.filesDir, "stickers") && customFilename.matches(it.name) }
}

internal suspend fun retainJournalStickerForArtwork(context: Context, path: String): String = withContext(Dispatchers.IO) {
    val source = customStickerFile(context, path) ?: return@withContext path
    val folder = File(context.filesDir, "collage/retained_stickers").apply { mkdirs() }
    val target = File(folder, source.name)
    stickerFilesLock.withLock {
        if (!target.isFile) writeSticker(target) { stream -> source.inputStream().use { it.copyTo(stream) } }
    }
    target.absolutePath
}

internal suspend fun deleteJournalSticker(context: Context, path: String) = withContext(Dispatchers.IO) {
    val file = requireNotNull(customStickerFile(context, path))
    stickerFilesLock.withLock { check(!file.exists() || file.delete()) }
}

private fun writeSticker(file: File, write: (java.io.OutputStream) -> Unit) {
    val atomic = AtomicFile(file)
    val stream = atomic.startWrite()
    try {
        write(stream)
        atomic.finishWrite(stream)
    } catch (e: Exception) {
        atomic.failWrite(stream)
        throw e
    }
}
