package com.healthdiary.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** 统一圆角：大卡片 20dp / 小卡片 16dp / 标签 8dp */
val AppShapes = Shapes(
    extraLarge = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(18.dp),
    medium = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(8.dp),
    extraSmall = RoundedCornerShape(4.dp)
)

// Cap the radius so multiline fields keep room for text near the corners.
internal val InputFieldShape = RoundedCornerShape(16.dp)
