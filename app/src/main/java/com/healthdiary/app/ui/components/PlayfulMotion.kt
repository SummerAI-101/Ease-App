package com.healthdiary.app.ui.components

import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** Brief one-time entrances; never loop, block a tap or override reduced-motion settings. */
val LocalReducedMotion = staticCompositionLocalOf { false }
@Composable
fun rememberMotionEnabled(): Boolean {
    val context = LocalContext.current
    val systemMotion = remember(context) { runCatching { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f }.getOrDefault(true) }
    return systemMotion && !LocalReducedMotion.current
}

@Composable
fun Modifier.surfaceEntrance(dialog: Boolean = false): Modifier {
    val enabled = rememberMotionEnabled()
    var entered by remember { mutableStateOf(!enabled) }
    LaunchedEffect(Unit) { entered = true }
    val phase by animateFloatAsState(if (entered) 1f else 0f, tween(if (enabled) 165 else 0, easing = androidx.compose.animation.core.FastOutSlowInEasing), label = "surfaceEntrance")
    return graphicsLayer {
        alpha = phase
        if (dialog) { scaleX = .94f + .06f * phase; scaleY = scaleX }
        else {
            translationY = (1f - phase) * 16.dp.toPx()
            scaleX = .98f + .02f * phase
            scaleY = scaleX
        }
    }
}
