package com.healthdiary.app.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.icons.EaseIcons

private val AiSparkleInk = Color(0xFF6E79CF)

@Composable
fun AiSparkle(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    tint: Color = AiSparkleInk
) {
    EaseIcon(EaseIcons.AutoAwesome, null, modifier.size(size), tint = tint)
}
