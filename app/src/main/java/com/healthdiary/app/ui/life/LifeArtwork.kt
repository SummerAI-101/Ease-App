package com.healthdiary.app.ui.life

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Typeface
import com.healthdiary.app.data.fonts.BundledFonts
import com.healthdiary.app.ui.collage.*
import org.json.JSONObject
import java.util.UUID

internal val lifeTemplates = listOf("清透日记", "随性手账", "生活杂志", "电影胶片", "时光轨迹", "自由散点")
internal val periodNames = mapOf("day" to "生活胶囊", "week" to "生活周刊", "month" to "生活月刊", "year" to "年度回忆")
internal data class LifeCanvas(val items: List<CollageItem>, val background: CollageBg, val aspect: Float, val template: String)

/** All artwork coordinates use a density-independent 600-unit wide document, never device pixels. */
internal fun createLifeCanvas(sources: List<LifeSource>, range: LifeRange, template: Int, aspect: Float, title: String): LifeCanvas {
    val h = 600f / aspect
    val items = mutableListOf<CollageItem>()
    val film = template == 3
    val ink = if (film) 0xFFF6F2EAL else 0xFF1D2330L
    fun text(value: String, x: Float, y: Float, size: Float = 19f, weight: Int = 400, rotation: Float = 0f, elementId: String = UUID.randomUUID().toString()) {
        items += CollageItem(elementId, ItemType.TEXT).apply {
            text = value; offsetX = x - 300; offsetY = y - h / 2; fontSize = size; fontWeight = weight
            textColor = ink; fontId = "system"; textAlignIndex = 1; this.rotation = rotation
        }
    }
    fun block(x: Float, y: Float, w: Float, height: Float, color: Long) {
        items += CollageItem(UUID.randomUUID().toString(), ItemType.SHAPE).apply {
            shapeKind = "rect"; artWidth = w; artHeight = height; offsetX = x - 300; offsetY = y - h / 2; textColor = color
        }
    }
    fun photo(path: String, x: Float, y: Float, size: Float, rotate: Float = 0f) {
        items += CollageItem(UUID.randomUUID().toString(), ItemType.STICKER, path).apply {
            offsetX = x - 300; offsetY = y - h / 2; scale = size / 120f; rotation = rotate
        }
    }
    val photos = sources.mapNotNull { it.photo }.distinct()
    val captions = sources.filter { it.text.isNotBlank() }
    val date = if (range.start == range.end) range.start.toString() else "${range.start} — ${range.end}"
    text(date, 300f, 42f, 14f)
    text(title.chunked(if (template == 2) 12 else 18).joinToString("\n"), 300f, 103f, if (template == 2) 35f else 28f, 600, elementId = "life_title")
    val top = 175f
    val available = (h - top - 205).coerceAtLeast(200f)
    when (template) {
        0 -> {
            if (photos.isNotEmpty()) {
                if (photos.size <= 3) {
                    photo(photos.first(), if (photos.size == 1) 300f else 230f, top + available / 2, minOf(350f, available - 10))
                    photos.drop(1).forEachIndexed { i, path -> photo(path, 475f, top + (i + .5f) * available / (photos.size - 1), minOf(155f, available / (photos.size - 1) - 12)) }
                } else {
                    val rows = (photos.size + 1) / 2
                    photos.forEachIndexed { i, path -> photo(path, 175f + i % 2 * 250, top + (i / 2 + .5f) * available / rows, minOf(240f, available / rows - 12)) }
                }
            }
        }
        1 -> {
            val rows = ((photos.size + 1) / 2).coerceAtLeast(1)
            photos.forEachIndexed { i, path ->
                val x = if (i % 2 == 0) 170f else 425f
                val y = top + (i / 2 + .5f) * available / rows
                block(x, y, 225f, minOf(245f, available / rows), 0xFFFFFFFF)
                photo(path, x, y - 10, minOf(200f, available / rows - 25), if (i % 2 == 0) -6f else 5f)
            }
            if (photos.isEmpty()) { block(300f, top + available / 2, 470f, available * .7f, 0xFFFFFFFF); text("留一点空间 给今天", 300f, top + 40, 21f, rotation = -3f) }
        }
        2 -> {
            block(300f, 150f, 510f, 3f, ink)
            photos.firstOrNull()?.let { photo(it, 300f, top + available * .32f, minOf(500f, available * .7f)) }
            val remaining = photos.drop(1)
            remaining.forEachIndexed { i, path ->
                val cols = remaining.size.coerceAtMost(3)
                val rows = (remaining.size + cols - 1) / cols
                photo(path, 300f + (i % cols - (cols - 1) / 2f) * 175f,
                    top + available * .65f + (i / cols + .5f) * available * .35f / rows, minOf(160f, available * .35f / rows - 8))
            }
            if (photos.isEmpty()) text("记录里的生活\n由你来定义", 300f, top + available / 2, 32f, 600)
        }
        3 -> {
            val rows = ((photos.size + 2) / 3).coerceAtLeast(1)
            for (r in 0 until rows) {
                val cy = top + (r + .5f) * available / rows
                block(300f, cy, 555f, available / rows - 10, 0xFF111318)
                for (j in 0..14) { block(45f + j * 36f, cy - (available / rows - 25) / 2, 12f, 6f, 0xFFB0B0A8); block(45f + j * 36f, cy + (available / rows - 25) / 2, 12f, 6f, 0xFFB0B0A8) }
            }
            photos.forEachIndexed { i, path -> photo(path, 120f + i % 3 * 180, top + (i / 3 + .5f) * available / rows, minOf(165f, available / rows - 45)) }
            if (photos.isEmpty()) text("没有照片 也是一帧生活", 300f, top + available / 2, 22f)
        }
        4 -> {
            block(75f, top + available / 2, 2f, available, 0xFF9AAFDC)
            val nodes = sources.filter { it.text.isNotBlank() || it.photo != null }
            val step = available / nodes.size.coerceAtLeast(1)
            nodes.forEachIndexed { i, source ->
                val y = top + (i + .5f) * step
                block(75f, y, 10f, 10f, 0xFF5577E8)
                text(source.date.drop(5), 140f, y - 8, minOf(15f, step * .3f))
                if (source.photo != null) photo(source.photo, 450f, y, minOf(100f, step - 8))
                text(source.text.chunked(15).joinToString("\n"), 280f, y + 8, minOf(17f, step * .25f))
            }
        }
        else -> {
            val rows = ((photos.size + 1) / 2).coerceAtLeast(1)
            photos.forEachIndexed { i, path -> photo(path, if (i % 2 == 0) 175f else 430f,
                top + (i / 2 + .5f) * available / rows + if (i % 2 == 0) 8 else -8,
                minOf(230f, available / rows - 20), if (i % 2 == 0) -9f else 8f) }
            if (photos.isEmpty()) captions.forEachIndexed { i, c -> text(c.text.chunked(16).joinToString("\n"), if (i % 2 == 0) 220f else 380f, top + (i + .5f) * available / captions.size.coerceAtLeast(1), minOf(22f, available / captions.size.coerceAtLeast(1) / 4), rotation = if (i % 2 == 0) -5f else 4f) }
        }
    }
    // Keep all selected facts available as editable text, with bounded line lengths.
    if (template != 4 && !(template == 5 && photos.isEmpty())) {
        val lines = captions.map { (if (range.start != range.end) it.date.drop(5) + " · " else "") + it.text }
            .flatMap { it.chunked(29) }
        text(if (lines.isEmpty()) "今天的留白 也可以收藏" else lines.joinToString("\n"), 300f,
            if (photos.isEmpty() && template == 0) top + available / 2 else h - 110f,
            if (photos.isEmpty() && template == 0) 22f else if (lines.size > 5) 11f else 16f)
    }
    text("Ease · ${lifeTemplates[template]}", 300f, h - 23f, 12f)
    return LifeCanvas(items, CollageBg.Solid(if (film) 0xFF24272EL else if (template == 1) 0xFFFAF5E9L else 0xFFFFFEFAL), aspect, lifeTemplates[template])
}
internal fun encodeLifeCanvas(context: Context, canvas: LifeCanvas): String = CollageDraft.serialize(context, canvas.items, canvas.background, canvas.aspect, canvas.template)
internal fun decodeLifeCanvas(context: Context, store: LifeStore, json: String): LifeCanvas {
    val root = JSONObject(json)
    val items = root.getJSONArray("items")
    for (i in 0 until items.length()) {
        val item = items.getJSONObject(i)
        val path = item.optString("imageUri")
        if (path.isNotBlank()) item.put("imageUri", store.resolve(path))
    }
    val pair = requireNotNull(CollageDraft.deserialize(context, root.toString())) { "作品暂不可用 原稿已保留" }
    return LifeCanvas(pair.first, pair.second, CollageDraft.aspect(json), CollageDraft.template(json))
}
internal fun portableCanvas(context: Context, store: LifeStore, canvas: LifeCanvas): String {
    val json = JSONObject(encodeLifeCanvas(context, canvas)); val items = json.getJSONArray("items")
    for (i in 0 until items.length()) {
        val item = items.getJSONObject(i); val path = item.optString("imageUri")
        if (path.isNotBlank()) item.put("imageUri", store.retain(path))
    }
    return json.toString()
}
internal fun lifeBitmap(context: Context, canvas: LifeCanvas, width: Int = 900,
    titleFont: String = BundledFonts.shareTitleId, bodyFont: String = BundledFonts.shareBodyId): Bitmap {
    val items = canvas.items.map { item ->
        if (item.type == ItemType.TEXT && item.fontId == "system") item.snapshotCopy().apply {
            fontId = if (id == "life_title") titleFont else bodyFont
        } else item
    }
    return requireNotNull(renderCollage(items, 1f, 600, canvas.background, Typeface.DEFAULT, canvas.aspect, context, width))
}

internal fun lifeExportBitmap(context: Context, canvas: LifeCanvas): Bitmap {
    try { return lifeBitmap(context, canvas, (3000 * minOf(1f, canvas.aspect)).toInt()) }
    catch (_: OutOfMemoryError) {
        try { return lifeBitmap(context, canvas, (1800 * minOf(1f, canvas.aspect)).toInt()) }
        catch (_: OutOfMemoryError) { throw IllegalStateException("可用内存不足 请稍后再导出；草稿已保留") }
    }
}
