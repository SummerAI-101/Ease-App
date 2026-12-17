package com.healthdiary.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

internal val CameraPaper = Color(0xFFF7F6F2)
internal val CameraAccent = Color(0xFF637DEB)

/** 保留形状定义供其它模块或测试兼容引用 */
internal val CameraFlowerShape = GenericShape { size, _ ->
    val radius = minOf(size.width, size.height) * .5f
    for (i in 0..180) {
        val angle = i * Math.PI / 90
        val r = radius * (.90 + .075 * cos(angle * 8))
        val x = size.width * .5f + (cos(angle) * r).toFloat()
        val y = size.height * .5f + (sin(angle) * r).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

internal val CameraDoodlePillShape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    val r = minOf(w, h) * 0.42f
    addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, w, h, CornerRadius(r, r)))
}

/**
 * 柔和圆角虚线取景辅助框：
 * - 通透半透明白色圆头虚线圆角矩形，干净温柔、无跳动图标与多余星点，不写入成片。
 */
@Composable
internal fun PlayfulCameraGuide(
    mode: String = "食物",
    accent: Color = MaterialTheme.colorScheme.primary,
    secondary: Color = MaterialTheme.colorScheme.tertiary,
    modifier: Modifier = Modifier
) {
    Box(modifier.semantics { contentDescription = "虚线取景框" }) {
        Canvas(Modifier.fillMaxSize()) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            val padX = size.width * 0.11f
            val padTop = size.height * 0.17f
            val padBottom = size.height * 0.19f
            val boxW = size.width - padX * 2f
            val boxH = size.height - padTop - padBottom
            if (boxW <= 0f || boxH <= 0f) return@Canvas

            val corner = 30.dp.toPx().coerceAtMost(minOf(boxW, boxH) * 0.25f)
            val dash = 13.dp.toPx()
            val gap = 12.dp.toPx()
            val stroke = Stroke(
                width = 2.6.dp.toPx(),
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, gap), 0f)
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.56f),
                topLeft = Offset(padX, padTop),
                size = Size(boxW, boxH),
                cornerRadius = CornerRadius(corner, corner),
                style = stroke
            )
        }
    }
}
