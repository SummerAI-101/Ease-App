package com.healthdiary.app.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import kotlin.math.max

/** Shared photo policy for destinations; solid controls and overlays opt out explicitly. */
val LocalOpenWallpaper = staticCompositionLocalOf { false }
val LocalWallpaperBaseScheme = staticCompositionLocalOf<ColorScheme?> { null }
val LocalBackgroundContrastManager = staticCompositionLocalOf<BackgroundContrastManager?> { null }
data class WallpaperViewport(val bounds: Rect, val logicalWidth: Float, val logicalHeight: Float)
val LocalWallpaperViewport = staticCompositionLocalOf<WallpaperViewport?> { null }

internal fun LayoutCoordinates.wallpaperBounds(): Rect = Rect(
    localToWindow(Offset.Zero), localToWindow(Offset(size.width.toFloat(), size.height.toFloat())))

@Composable
fun OpenWallpaperPage(content: @Composable () -> Unit) {
    val appearance = LocalCustomWallpaper.current
    val inherited = LocalBackgroundContrastManager.current
    val manager = remember(appearance, inherited) {
        if (inherited?.appearance == appearance) inherited else appearance?.let(::BackgroundContrastManager)
    }
    CompositionLocalProvider(
        LocalOpenWallpaper provides false,
        LocalWallpaperBaseScheme provides (LocalWallpaperBaseScheme.current ?: MaterialTheme.colorScheme),
        LocalBackgroundContrastManager provides manager,
        content = content
    )
}

/** Buttons, form fields and modals sample their own surface rather than the photograph. */
@Composable
fun WallpaperOverlay(content: @Composable () -> Unit) {
    val scheme = LocalWallpaperBaseScheme.current ?: MaterialTheme.colorScheme
    CompositionLocalProvider(LocalOpenWallpaper provides false, LocalContentColor provides scheme.onSurface) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

/** Scope an existing input/control to its own fill; adds no layout or interaction. */
@Composable
fun WallpaperControl(content: @Composable () -> Unit) {
    if (LocalOpenWallpaper.current) WallpaperOverlay(content) else content()
}

@Composable
fun WallpaperColumn(strong: Boolean = false, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    if (LocalOpenWallpaper.current) OpenWallpaperRegion {
        androidx.compose.foundation.layout.Column(content = content)
    } else androidx.compose.foundation.layout.Column(Modifier.wallpaperSurface(strong = strong), content = content)
}

/** Only the small ink decision is state. Coordinates and raw samples never trigger recomposition. */
@Composable
fun rememberWallpaperInk(localInkBounds: (() -> Rect?)? = null): Pair<OpenWallpaperContrast, (LayoutCoordinates) -> Unit> {
    val appearance = LocalCustomWallpaper.current
    val inherited = LocalBackgroundContrastManager.current
    val manager = remember(appearance, inherited) {
        inherited ?: appearance?.let(::BackgroundContrastManager)
    }
    val viewport = LocalWallpaperViewport.current
    val view = LocalView.current
    val location = remember { arrayOfNulls<LayoutCoordinates>(1) }
    var decision by remember(manager) { mutableStateOf(manager?.initial ?: OpenWallpaperContrast(false)) }
    val update: (LayoutCoordinates) -> Unit = { coordinates ->
        location[0] = coordinates
        if (manager != null && coordinates.isAttached) {
            val inkBounds = localInkBounds?.invoke()
            val bounds = if (inkBounds == null) coordinates.wallpaperBounds() else Rect(
                coordinates.localToWindow(inkBounds.topLeft), coordinates.localToWindow(inkBounds.bottomRight))
            val frame = viewport ?: WallpaperViewport(Rect(0f, 0f,
                view.rootView.width.toFloat(), view.rootView.height.toFloat()),
                view.rootView.width.toFloat(), view.rootView.height.toFloat())
            val next = manager.contrast(bounds, frame)
            if (next != decision) decision = next
        }
    }
    // Re-evaluate an unchanged layout when the image or preview viewport changes.
    LaunchedEffect(manager, viewport) { location[0]?.let(update) }
    return decision to update
}

/** No background drawing, shadow, blur or per-icon protection is performed here. */
@Composable
fun OpenWallpaperRegion(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    if (!LocalOpenWallpaper.current || LocalCustomWallpaper.current == null) {
        Box(modifier) { content() }
        return
    }
    val (decision, update) = rememberWallpaperInk()
    val ink by animateColorAsState(wallpaperInkColor(decision.lightInk), tween(140), label = "wallpaperInk")
    val scheme = MaterialTheme.colorScheme.copy(
        primary = ink, onPrimary = if (decision.lightInk) Color(0xFF101820) else Color.White,
        onSurface = ink, onBackground = ink, onSurfaceVariant = ink,
        outline = ink.copy(alpha = .8f), outlineVariant = ink.copy(alpha = .22f),
        primaryContainer = ink.copy(alpha = .10f), onPrimaryContainer = ink
    )
    Box(modifier.onGloballyPositioned(update)) {
        CompositionLocalProvider(LocalWallpaperGroup provides true, LocalContentColor provides ink) {
            MaterialTheme(colorScheme = scheme, content = content)
        }
    }
}

fun wallpaperInkColor(light: Boolean): Color = if (light) Color.White else Color(0xFF101820)

/** Preserve semantic colours and the foreground of filled controls. */
@Composable
fun isWallpaperInk(color: Color): Boolean {
    if (!LocalOpenWallpaper.current) return false
    val scheme = MaterialTheme.colorScheme
    val base = LocalWallpaperBaseScheme.current ?: scheme
    val supplied = (if (color == Color.Unspecified) LocalContentColor.current else color).copy(alpha = 1f)
    return listOfNotNull(scheme.onSurface, scheme.onSurfaceVariant, scheme.primary, scheme.outline,
        base.onSurface, base.onSurfaceVariant, base.primary, base.outline,
        LocalCustomWallpaper.current?.ink, LocalCustomWallpaper.current?.secondary)
        .any { supplied == it.copy(alpha = 1f) }
}

/** Sample the actual displayed crop, including user pan, letterboxing and small images. */
fun CustomWallpaperAppearance.visibleRegion(
    x: Float, y: Float, width: Float, height: Float, viewportWidth: Float, viewportHeight: Float
): WallpaperCell {
    if (imageWidth <= 0 || imageHeight <= 0 || viewportWidth <= 0 || viewportHeight <= 0)
        return analysis.region(0f, 0f, 1f, 1f)
    val scale = if (fitInside) minOf(1f, viewportWidth / imageWidth, viewportHeight / imageHeight)
        else max(viewportWidth / imageWidth, viewportHeight / imageHeight)
    val drawnWidth = imageWidth * scale
    val drawnHeight = imageHeight * scale
    val left = (viewportWidth - drawnWidth) * if (fitInside) .5f else alignmentX
    val top = (viewportHeight - drawnHeight) * if (fitInside) .5f else alignmentY
    val underlay = if (analysis.dark) .018f else .96f
    if (x + width <= left || x >= left + drawnWidth || y + height <= top || y >= top + drawnHeight)
        return WallpaperCell(underlay, 0f)
    val sample = analysis.region((x - left) / drawnWidth, (y - top) / drawnHeight,
        width / drawnWidth, height / drawnHeight)
    return if (x < left || x + width > left + drawnWidth || y < top || y + height > top + drawnHeight)
        sample.copy(minimum = minOf(sample.minimum, underlay), maximum = maxOf(sample.maximum, underlay),
            complexity = maxOf(sample.complexity, kotlin.math.abs(sample.luminance - underlay))) else sample
}

