package com.healthdiary.app.ui.collage

import android.content.Context
import android.graphics.*
import android.net.Uri
import android.text.TextPaint
import kotlin.math.min
import java.io.File

internal fun renderCollage(items: List<CollageItem>, density: Float, canvasPx: Int, bg: CollageBg, collageExportTypeface: Typeface?, aspect: Float = 1f, exportContext: Context? = null, outputWidth: Int = 1600): Bitmap? {
    if (canvasPx <= 0) return null
    val bmp = Bitmap.createBitmap(outputWidth, (outputWidth.toFloat() / aspect).toInt().coerceIn(1, 12000), Bitmap.Config.ARGB_8888)
    try {
        val canvas = Canvas(bmp)
        canvas.scale(outputWidth.toFloat() / canvasPx, outputWidth.toFloat() / canvasPx)
        drawArtworkBackground(canvas,bg,canvasPx.toFloat(),canvasPx/aspect,density)
        val half = canvasPx / 2f
        val baseStickerPx = 120f * density
        val fontScale = density

        items.forEach { item ->
        val cx = half + item.offsetX
        val cy = half / aspect + item.offsetY
        when (item.type) {
            ItemType.STICKER -> {
                val image = item.imageUri?.let { decodeFile(it, 1600, exportContext) } ?: error("作品图片不可用 · 请重新添加")
                // 按图片实际宽高比等比例缩放绘制（与预览端 aspect-fit 一致），绝不裁成正方形/拉伸
                val fit = min(baseStickerPx / image.width, baseStickerPx / image.height)
                val matrix = Matrix().apply {
                    setTranslate(cx, cy)
                    preRotate(item.rotation)
                    preScale(item.scale, item.scale)
                    preScale(fit, fit)
                    preTranslate(-image.width / 2f, -image.height / 2f)
                }
                canvas.drawBitmap(image, matrix, null)
                item.price?.let { price ->
                    canvas.save(); canvas.translate(cx,cy); canvas.rotate(item.rotation); canvas.scale(item.scale,item.scale)
                    drawPriceBadge(canvas,0f,0f,image.width*fit,image.height*fit,0f,density,price)
                    canvas.restore()
                }
                image.recycle()
            }
            ItemType.SHAPE -> {
                canvas.save(); canvas.translate(cx, cy); canvas.rotate(item.rotation); canvas.scale(item.scale, item.scale)
                drawCollageShape(canvas, item, 0f, 0f); canvas.restore()
            }
            ItemType.TEXT -> {
                if (item.text.isBlank()) return@forEach
                val paint = collageTextPaint(item, fontScale, if (item.fontId == "legacy") collageExportTypeface else com.healthdiary.app.data.fonts.FontRepository.getExportTypeface(item.fontId))
                val matrix = Matrix().apply {
                    setTranslate(cx, cy)
                    preRotate(item.rotation)
                    preScale(item.scale, item.scale)
                }
                canvas.save()
                canvas.concat(matrix)
                drawCollageText(canvas, item, paint)
                canvas.restore()
            }
        }
        }
        return bmp
    } catch (failure: Throwable) {
        bmp.recycle()
        throw failure
    }
}

internal fun drawPriceBadge(
    canvas: Canvas,
    cx: Float,
    cy: Float,
    stickerW: Float,
    stickerH: Float,
    rotation: Float,
    density: Float,
    price: String
) {
    val display = if (price.startsWith("¥")) price else "¥$price"
    val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF8D6E63.toInt()
        textAlign = Paint.Align.CENTER
        textSize = 9f * density
        typeface = Typeface.create("cursive", Typeface.BOLD)
    }
    val padH = 4f * density
    val padV = 2f * density
    val badgeW = textPaint.measureText(display) + padH * 2
    val badgeH = textPaint.textSize + padV * 2
    // 右上角：向右伸出贴纸边界 10dp、距顶部 16dp（与屏幕上小价签一致，避开删除 ×）
    val x = cx + stickerW / 2f + 10f * density - badgeW
    val y = cy - stickerH / 2f + 16f * density
    canvas.save()
    canvas.rotate(rotation, cx, cy)
    canvas.rotate(-4f, x + badgeW / 2f, y + badgeH / 2f)   // 手写微倾
    val rect = RectF(x, y, x + badgeW, y + badgeH)
    val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFE0B2.toInt() }  // 米黄价签
    canvas.drawRoundRect(rect, 4f * density, 4f * density, bg)
    canvas.drawText(display, rect.centerX(), y + badgeH / 2f - (textPaint.fontMetrics.ascent + textPaint.fontMetrics.descent) / 2f, textPaint)
    canvas.restore()
}

internal fun decodeUri(context: Context, uri: Uri, maxDim: Int): Bitmap? = try {
    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
    decodeBytes(bytes, maxDim)
} catch (_: Exception) {
    null
}

internal fun decodeFile(path: String, maxDim: Int, context: Context? = null): Bitmap? {
    return try {
        if (path == "res://ease_brand_icon" && context != null) {
            BitmapFactory.decodeResource(context.resources, com.healthdiary.app.R.drawable.ease_brand_icon)
        } else if (path.startsWith("food-visual://") && context != null) {
            com.healthdiary.app.ui.components.savedCollageFoodSticker(context,
                Uri.decode(path.removePrefix("food-visual://")), maxDim).copy(Bitmap.Config.ARGB_8888, false)
        } else {
            val bytes = if (path.startsWith("asset://")) context?.assets?.open(path.removePrefix("asset://"))?.use { it.readBytes() } ?: return null else File(path).readBytes()
            decodeBytes(bytes, maxDim)
        }
    } catch (_: Exception) { null }
}

private fun decodeBytes(bytes: ByteArray, maxDim: Int): Bitmap? = try {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var sample = 1
    while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) sample *= 2
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
} catch (_: Exception) {
    null
}

