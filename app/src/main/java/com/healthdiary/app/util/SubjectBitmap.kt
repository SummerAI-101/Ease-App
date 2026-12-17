package com.healthdiary.app.util

import android.graphics.Bitmap

/** Return a tight bitmap with a little breathing room. Caller owns only a new result. */
internal object SubjectBitmap {
    fun hasVisiblePixels(bitmap: Bitmap): Boolean {
        val row = IntArray(bitmap.width)
        for (y in 0 until bitmap.height) {
            bitmap.getPixels(row, 0, bitmap.width, 0, y, bitmap.width, 1)
            if (row.any { (it ushr 24) >= 24 }) return true
        }
        return false
    }

    fun trim(bitmap: Bitmap): Bitmap {
        val w = bitmap.width; val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        var l = w; var t = h; var r = -1; var b = -1
        for (i in pixels.indices) if ((pixels[i] ushr 24) >= 24) {
            l = minOf(l, i % w); r = maxOf(r, i % w)
            t = minOf(t, i / w); b = maxOf(b, i / w)
        }
        if (r < l || b < t) return bitmap
        val pad = maxOf(2, (maxOf(r - l + 1, b - t + 1) * .025f).toInt())
        l = maxOf(0, l - pad); t = maxOf(0, t - pad)
        r = minOf(w - 1, r + pad); b = minOf(h - 1, b + pad)
        return if (l == 0 && t == 0 && r == w - 1 && b == h - 1) bitmap
        else Bitmap.createBitmap(bitmap, l, t, r - l + 1, b - t + 1)
    }
}
