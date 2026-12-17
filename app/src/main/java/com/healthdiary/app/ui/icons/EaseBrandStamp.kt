package com.healthdiary.app.ui.icons

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.healthdiary.app.R

/** Canvas exports share the exact same artwork as Compose branding. */
fun drawEaseBrandStamp(canvas: Canvas, context: Context, left: Float, top: Float, size: Float) {
    val bitmap = BitmapFactory.decodeResource(context.resources, R.drawable.ease_brand_icon)
    val save = canvas.save()
    try {
        val bounds = RectF(left, top, left + size, top + size)
        val clip = Path().apply { addRoundRect(bounds, size * .22f, size * .22f, Path.Direction.CW) }
        canvas.clipPath(clip)
        canvas.drawBitmap(bitmap, null, bounds, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    } finally {
        canvas.restoreToCount(save)
        bitmap.recycle()
    }
}
