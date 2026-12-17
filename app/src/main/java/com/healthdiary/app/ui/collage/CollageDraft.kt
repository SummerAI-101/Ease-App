package com.healthdiary.app.ui.collage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** 拼贴草稿：序列化/反序列化（含背景），存本地 DataStore，退出不丢失 */
object CollageDraft {
    private val savedBackgrounds = java.util.WeakHashMap<ImageBitmap, String>()

    fun archive(context: Context, json: String, original: String = "") {
        if (json.isBlank()) return
        val folder = File(context.filesDir, "collage/history").apply { mkdirs() }
        val key = java.security.MessageDigest.getInstance("SHA-256").digest(json.toByteArray()).joinToString("") { "%02x".format(it) }.take(24)
        val file = File(folder, key + ".json")
        if (!file.exists()) file.writeText(json)
        if (original.isNotBlank()) File(folder, key + ".original.json").writeText(original)
    }
    fun archives(context: Context): List<File> = File(context.filesDir, "collage/history").listFiles().orEmpty()
        .filter { it.extension == "json" && !it.name.endsWith(".original.json") && !it.name.endsWith(".meta.json") }.sortedByDescending { it.lastModified() }
    fun aspect(json: String): Float = runCatching { JSONObject(json).optDouble("aspect", 1.0).toFloat().coerceIn(.15f, 4f) }.getOrDefault(1f)
    fun template(json: String): String = runCatching { JSONObject(json).optString("template") }.getOrDefault("")
    fun serialize(context: Context, items: List<CollageItem>, bg: CollageBg, aspect: Float = 1f, template: String = "", document: EditorDocumentInfo? = null): String {
        val root = JSONObject().put("version", 4).put("aspect", aspect.toDouble()).put("template", template)
        document?.let { root.put("document", it.json()) }
        val bgObj = JSONObject()
        when (val b = bg) {
            is CollageBg.Solid -> {
                bgObj.put("type", "solid")
                bgObj.put("color", b.color)
            }
            is CollageBg.Image -> {
                val path = saveBgImage(context, b.bitmap)
                bgObj.put("type", "image")
                bgObj.put("path", requireNotNull(path) { "背景图片保存失败" })
            }
            is CollageBg.Paper -> { bgObj.put("type", "paper"); bgObj.put("texture", b.texture) }
        }
        root.put("bg", bgObj)
        val arr = JSONArray()
        items.forEach { item ->
            val o = JSONObject()
            o.put("id", item.id)
            o.put("type", item.type.name)
            o.put("arcRadius", item.arcRadius.toDouble()); o.put("linkedId", item.linkedId); o.put("shapeKind", item.shapeKind)
            o.put("artWidth", item.artWidth.toDouble()); o.put("artHeight", item.artHeight.toDouble())
            o.put("arrowDx", item.arrowDx.toDouble()); o.put("arrowDy", item.arrowDy.toDouble())
            o.put("doodlePoints", JSONArray().apply { item.doodlePoints.forEach { put(JSONArray().put(it.x.toDouble()).put(it.y.toDouble())) } })
            o.put("brushWidth", item.brushWidth.toDouble()); o.put("brushStyle", item.brushStyle)
            o.put("imageUri", item.imageUri ?: "")
            o.put("offsetX", item.offsetX.toDouble())
            o.put("offsetY", item.offsetY.toDouble())
            o.put("scale", item.scale.toDouble())
            o.put("rotation", item.rotation.toDouble())
            o.put("price", item.price ?: "")
            o.put("text", item.text)
            o.put("fontSize", item.fontSize.toDouble())
            o.put("textColor", item.textColor)
            o.put("fontWeight", item.fontWeight)
            o.put("italic", item.italic)
            o.put("fontFamilyIndex", item.fontFamilyIndex)
            o.put("fontId", item.fontId)
            o.put("letterSpacing", item.letterSpacing.toDouble()); o.put("lineSpacing", item.lineSpacing.toDouble())
            o.put("textOpacity", item.textOpacity.toDouble()); o.put("textAlignIndex", item.textAlignIndex)
            o.put("textShape", item.textShape)
            o.put("textEffect", item.textEffect)
            arr.put(o)
        }
        root.put("items", arr)
        return root.toString()
    }

    fun deserialize(context: Context, json: String): Pair<List<CollageItem>, CollageBg>? = try {
        val root = JSONObject(json)
        val bg = root.optJSONObject("bg")?.let { b ->
            if (b.optString("type") == "paper") {
                CollageBg.Paper(com.healthdiary.app.ui.theme.BgTexture.fromId(b.optString("texture")).id)
            } else if (b.optString("type") == "image") {
                b.optString("path").takeIf { it.isNotEmpty() }
                    ?.let { decodeFile(it, 1600)?.asImageBitmap() }
                    ?.let { CollageBg.Image(it) }
            } else {
                CollageBg.Solid(b.optLong("color", 0xFFFFFFFFL))
            }
        } ?: CollageBg.Solid(0xFFFFFFFFL)
        val arr = root.optJSONArray("items") ?: JSONArray()
        val items = (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            CollageItem(
                id = o.optString("id", "x${System.currentTimeMillis()}"),
                type = runCatching { ItemType.valueOf(o.optString("type")) }.getOrDefault(ItemType.TEXT),
                imageUri = o.optString("imageUri").takeIf { it.isNotEmpty() }
            ).apply {
                doodlePoints = o.optJSONArray("doodlePoints")?.let { points -> (0 until points.length()).mapNotNull { index ->
                    points.optJSONArray(index)?.let { androidx.compose.ui.geometry.Offset(it.optDouble(0).toFloat(), it.optDouble(1).toFloat()) }
                } }.orEmpty()
                brushWidth = o.optDouble("brushWidth", 4.0).toFloat().coerceIn(1f, 80f)
                brushStyle = o.optString("brushStyle", "solid")
                offsetX = o.optDouble("offsetX", 0.0).toFloat()
                offsetY = o.optDouble("offsetY", 0.0).toFloat()
                scale = o.optDouble("scale", 1.0).toFloat()
                rotation = o.optDouble("rotation", 0.0).toFloat()
                price = o.optString("price").takeIf { it.isNotEmpty() }
                text = o.optString("text")
                fontSize = o.optDouble("fontSize", 24.0).toFloat()
                textColor = o.optLong("textColor", 0xFF000000L)
                fontWeight = o.optInt("fontWeight", 400)
                italic = o.optBoolean("italic")
                fontFamilyIndex = if (root.optInt("version", 1) < 2) o.optInt("fontFamilyIndex", 0) + 1 else o.optInt("fontFamilyIndex", 0)
                arcRadius = o.optDouble("arcRadius", 0.0).toFloat(); linkedId = o.optString("linkedId"); shapeKind = o.optString("shapeKind", "ring")
                artWidth = o.optDouble("artWidth", 80.0).toFloat(); artHeight = o.optDouble("artHeight", 80.0).toFloat()
                arrowDx = o.optDouble("arrowDx", 0.0).toFloat(); arrowDy = o.optDouble("arrowDy", 0.0).toFloat()
                fontId = o.optString("fontId", "legacy")
                letterSpacing = o.optDouble("letterSpacing", 0.0).toFloat()
                lineSpacing = o.optDouble("lineSpacing", 1.0).toFloat()
                textOpacity = o.optDouble("textOpacity", 1.0).toFloat()
                textAlignIndex = o.optInt("textAlignIndex", 1)
                textShape = o.optInt("textShape", 0).coerceIn(0, 3)
                textEffect = o.optInt("textEffect", 0).coerceIn(0, 2)
            }
        }
        items to bg
    } catch (_: Exception) {
        null
    }

    private fun saveBgImage(context: Context, img: ImageBitmap): String? = synchronized(savedBackgrounds) {
        savedBackgrounds[img]?.takeIf { File(it).isFile }?.let { return@synchronized it }
        try {
        val dir = File(context.filesDir, "collage").apply { mkdirs() }
        val f = File(dir, "bg_${System.nanoTime()}.png")
        f.outputStream().use { out ->
            img.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        f.absolutePath.also { savedBackgrounds[img] = it }
        } catch (_: Exception) { null }
    }

    private fun decodeFile(path: String, maxDim: Int): Bitmap? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        var sample = 1
        while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) sample *= 2
        BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
    } catch (_: Exception) {
        null
    }
}
