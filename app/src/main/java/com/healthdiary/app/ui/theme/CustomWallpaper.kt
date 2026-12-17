package com.healthdiary.app.ui.theme

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.hazeChild

data class CustomWallpaperAppearance(
    val analysis: WallpaperAnalysis,
    val opacity: Float = .86f,
    val imageWidth: Int = 0, val imageHeight: Int = 0,
    val style: WallpaperStyle = WallpaperStyle.AUTO,
    val fitInside: Boolean = false,
    val alignmentX: Float = .5f,
    val alignmentY: Float = .5f
) {
    val dark: Boolean get() = when (style) { WallpaperStyle.SOFT, WallpaperStyle.BLEND -> false; WallpaperStyle.DUSK -> true; WallpaperStyle.AUTO -> analysis.dark }
    val surface: Color get() = if (dark) Color(0xFF242522) else if (style == WallpaperStyle.BLEND) Color(0xFFF5F1E9) else Color(0xFFFAFCFF)
    val ink: Color get() = if (dark) Color(0xFFF4F6FC) else Color(0xFF182434)
    val secondary: Color get() = if (dark) Color(0xFFDCE2E9) else Color(0xFF343C46)
    val overlay: Color get() = if (dark) Color(0xFF292B28) else if (style == WallpaperStyle.BLEND) Color(0xFFF5F1E9) else Color(0xFFF9FBFF)
}
val LocalWallpaperGroup = staticCompositionLocalOf { false }
val LocalCustomWallpaper = staticCompositionLocalOf<CustomWallpaperAppearance?> { null }

@Composable
internal fun WallpaperImageLayer(
    image: ImageBitmap, appearance: CustomWallpaperAppearance, photoAlpha: Float,
    veil: Float, imageModifier: Modifier = Modifier
) {
    val shade = (if (appearance.dark) .28f else .24f) + veil.coerceIn(0f, 1f) * .48f
    Box(Modifier.fillMaxSize().background(appearance.surface)) {
        Image(image, null, imageModifier.fillMaxSize(),
            alignment = BiasAlignment(appearance.alignmentX * 2f - 1f, appearance.alignmentY * 2f - 1f),
            contentScale = if (appearance.fitInside) ContentScale.Fit else ContentScale.Crop,
            alpha = photoAlpha.coerceIn(0f, 1f))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
            0f to appearance.surface.copy(alpha = (shade + .24f).coerceAtMost(.86f)),
            .28f to appearance.surface.copy(alpha = shade),
            .78f to appearance.surface.copy(alpha = shade),
            1f to appearance.surface.copy(alpha = (shade + .21f).coerceAtMost(.84f))
        )))
    }
}
fun analyzeWallpaper(bitmap: Bitmap): WallpaperAnalysis {
    val sampled = Bitmap.createScaledBitmap(bitmap, 96, 144, true)
    val pixels = IntArray(96 * 144); sampled.getPixels(pixels, 0, 96, 0, 0, 96, 144)
    if (sampled !== bitmap) sampled.recycle()
    return analyzeWallpaperPixels(pixels, 96, 144)
}

/** Content stays sharp. Haze samples only the wallpaper source registered in MainActivity. */
@Composable
fun Modifier.wallpaperSurface(shape: Shape = RoundedCornerShape(22.dp), strong: Boolean = false,
    role: WallpaperRole = if (strong) WallpaperRole.CONTENT else WallpaperRole.GLASS): Modifier {
    val appearance = LocalCustomWallpaper.current ?: return this
    if (LocalOpenWallpaper.current) return this
    if (LocalWallpaperGroup.current) return this
    val haze = LocalHazeState.current
    val blur = LocalGlassBlur.current
    // Use a stable photo-wide envelope. Scrolling must not animate card opacity or ink.
    val envelope = remember(appearance.analysis) { WallpaperCell(
        appearance.analysis.cells.map { it.luminance }.average().toFloat(),
        appearance.analysis.cells.maxOf { it.complexity },
        appearance.analysis.cells.minOf { it.minimum }, appearance.analysis.cells.maxOf { it.maximum }) }
    val target = customBackgroundAlpha(envelope, appearance.dark, role,
        appearance.opacity, true)
    val alpha by animateFloatAsState(target, tween(180), label = "wallpaperProtection")
    return this.clip(shape).then(if (role == WallpaperRole.GLASS && haze != null && blur) Modifier.hazeChild(haze, shape,
        HazeStyle(tint = Color.Transparent, blurRadius = 10.dp, noiseFactor = 0f)) else Modifier)
        .background(appearance.surface.copy(alpha = alpha), shape)
        .then(if (role == WallpaperRole.TEXT) Modifier else Modifier.border(.6.dp, appearance.ink.copy(alpha = .09f), shape))
}

@Composable
fun Modifier.wallpaperTextProtection(): Modifier = if (LocalCustomWallpaper.current == null || LocalWallpaperGroup.current || LocalOpenWallpaper.current) this else
    wallpaperSurface(RoundedCornerShape(12.dp), role = WallpaperRole.TEXT).padding(horizontal = 8.dp, vertical = 4.dp)

@Composable
fun WallpaperGroup(role: WallpaperRole = WallpaperRole.CONTENT, padding: androidx.compose.ui.unit.Dp = 12.dp,
    content: @Composable () -> Unit) {
    val appearance = LocalCustomWallpaper.current
    if (appearance != null && LocalOpenWallpaper.current) {
        WallpaperOverlay {
            val shape = RoundedCornerShape(24.dp)
            CompositionLocalProvider(LocalWallpaperGroup provides true) {
                androidx.compose.foundation.layout.Column(Modifier.clip(shape)
                    .background(appearance.surface.copy(alpha = .88f)).padding(padding)) { content() }
            }
        }
        return
    }
    if (appearance == null) content() else {
        val protected = LocalWallpaperGroup.current
        val surface = if (protected) Modifier else Modifier.wallpaperSurface(role = role)
        CompositionLocalProvider(LocalWallpaperGroup provides true,
            androidx.compose.material3.LocalContentColor provides appearance.ink) {
            androidx.compose.foundation.layout.Column(surface.padding(padding)) { content() }
        }
    }
}

fun wallpaperSurfaceOpacity(base: Float, complexity: Float, strong: Boolean): Float =
    ((if (strong) .48f else .20f) + complexity.coerceIn(0f, 1f) * .25f +
        (base - .86f) * .25f).coerceIn(.12f, .80f)
