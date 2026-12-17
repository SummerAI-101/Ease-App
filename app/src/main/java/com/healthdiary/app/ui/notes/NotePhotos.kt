package com.healthdiary.app.ui.notes

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.clickable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.ui.components.EaseText as Text
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.graphics.SolidColor
import java.io.File
import java.util.UUID
import android.util.LruCache

/** Leaves are recreated when a turning face becomes a stationary page. Keep decoded
 * photos and their aspect ratios outside that composition so the handoff is immediate. */
internal object NotePhotoCache {
    private val images = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    private val ratios = LruCache<String, Float>(128)
    private fun cacheKey(context: Context, path: String) = NotePhotos.file(context, path).absolutePath
    fun peek(context: Context, path: String): Bitmap? = images.get(cacheKey(context,path))
    fun peekRatio(context: Context, path: String): Float? = ratios.get(cacheKey(context,path))
    @Synchronized fun load(context: Context, path: String): Bitmap? {
        val key = cacheKey(context,path)
        images.get(key)?.let { return it }
        val bitmap = BitmapFactory.decodeFile(key, BitmapFactory.Options().apply { inSampleSize=2 }) ?: return null
        images.put(key,bitmap)
        ratios.put(key,bitmap.width.toFloat()/bitmap.height)
        return bitmap
    }
    @Synchronized fun ratio(context: Context, path: String): Float {
        val key=cacheKey(context,path)
        ratios.get(key)?.let { return it }
        val options=BitmapFactory.Options().apply { inJustDecodeBounds=true }
        BitmapFactory.decodeFile(key,options)
        return (if(options.outWidth>0 && options.outHeight>0) options.outWidth.toFloat()/options.outHeight else 1f)
            .also { if(options.outWidth>0) ratios.put(key,it) }
    }
}

object NotePhotos {
    private val validPath=Regex("note_photos/[a-zA-Z0-9_-]+[.](?:jpg|png)")
    internal fun isSticker(path: String): Boolean = path.startsWith("note_photos/sticker-")
    fun entries(json: String): List<NotePhotoEntry> = runCatching {
        val array=JSONArray(json)
        (0 until array.length()).mapNotNull { i ->
            val value=array.opt(i)
            val entry=when(value) {
                is String -> NotePhotoEntry(value)
                is JSONObject -> NotePhotoEntry(value.optString("path"), value.optString("top"),
                    value.optString("left"),value.optString("right"),value.optString("bottom"), value.optString("layout"))
                else -> null
            }
            entry?.takeIf { validPath.matches(it.path) }
        }.distinctBy { it.path }
    }.getOrDefault(emptyList())
    fun paths(json: String): List<String> = entries(json).map { it.path }
    fun encode(paths: List<String>) = JSONArray(paths).toString()
    fun encodeEntries(entries: List<NotePhotoEntry>): String = JSONArray().apply {
        entries.distinctBy { it.path }.forEach { e ->
            put(if(e.top.isEmpty() && e.left.isEmpty() && e.right.isEmpty() && e.bottom.isEmpty() && e.layout.isEmpty()) e.path
            else JSONObject().put("path",e.path).put("top",e.top).put("left",e.left).put("right",e.right).put("bottom",e.bottom).put("layout",e.layout))
        }
    }.toString()
    fun hasPhotos(json: String) = paths(json).isNotEmpty()
    fun file(context: Context, path: String): File = File(context.filesDir,path).also {
        require(path.matches(Regex("note_photos/[a-zA-Z0-9_-]+[.](?:jpg|png)")))
    }
    internal suspend fun importSticker(context: Context, source: String): String = withContext(Dispatchers.IO) {
        val bitmap = requireNotNull(com.healthdiary.app.ui.collage.decodeFile(source, 1000, context))
        try { writeSticker(context, bitmap) } finally { bitmap.recycle() }
    }
    internal fun writeSticker(context: Context, bitmap: Bitmap): String {
        val path = "note_photos/sticker-${UUID.randomUUID()}.png"
        val target = file(context, path)
        try {
            target.parentFile?.mkdirs()
            target.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            return path
        } catch (e: Exception) {
            target.delete()
            throw e
        }
    }
    suspend fun import(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
        val bitmap = if (Build.VERSION.SDK_INT >= 28) ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver,uri)) { decoder,info,_ ->
            decoder.allocator=ImageDecoder.ALLOCATOR_SOFTWARE
            val scale=(1600f/maxOf(info.size.width,info.size.height)).coerceAtMost(1f)
            decoder.setTargetSize((info.size.width*scale).toInt().coerceAtLeast(1),(info.size.height*scale).toInt().coerceAtLeast(1))
        } else {
            val options=BitmapFactory.Options().apply { inJustDecodeBounds=true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it,null,options) }
            require(options.outWidth>0 && options.outHeight>0) { "无法读取照片" }
            options.inJustDecodeBounds=false
            while (maxOf(options.outWidth,options.outHeight)/options.inSampleSize.coerceAtLeast(1)>1600) options.inSampleSize=options.inSampleSize.coerceAtLeast(1)*2
            requireNotNull(context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it,null,options) })
        }
        val path="note_photos/"+UUID.randomUUID()+".jpg"
        val target=file(context,path); target.parentFile?.mkdirs()
        try { target.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG,88,it)) } }
        catch (failure: Exception) { target.delete(); throw failure }
        finally { bitmap.recycle() }
        path
    }
}

@Composable
// The producer assigns value; the Compose lint detector misses this setter.
@android.annotation.SuppressLint("ProduceStateDoesNotAssignValue")
fun NotePhoto(path: String, modifier: Modifier = Modifier, background: Color = Color.Unspecified, contentScale: ContentScale = ContentScale.Fit) {
    val context=LocalContext.current
    val bitmap by key(context,path) {
        produceState(NotePhotoCache.peek(context,path),context,path) {
            if(value==null) value=withContext(Dispatchers.IO) { runCatching { NotePhotoCache.load(context,path) }.getOrNull() }
        }
    }
    Box(modifier.clip(RoundedCornerShape(4.dp)).background(if(background==Color.Unspecified) Color.Transparent else background)) {
        bitmap?.let { Image(it.asImageBitmap(),"笔记照片",Modifier.fillMaxSize(),contentScale=contentScale) }
            ?: Text("照片暂不可用",style=MaterialTheme.typography.labelSmall,modifier=Modifier.padding(8.dp))
    }
}

data class NotePhotoEntry(val path: String, val top: String = "", val left: String = "",
    val right: String = "", val bottom: String = "", val layout: String = "", val sourcePath: String = "")

@Composable
// The producer assigns value; the Compose lint detector misses this setter.
@android.annotation.SuppressLint("ProduceStateDoesNotAssignValue")
internal fun photoRatio(path: String): Float {
    val context=LocalContext.current
    val ratio by key(context,path) { produceState(NotePhotoCache.peekRatio(context,path) ?: 1f,context,path) {
        value=withContext(Dispatchers.IO) {
            runCatching { NotePhotoCache.ratio(context,path) }.getOrDefault(1f)
        }
    } }
    return ratio.coerceAtLeast(.01f)
}

/** Small, complete prints with editable space on every side. */
@Composable
fun NotePhotoStory(paths: List<String>, date: String, entries: List<NotePhotoEntry> = emptyList(),
    editable: Boolean = false, onChange: ((NotePhotoEntry) -> Unit)? = null) {
    var doc by remember(paths) { mutableStateOf(NoteCanvasDocument.fromLegacy("",entries)) }
    var editing by remember { mutableStateOf<String?>(null) }
    NoteCanvasEditor(doc,paths.mapIndexed { i,p -> NoteCanvasDocument.photo(entries.find { it.path==p } ?: NotePhotoEntry(p),i) },editable,editing,{editing=it},{doc=it},{onChange?.invoke(it)},{},Modifier.fillMaxWidth())
}

@Composable
internal fun NotePhotoPrint(path: String, modifier: Modifier = Modifier, index: Int = 0, date: String = "", uniform: Boolean = false) {
    NotePhoto(path,modifier,Color.Transparent,ContentScale.Fit)
}
