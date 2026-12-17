package com.healthdiary.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.icons.EaseGlyph
import androidx.compose.ui.layout.onGloballyPositioned
import com.healthdiary.app.ui.theme.*

/** Native icon with local ink selection. No halo, gradient, elevation, blur or plate. */
@Composable
private fun iconInk(modifier: Modifier, tint: Color): Pair<Modifier, Color> {
    if (tint == Color.Unspecified || !isWallpaperInk(tint)) return modifier to tint
    val (decision, update) = rememberWallpaperInk()
    val ink by animateColorAsState(wallpaperInkColor(decision.lightInk), tween(140), label = "photoIconInk")
    return modifier.onGloballyPositioned(update) to ink
}

@Composable
fun EaseIcon(
    glyph: EaseGlyph,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current
) {
    val flip = glyph.mirrorInRtl && LocalLayoutDirection.current == LayoutDirection.Rtl
    val frame = modifier.size(24.dp).then(if (flip) Modifier.graphicsLayer { scaleX = -1f } else Modifier)
    EaseIcon(painterResource(glyph.drawable), contentDescription, frame, tint)
}

@Composable
fun EaseIcon(painter: Painter, contentDescription: String?, modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current) {
    val (node, ink) = iconInk(modifier, tint)
    androidx.compose.material3.Icon(painter, com.healthdiary.app.util.localizedCopy(contentDescription.orEmpty()).takeIf { contentDescription != null }, node, ink)
}

@Composable
fun EaseIcon(bitmap: ImageBitmap, contentDescription: String?, modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current) {
    val (node, ink) = iconInk(modifier, tint)
    androidx.compose.material3.Icon(bitmap, com.healthdiary.app.util.localizedCopy(contentDescription.orEmpty()).takeIf { contentDescription != null }, node, ink)
}
