package com.healthdiary.app.util

import kotlin.math.sqrt

/** Colour helpers shared by on-device mask processing and JVM image regression tests. */
internal object CutoutColors {
    fun red(c: Int) = c ushr 16 and 255
    fun green(c: Int) = c ushr 8 and 255
    fun blue(c: Int) = c and 255

    fun distance(a: Int, b: Int): Float {
        val r = red(a) - red(b)
        val g = green(a) - green(b)
        val bDiff = blue(a) - blue(b)
        return sqrt((r * r + g * g + bDiff * bDiff).toDouble()).toFloat()
    }

    fun background(pixels: IntArray, w: Int, h: Int): Int {
        val samples = ArrayList<Int>()
        val step = maxOf(1, minOf(w, h) / 20)
        for (x in 0 until w step step) { samples.add(pixels[x]); samples.add(pixels[(h - 1) * w + x]) }
        for (y in 0 until h step step) { samples.add(pixels[y * w]); samples.add(pixels[y * w + w - 1]) }
        fun median(channel: (Int) -> Int) = samples.map(channel).sorted()[samples.size / 2]
        return (255 shl 24) or (median(::red) shl 16) or (median(::green) shl 8) or median(::blue)
    }
}
