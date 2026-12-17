package com.healthdiary.app.util

import kotlin.math.roundToInt

/** Treat food and its enclosing plate as one subject, feathering only the outer edge. */
internal object SubjectMaskRefinement {
    fun refine(mask: IntArray, width: Int, height: Int): IntArray {
        require(width > 0 && height > 0 && mask.size.toLong() == width.toLong() * height)
        val clean = IntArray(mask.size) { mask[it].coerceIn(0, 255) }
        val closed = extremum(extremum(clean, width, height, true), width, height, false)
        val solid = fillInterior(closed, width, height)
        val feathered = blur(blur(solid, width, height), width, height)
        return IntArray(mask.size) { i ->
            (((feathered[i] / 255f - .15f) / .60f).coerceIn(0f, 1f) * 255f).roundToInt()
        }
    }

    /**
     * Keep exterior transparency, but make the enclosed silhouette opaque. Model confidence
     * can dip inside a plate (especially around food); those dips must not become cut edges.
     * Exterior soft pixels remain intact, and separate subjects are never joined.
     */
    fun fillInterior(alpha: IntArray, width: Int, height: Int): IntArray {
        require(width > 0 && height > 0 && alpha.size.toLong() == width.toLong() * height)
        val outside = BooleanArray(alpha.size)
        val queue = IntArray(alpha.size)
        var head = 0
        var tail = 0
        fun visit(i: Int) {
            if (!outside[i] && alpha[i] < 128) {
                outside[i] = true
                queue[tail++] = i
            }
        }
        for (x in 0 until width) {
            visit(x)
            visit((height - 1) * width + x)
        }
        for (y in 0 until height) {
            visit(y * width)
            visit(y * width + width - 1)
        }
        while (head < tail) {
            val i = queue[head++]
            val x = i % width
            if (x > 0) visit(i - 1)
            if (x + 1 < width) visit(i + 1)
            if (i >= width) visit(i - width)
            if (i + width < alpha.size) visit(i + width)
        }
        return IntArray(alpha.size) { if (outside[it]) alpha[it] else 255 }
    }

    private fun extremum(src: IntArray, w: Int, h: Int, maximum: Boolean): IntArray {
        val horizontal = IntArray(src.size)
        val out = IntArray(src.size)
        for (y in 0 until h) for (x in 0 until w) {
            var value = if (maximum) 0 else 255
            for (xx in maxOf(0, x - 1)..minOf(w - 1, x + 1)) {
                value = if (maximum) maxOf(value, src[y * w + xx]) else minOf(value, src[y * w + xx])
            }
            horizontal[y * w + x] = value
        }
        for (y in 0 until h) for (x in 0 until w) {
            var value = if (maximum) 0 else 255
            for (yy in maxOf(0, y - 1)..minOf(h - 1, y + 1)) {
                value = if (maximum) maxOf(value, horizontal[yy * w + x]) else minOf(value, horizontal[yy * w + x])
            }
            out[y * w + x] = value
        }
        return out
    }

    private fun blur(src: IntArray, w: Int, h: Int): IntArray {
        val horizontal = IntArray(src.size)
        val out = IntArray(src.size)
        for (y in 0 until h) for (x in 0 until w) {
            val left = maxOf(0, x - 1)
            val right = minOf(w - 1, x + 1)
            var total = 0
            for (xx in left..right) total += src[y * w + xx]
            horizontal[y * w + x] = total / (right - left + 1)
        }
        for (y in 0 until h) for (x in 0 until w) {
            val top = maxOf(0, y - 1)
            val bottom = minOf(h - 1, y + 1)
            var total = 0
            for (yy in top..bottom) total += horizontal[yy * w + x]
            out[y * w + x] = total / (bottom - top + 1)
        }
        return out
    }
}
