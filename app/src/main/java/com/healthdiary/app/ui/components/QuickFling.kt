package com.healthdiary.app.ui.components

import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/** Keep finger tracking unchanged, with a little more travel after a quick flick. */
@Composable
fun rememberQuickFlingBehavior(): FlingBehavior {
    val delegate = ScrollableDefaults.flingBehavior()
    return remember(delegate) {
        object : FlingBehavior {
            override suspend fun ScrollScope.performFling(initialVelocity: Float): Float =
                com.healthdiary.app.util.AppFramePolicy.duringFling {
                    with(delegate) { performFling(initialVelocity * 1.2f) } / 1.2f
                }
        }
    }
}
