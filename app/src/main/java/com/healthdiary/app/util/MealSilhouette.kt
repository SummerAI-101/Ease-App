package com.healthdiary.app.util

import android.graphics.Rect

/**
 * Cleanly finalize a food/meal silhouette:
 * - Preserves legitimate multi-dish subjects without bridging table gaps via a convex hull;
 * - Drops tiny disconnected specks and small frame-edge background clutter (e.g. pepper mills, chair corners);
 * - Recovers large pale textured surfaces (e.g. close-up white rice boxes) washed out by global normalization.
 */
internal object MealSilhouette {
    fun finish(alpha: IntArray, rgb: IntArray, width: Int, height: Int, portrait: Boolean): IntArray {
        val primary = SubjectPromptPlan.mainComponent(alpha, width, height)
        val mainCount = primary.count { it }
        if (mainCount < 4) return alpha

        val footprint = bounds(primary, width, height)
        val recovered = if (portrait && footprint.width() >= width * .65f && footprint.bottom >= height * .88f)
            recoverPaleSurface(alpha, rgb, width, height) else alpha

        val cleaned = removeStrayAndEdgeClutter(recovered, primary, width, height, mainCount)
        return SubjectMaskRefinement.refine(cleaned, width, height)
    }

    /**
     * Strip tiny disconnected specks and small frame-edge clutter (pepper grinders, box flaps, chair corners)
     * while keeping genuine interior secondary dishes/drinks (e.g. side dish, beverage cup, sauce bowl).
     */
    internal fun removeStrayAndEdgeClutter(
        alpha: IntArray,
        primary: BooleanArray,
        width: Int,
        height: Int,
        mainCount: Int
    ): IntArray {
        val total = width * height
        val minKeepInterior = maxOf(total / 65, mainCount / 10)
        val minKeepEdge = maxOf(total / 18, mainCount / 3)
        val seen = BooleanArray(alpha.size)
        val keep = BooleanArray(alpha.size) { primary[it] }
        val queue = IntArray(alpha.size)
        for (start in alpha.indices) {
            if (seen[start] || primary[start] || alpha[start] < 128) continue
            var head = 0
            var tail = 1
            var touchesFrame = false
            queue[0] = start
            seen[start] = true
            while (head < tail) {
                val i = queue[head++]
                val x = i % width
                val y = i / width
                if (x <= 1 || x >= width - 2 || y <= 1 || y >= height - 2) touchesFrame = true
                fun visit(j: Int) {
                    if (!seen[j] && !primary[j] && alpha[j] >= 128) {
                        seen[j] = true
                        queue[tail++] = j
                    }
                }
                if (x > 0) visit(i - 1)
                if (x + 1 < width) visit(i + 1)
                if (y > 0) visit(i - width)
                if (y + 1 < height) visit(i + width)
            }
            val threshold = if (touchesFrame) minKeepEdge else minKeepInterior
            if (tail >= threshold) {
                for (k in 0 until tail) keep[queue[k]] = true
            }
        }
        return IntArray(alpha.size) { i ->
            if (keep[i]) alpha[i]
            else if (alpha[i] < 128) alpha[i] else 0
        }
    }

    /** A large textured pale surface can be washed out by global mask normalization. */
    private fun recoverPaleSurface(alpha: IntArray, rgb: IntArray, width: Int, height: Int): IntArray {
        val pale = IntArray(alpha.size)
        var textured = 0
        val insetX = maxOf(3, width / 24)
        val insetY = maxOf(3, height / 24)
        fun brightness(pixel: Int) = (pixel ushr 8) and 255
        for (y in insetY until height - insetY) for (x in insetX until width - insetX) {
            val i = y * width + x
            val red = rgb[i] ushr 16 and 255
            val green = brightness(rgb[i])
            val blue = rgb[i] and 255
            val low = minOf(red, green, blue)
            if (low < 108 || maxOf(red, green, blue) - low > 55) continue
            pale[i] = 255
            if (kotlin.math.abs(brightness(rgb[i - 2]) - brightness(rgb[i + 2])) > 12 ||
                kotlin.math.abs(brightness(rgb[i - width * 2]) - brightness(rgb[i + width * 2])) > 12) textured++
        }
        if (textured < alpha.size / 6) return alpha
        val connected = SubjectPromptPlan.mainComponent(pale, width, height)
        if (connected.count { it } < alpha.size * .43f) return alpha
        val anchor = connected.indices.count { connected[it] && alpha[it] >= 128 }
        if (anchor < alpha.size / 12) return alpha
        return IntArray(alpha.size) { if (connected[it]) 255 else alpha[it] }
    }

    private fun bounds(selected: BooleanArray, width: Int, height: Int): Rect {
        val result = Rect(width, height, 0, 0)
        for (i in selected.indices) if (selected[i]) {
            val x = i % width
            val y = i / width
            result.left = minOf(result.left, x)
            result.top = minOf(result.top, y)
            result.right = maxOf(result.right, x + 1)
            result.bottom = maxOf(result.bottom, y + 1)
        }
        return result
    }
}
