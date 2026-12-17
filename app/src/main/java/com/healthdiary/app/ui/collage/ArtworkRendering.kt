package com.healthdiary.app.ui.collage

import android.content.Context
import android.graphics.*
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.data.fonts.FontRepository
import com.healthdiary.app.ui.theme.*
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private val paperTiles = ConcurrentHashMap<String, Bitmap>()
internal fun paperArtworkTile(id: String): Bitmap = paperTiles.getOrPut(id) {
    renderTexturePreview(BgTexture.fromId(id), PaperGrainInk, 384).asAndroidBitmap()
}

internal fun drawArtworkBackground(canvas: Canvas, bg: CollageBg, width: Float, height: Float, density: Float) {
    when(bg) {
        is CollageBg.Solid -> canvas.drawColor(bg.color.toInt())
        is CollageBg.Image -> {
            val bitmap=bg.bitmap.asAndroidBitmap()
            val scale=maxOf(width/bitmap.width,height/bitmap.height)
            val drawW=bitmap.width*scale; val drawH=bitmap.height*scale
            canvas.drawBitmap(bitmap,null,RectF((width-drawW)/2,(height-drawH)/2,(width+drawW)/2,(height+drawH)/2),Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        }
        is CollageBg.Paper -> {
            val tile=paperArtworkTile(bg.texture)
            val shader=BitmapShader(tile,Shader.TileMode.REPEAT,Shader.TileMode.REPEAT)
            shader.setLocalMatrix(Matrix().apply { setScale(192f*density/tile.width,192f*density/tile.height) })
            canvas.drawRect(0f,0f,width,height,Paint(Paint.FILTER_BITMAP_FLAG).apply { this.shader=shader })
        }
    }
}

@Composable
internal fun ArtworkBackground(bg: CollageBg, width: Int, aspect: Float, density: Float, modifier: Modifier) {
    var ready by remember(bg) { mutableStateOf(bg !is CollageBg.Paper) }
    LaunchedEffect(bg) { if(bg is CollageBg.Paper) { withContext(Dispatchers.Default) { paperArtworkTile(bg.texture) }; ready=true } }
    ComposeCanvas(modifier) { if(ready) drawIntoCanvas { drawArtworkBackground(it.nativeCanvas,bg,width.toFloat(),width/aspect,density) } }
}

internal suspend fun prepareArtworkFonts(context: Context, items: List<CollageItem>, strict: Boolean = true): Typeface? {
    val repository=FontRepository.get(context)
    items.filter { it.type==ItemType.TEXT }.map { it.fontId }.distinct().filter { it !in listOf("legacy","system") }.forEach { id ->
        if(repository.loadCached(id)==null && strict) {
            if(repository.faces.any { it.id==id }) repository.obtain(id).getOrThrow()
            else error("作品字体不可用 · 请重新导入字体")
        }
    }
    return androidx.core.content.res.ResourcesCompat.getFont(context,com.healthdiary.app.R.font.lxgw_neoxihei)
}

internal fun serializeEditorSave(context: Context, saved: EditorSave): String {
    val root=JSONObject(CollageDraft.serialize(context,saved.items,saved.background,saved.aspect,saved.template,saved.info))
    fun history(values: List<CanvasHistory>) = JSONArray().apply { values.takeLast(20).forEach { state ->
        put(JSONObject(CollageDraft.serialize(context,state.first,state.second,state.aspect,state.template)))
    } }
    root.put("undo",history(saved.undo)); root.put("redo",history(saved.redo))
    return root.toString()
}
internal fun restoreEditorHistory(context: Context, json: String): Pair<List<CanvasHistory>,List<CanvasHistory>> {
    val root=JSONObject(json)
    fun read(name: String): List<CanvasHistory> {
        val array=root.optJSONArray(name) ?: return emptyList()
        return (maxOf(0,array.length()-20) until array.length()).mapNotNull { index ->
            val value=array.optJSONObject(index)?.toString() ?: return@mapNotNull null
            CollageDraft.deserialize(context,value)?.let { CanvasHistory(it.first,it.second,CollageDraft.aspect(value),CollageDraft.template(value)) }
        }
    }
    return read("undo") to read("redo")
}
internal suspend fun renderArtworkThumbnail(context: Context, saved: EditorSave): ByteArray? = runCatching {
    val font=prepareArtworkFonts(context,saved.items,strict=false)
    val bitmap=renderCollage(saved.items,saved.info.density,saved.info.width,saved.background,font,saved.aspect,context,360) ?: return null
    try { ByteArrayOutputStream().use { stream -> bitmap.compress(Bitmap.CompressFormat.PNG,100,stream); stream.toByteArray() } }
    finally { bitmap.recycle() }
}.getOrNull()

internal suspend fun loadArtworkThumbnail(context: Context, entry: ArtworkDraft, defaultWidth: Int, density: Float): ImageBitmap? {
    if(entry.thumbnail.isFile) return decodeFile(entry.thumbnail.absolutePath,360,context)?.asImageBitmap()
    return runCatching {
        val json=entry.file.readText(); val loaded=CollageDraft.deserialize(context,json) ?: return null
        val info=EditorDocumentInfo.read(json) ?: EditorDocumentInfo(entry.id,entry.name,defaultWidth,density)
        val saved=EditorSave(loaded.first,loaded.second,CollageDraft.aspect(json),CollageDraft.template(json),info,0,null)
        val bytes=renderArtworkThumbnail(context,saved) ?: return null
        DraftLibrary(entry.file.parentFile!!).thumbnail(entry.id,bytes)
        BitmapFactory.decodeByteArray(bytes,0,bytes.size)?.asImageBitmap()
    }.getOrNull()
}

@Composable
internal fun ArtworkExportPreview(context: Context, saved: EditorSave, onReady: (Boolean) -> Unit) {
    var failure by remember { mutableStateOf<String?>(null) }
    val ready by rememberUpdatedState(onReady)
    // AGP 8.7 false positive; the producer assigns value (Google issue 368420773).
    @Suppress("ProduceStateDoesNotAssignValue")
    val bitmap by produceState<ImageBitmap?>(null,saved.revision,saved.info.id) {
        value=null; failure=null; ready(false)
        try {
            value=withContext(Dispatchers.IO) {
                val font=prepareArtworkFonts(context,saved.items)
                renderCollage(saved.items,saved.info.density,saved.info.width,saved.background,font,saved.aspect,context,640)?.asImageBitmap()
            }
            ready(value!=null)
        } catch(cancel: kotlinx.coroutines.CancellationException) { throw cancel }
        catch(error: Exception) { failure=error.message ?: "预览生成失败" }
    }
    bitmap?.let { Image(it,"完整作品预览",Modifier.fillMaxWidth().height(170.dp), contentScale=ContentScale.Fit) }
        ?: Text(failure ?: "正在生成完整预览",modifier=Modifier.padding(vertical=12.dp))
}

internal fun duplicateArtwork(item: CollageItem, all: List<CollageItem>): List<CollageItem> {
    val sources=listOf(item)+if(item.type==ItemType.STICKER) all.filter { it.linkedId==item.id } else emptyList()
    val ids=sources.associate { it.id to java.util.UUID.randomUUID().toString() }
    return sources.map { source -> source.snapshotCopy(ids.getValue(source.id)).apply {
        offsetX+=16f; offsetY+=16f; linkedId=ids[source.linkedId].orEmpty()
    } }
}
internal fun normalizeArtworkPrice(value: String): String {
    val filtered=value.filter { it in '0'..'9' || it=='.' }
    val dot=filtered.indexOf('.')
    return if(dot<0) filtered else filtered.take(dot+1)+filtered.substring(dot+1).replace(".","")
}
