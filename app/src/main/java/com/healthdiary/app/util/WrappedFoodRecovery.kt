package com.healthdiary.app.util

/** Recover a bounded food/package silhouette even when a hand connects it to the frame.
 * Only alpha changes. This cannot reconstruct food hidden behind the package.
 */
internal object WrappedFoodRecovery {
    fun recover(alpha: IntArray, confidence: IntArray, pixels: IntArray, background: BooleanArray, w: Int, h: Int): BooleanArray {
        require(w > 0 && h > 0 && listOf(alpha.size, confidence.size, pixels.size, background.size).all { it == w * h })
        val hand = BooleanArray(alpha.size)
        val queue = IntArray(alpha.size)
        var head = 0
        var tail = 0
        fun seed(i: Int) {
            // Colour alone would also seed wood tables and warm food from the frame.
            // A hand seed must have foreground evidence from the actual model.
            if (!hand[i] && confidence[i] >= 64 && skin(pixels[i])) {
                hand[i] = true; queue[tail++] = i
            }
        }
        for (x in 0 until w) { seed(x); seed((h - 1) * w + x) }
        for (y in 0 until h) { seed(y * w); seed(y * w + w - 1) }
        while (head < tail) neighbors(queue[head++], w, h, ::seed)
        // A skin-coloured food inside the image is never a hand seed.
        if (tail == 0) return hand
        if (tail > alpha.size * .40f) return BooleanArray(alpha.size)
        val visited = BooleanArray(alpha.size)
        var boundedSubject = false
        for (start in alpha.indices) {
            if (visited[start] || hand[start] || confidence[start] < 128) continue
            head = 0; tail = 1; queue[0] = start; visited[start] = true
            var foreground = 0
            var touchesFrame = false
            var left = w; var right = 0; var top = h; var bottom = 0
            while (head < tail) {
                val i = queue[head++]
                val x = i % w; val y = i / w
                left = minOf(left, x); right = maxOf(right, x)
                top = minOf(top, y); bottom = maxOf(bottom, y)
                if (x == 0 || y == 0 || x == w - 1 || y == h - 1) touchesFrame = true
                if (confidence[i] >= 128) foreground++
                neighbors(i, w, h) { n ->
                    if (!visited[n] && !hand[n] && (!background[n] || confidence[n] >= 128)) {
                        visited[n] = true; queue[tail++] = n
                    }
                }
            }
            val bounds = (right - left + 1) * (bottom - top + 1)
            // Reject background leaks and tiny adjacent objects. Require substantial food
            // evidence, while allowing a wrapper to cover most of the photographed item.
            if (!touchesFrame && foreground >= maxOf(4, w * h / 250) &&
                foreground * 5 >= tail && tail * 2 >= bounds && tail <= w * h * .65f) {
                for (i in 0 until tail) alpha[queue[i]] = 255
                boundedSubject = true
            }
        }
        if (!boundedSubject) {
            // Complex rooms do not have a single background colour. A bounded piece
            // of model foreground is sufficient evidence even when colour flood-fill
            // cannot find the complete package silhouette.
            visited.fill(false)
            for (start in alpha.indices) {
                if (visited[start] || hand[start] || confidence[start] < 128) continue
                head = 0; tail = 1; queue[0] = start; visited[start] = true
                var frameSides = 0
                while (head < tail) {
                    val i = queue[head++]
                    if (i % w == 0) frameSides = frameSides or 1
                    if (i % w == w - 1) frameSides = frameSides or 2
                    if (i < w) frameSides = frameSides or 4
                    if (i >= (h - 1) * w) frameSides = frameSides or 8
                    neighbors(i, w, h) { n ->
                        if (!visited[n] && !hand[n] && confidence[n] >= 128) {
                            visited[n] = true; queue[tail++] = n
                        }
                    }
                }
                if (Integer.bitCount(frameSides) <= 1 && tail >= maxOf(8, w * h / 100)) boundedSubject = true
            }
        }
        // A complete bottle needs its hand removed too: removal must not depend on
        // whether the model happened to leave holes in the bottle/package.
        if (boundedSubject) {
            protectTranslucentBody(hand, confidence, w, h)
            for (i in alpha.indices) if (hand[i]) alpha[i] = 0
            return hand
        }
        return BooleanArray(alpha.size)
    }

    /** Skin seen through a narrow, upright transparent object belongs inside its
     * visible outline. Keep spans supported by glass highlights on both sides. */
    private fun protectTranslucentBody(hand: BooleanArray, confidence: IntArray, w: Int, h: Int) {
        var top = h; var bottom = 0
        for (i in confidence.indices) if (confidence[i] >= 192 && !hand[i]) {
            top = minOf(top, i / w); bottom = maxOf(bottom, i / w)
        }
        if (top >= bottom) return
        var l = w; var r = 0
        for (y in top..minOf(bottom, top + (bottom - top) / 3)) for (x in 0 until w) {
            if (confidence[y * w + x] >= 192 && !hand[y * w + x]) { l = minOf(l, x); r = maxOf(r, x) }
        }
        val width = r - l + 1
        if (width < w / 12 || bottom - top < width * 1.6f || width > w * .6f) return
        val center = (l + r) / 2
        for (y in top..bottom) {
            var left = w; var right = -1
            for (x in maxOf(0, center - width / 2)..minOf(w - 1, center + width / 2)) {
                val i = y * w + x
                if (!hand[i] && confidence[i] >= 128) { left = minOf(left, x); right = maxOf(right, x) }
            }
            if (right - left >= width * .45f) for (x in left..right) hand[y * w + x] = false
        }
    }

    private fun skin(c: Int): Boolean {
        val r = c ushr 16 and 255; val g = c ushr 8 and 255; val b = c and 255
        val cb = 128f - .168736f * r - .331264f * g + .5f * b
        val cr = 128f + .5f * r - .418688f * g - .081312f * b
        return r > 60 && g > 35 && b > 20 && r > g && r > b &&
            cb in 85f..127f && cr in 135f..173f
    }

    private inline fun neighbors(i: Int, w: Int, h: Int, visit: (Int) -> Unit) {
        if (i % w > 0) visit(i - 1)
        if (i % w < w - 1) visit(i + 1)
        if (i >= w) visit(i - w)
        if (i < (h - 1) * w) visit(i + w)
    }
}
