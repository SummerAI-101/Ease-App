package com.healthdiary.app.ui.chat

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/** Quiet asymmetric corners; no decorative strokes or irregular edges behind the text. */
internal class ChatBubbleShape(private val user: Boolean) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        RoundedCornerShape(topStart = if (user) 20.dp else 6.dp, topEnd = if (user) 6.dp else 20.dp,
            bottomEnd = 20.dp, bottomStart = 20.dp).createOutline(size, layoutDirection, density)
}

/** Blend against the actual page surface, since glass overlay containers can be much lighter. */
internal fun chatBubbleColor(colors: androidx.compose.material3.ColorScheme, user: Boolean, dark: Boolean): androidx.compose.ui.graphics.Color =
    androidx.compose.ui.graphics.lerp(colors.surface.copy(alpha = 1f), colors.primary,
        if (user) { if (dark) .22f else .13f } else { if (dark) .065f else .025f })
