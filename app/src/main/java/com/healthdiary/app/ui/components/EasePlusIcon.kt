package com.healthdiary.app.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.icons.EaseIcons

/** Keeps the hand-drawn plus legible next to compact button labels. */
@Composable
fun EasePlusIcon(
    color: Color,
    contentDescription: String? = null,
    size: Dp = 13.dp,
    modifier: Modifier = Modifier
) {
    EaseIcon(
        EaseIcons.Add, contentDescription,
        modifier.size(size).graphicsLayer { scaleX = 1.28f; scaleY = scaleX },
        tint = color
    )
}
