package com.healthdiary.app.util

/** U²-NetP's fused output is foreground confidence; never invert it. */
internal object U2NetMask {
    fun normalize(values: FloatArray): FloatArray? {
        if (values.isEmpty() || values.any { !it.isFinite() }) return null
        val low = values.minOrNull() ?: return null
        val high = values.maxOrNull() ?: return null
        val range = high - low
        // No contrast means there is no usable foreground, rather than an opaque square.
        if (!range.isFinite() || range <= 1e-6f) return null
        return FloatArray(values.size) { ((values[it] - low) / range).coerceIn(0f, 1f) }
    }

    fun softAlpha(confidence: Float): Int =
        if (!confidence.isFinite()) 0
        else (((confidence - 0.25f) / 0.35f).coerceIn(0f, 1f) * 255f).toInt()
}
