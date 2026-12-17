package com.healthdiary.app.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onGloballyPositioned
import com.healthdiary.app.ui.theme.LocalCustomWallpaper
import com.healthdiary.app.ui.theme.LocalOpenWallpaper
import com.healthdiary.app.ui.theme.rememberWallpaperInk

internal data class DateSelectionInk(val color: Color, val modifier: Modifier)

/** Keep the theme hue when a business marker or wallpaper needs stronger contrast. */
internal fun dateSelectionColor(primary: Color, background: Color): Color {
    fun ratio(ink: Color): Float {
        val a = ink.luminance() + .05f
        val b = background.luminance() + .05f
        return maxOf(a, b) / minOf(a, b)
    }
    if (ratio(primary) >= 4.5f) return primary
    val target = if (ratio(Color.White) > ratio(Color.Black)) Color.White else Color.Black
    for (step in 1..10) {
        val candidate = lerp(primary, target, step / 10f)
        if (ratio(candidate) >= 4.5f) return candidate
    }
    return target
}

/** Local color adaptation only: never draws an outline, shadow or selection surface. */
@Composable
internal fun rememberDateSelectionInk(fill: Color? = null): DateSelectionInk {
    val wallpaper = LocalCustomWallpaper.current
    val colors = MaterialTheme.colorScheme
    if (wallpaper == null) return DateSelectionInk(
        if (fill == null) colors.primary else dateSelectionColor(colors.primary, fill.compositeOver(colors.surface)),
        Modifier
    )
    val (contrast, update) = rememberWallpaperInk()
    val darkSurface = when {
        fill != null -> fill.luminance() < .25f
        LocalOpenWallpaper.current -> contrast.lightInk
        else -> wallpaper.dark
    }
    val background = fill?.compositeOver(wallpaper.surface)
        ?: if (darkSurface) Color(0xFF242522) else Color(0xFFFAFCFF)
    val color = dateSelectionColor(colors.primary, background)
    return DateSelectionInk(color, Modifier.onGloballyPositioned(update))
}
