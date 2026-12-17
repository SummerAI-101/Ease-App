package com.healthdiary.app.ui.theme

import kotlin.math.pow

/** Shared material policy. Region luminance is in linear light, not sRGB average. */
enum class WallpaperRole { TEXT, GLASS, CONTENT }

enum class WallpaperStyle(val id: String, val label: String, val detail: String) {
    AUTO("auto", "自动", "根据照片选择明暗，阅读保持清晰"),
    SOFT("soft", "柔光", "清透冷白，适合明亮照片"),
    DUSK("dusk", "暮色", "柔和深灰，适合夜景与暗色照片"),
    BLEND("blend", "暖融", "温润米色，适合人像与自然风景");

    companion object {
        fun fromId(id: String) = entries.firstOrNull { it.id == id } ?: AUTO
    }
}

/** Safe, deterministic material while decoding/analysis is unavailable. */
fun fallbackWallpaperAnalysis() = WallpaperAnalysis(1, 1,
    listOf(WallpaperCell(.5f, 1f, 0f, 1f)))

val LocalWallpaperRole = androidx.compose.runtime.staticCompositionLocalOf { WallpaperRole.CONTENT }

fun customBackgroundAlpha(
    region: WallpaperCell, lightText: Boolean, role: WallpaperRole,
    preference: Float = .86f, protect: Boolean = true
): Float {
    val complexity = if (protect) region.complexity.coerceIn(0f, 1f) else 0f
    // Conservative local range: a busy cell needs protection against both extremes.
    val background = (if (protect) {
        if (lightText) maxOf(region.maximum, region.luminance + complexity * .35f)
        else minOf(region.minimum, region.luminance - complexity * .35f)
    } else region.luminance).coerceIn(0f, 1f)
    // Alpha blending happens in sRGB. Convert the sampled linear luminance before solving.
    fun encoded(value: Float): Float = if (value <= .0031308f) value * 12.92f
        else (1.055 * value.toDouble().pow(1.0 / 2.4) - .055).toFloat()
    val bg = encoded(background)
    val target = encoded(if (lightText) .07f else .55f)
    val required = if (lightText) ((bg - target) / (bg - .15f).coerceAtLeast(.01f))
        else ((target - bg) / (.985f - bg).coerceAtLeast(.01f))
    val floor = when (role) { WallpaperRole.TEXT -> .04f; WallpaperRole.GLASS -> .14f; WallpaperRole.CONTENT -> .38f }
    return maxOf(required, floor + complexity * .15f + (preference - .86f) * .30f).coerceIn(.02f, .86f)
}
