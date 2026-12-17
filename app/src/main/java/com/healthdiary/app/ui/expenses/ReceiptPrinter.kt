package com.healthdiary.app.ui.expenses

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.icons.EaseIcons

private val PreviewMaxHeight = 368.dp
private val PrinterHeight = 71.dp
private val PrinterExit = 57.dp
private const val PrinterExitMs = 180

@Composable
internal fun ReceiptPrinterPreview(
    renderDensity: Float,
    progress: Animatable<Float, *>,
    printed: Boolean,
    motionEnabled: Boolean,
    layout: ReceiptLayout,
    templatesEnabled: Boolean,
    onLayoutChange: (ReceiptLayout) -> Unit,
    content: @Composable () -> Unit
) {
    val scroll = rememberScrollState()
    var templatesOpen by remember(progress) { mutableStateOf(false) }
    LaunchedEffect(progress, layout) { scroll.scrollTo(0) }
    val feedOffset by animateDpAsState(
        targetValue = if (printed) 0.dp else PrinterExit,
        animationSpec = if (!printed || !motionEnabled) snap() else tween(PrinterExitMs),
        label = "receiptFeedOffset"
    )
    BoxWithConstraints(
        Modifier.fillMaxWidth().heightIn(max = PreviewMaxHeight).clipToBounds(),
        contentAlignment = Alignment.TopCenter
    ) {
        val paperWidth = (ReceiptMetrics.CardWidth * (renderDensity / LocalDensity.current.density))
            .coerceAtMost(maxWidth)
        val feedHeight = (maxHeight - PrinterExit).coerceAtLeast(0.dp)
        Box(
            Modifier.width(paperWidth).padding(top = feedOffset)
                .semantics {
                    contentDescription = "小票预览"
                    stateDescription = if (printed) "打印完成" else "打印中"
                },
            contentAlignment = Alignment.TopCenter
        ) {
            Box(Modifier.verticalScroll(scroll, enabled = printed).drawWithContent {
                val fraction = progress.value
                if (fraction >= 1f) {
                    drawContent()
                } else {
                    val travel = size.height.coerceAtMost(feedHeight.toPx())
                    val visible = travel * fraction
                    clipRect(bottom = visible) {
                        translate(top = visible - travel) { this@drawWithContent.drawContent() }
                    }
                }
            }) { content() }
            if (printed && templatesEnabled) {
                Box(Modifier.align(Alignment.TopEnd)) {
                    IconButton(onClick = { templatesOpen = true }) {
                        Box(Modifier.fillMaxSize().padding(top = 4.dp, end = 4.dp), contentAlignment = Alignment.TopEnd) {
                            Icon(
                                EaseIcons.Palette, "切换小票模板",
                                Modifier.size(15.dp).background(layout.accent.copy(alpha = .10f), RoundedCornerShape(5.dp))
                                    .padding(2.dp),
                                tint = layout.accent
                            )
                        }
                    }
                    ReceiptTemplateMenu(templatesOpen, layout, { templatesOpen = false }) {
                        templatesOpen = false
                        onLayoutChange(it)
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = !printed,
            exit = fadeOut(tween(PrinterExitMs)) +
                slideOutVertically(tween(PrinterExitMs)) { height -> -height / 3 }
        ) {
            ThermalPrinter(Modifier.width((paperWidth + 32.dp).coerceAtMost(maxWidth)).height(PrinterHeight), paperWidth)
        }
    }
}

@Composable
private fun ReceiptTemplateMenu(
    expanded: Boolean,
    layout: ReceiptLayout,
    onDismiss: () -> Unit,
    onSelect: (ReceiptLayout) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    com.healthdiary.app.ui.components.EaseGlassDropdownMenu(expanded, onDismiss) {
        ReceiptLayout.entries.forEach { option ->
            val active = option == layout
            DropdownMenuItem(
                text = { Text(option.label, color = if (active) colors.primary else colors.onSurface) },
                onClick = { onSelect(option) },
                modifier = Modifier.semantics { selected = active },
                leadingIcon = {
                    Box(
                        Modifier.size(17.dp, 21.dp).background(option.paper, RoundedCornerShape(4.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(Modifier.size(8.dp, 2.dp).background(option.accent, RoundedCornerShape(1.dp)))
                    }
                },
                trailingIcon = if (active) ({
                    Icon(EaseIcons.Check, null, Modifier.size(17.dp), tint = colors.primary)
                }) else null
            )
        }
    }
}

@Composable
private fun ThermalPrinter(
    modifier: Modifier,
    paperWidth: Dp
) {
    val colors = MaterialTheme.colorScheme
    Canvas(modifier.semantics { contentDescription = "小票打印机" }) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val radius = CornerRadius(17.dp.toPx())
        val bodyTop = lerp(colors.surface, colors.primaryContainer, .25f)
        val bodyFront = lerp(colors.surfaceContainerHigh, colors.primaryContainer, .29f)
        val base = lerp(bodyFront, colors.onSurface, .23f)
        drawRoundRect(colors.onSurface.copy(alpha = .12f), Offset(1.dp.toPx(), h * .16f),
            Size(w - 2.dp.toPx(), h * .82f), radius)
        drawRoundRect(base, Offset(0f, h * .09f), Size(w, h * .82f), radius)
        drawRoundRect(
            Brush.verticalGradient(listOf(bodyTop, bodyFront), startY = h * .05f, endY = h * .86f),
            topLeft = Offset(1.dp.toPx(), h * .045f), size = Size(w - 2.dp.toPx(), h * .82f), cornerRadius = radius
        )
        val inset = w * .047f
        val lid = Path().apply {
            moveTo(inset, h * .47f)
            cubicTo(inset, h * .23f, inset * 1.35f, h * .14f, inset * 2.3f, h * .14f)
            lineTo(w - inset * 2.3f, h * .14f)
            cubicTo(w - inset * 1.35f, h * .14f, w - inset, h * .23f, w - inset, h * .47f)
            close()
        }
        drawPath(lid, Brush.verticalGradient(listOf(colors.surface.copy(alpha = .64f), bodyTop),
            startY = h * .14f, endY = h * .47f))
        drawPath(lid, colors.onSurface.copy(alpha = .10f), style = Stroke(.65.dp.toPx()))
        val vent = colors.onSurface.copy(alpha = .20f)
        repeat(4) { index ->
            val x = w * .105f + index * 5.dp.toPx()
            drawRoundRect(vent, Offset(x, h * .27f), Size(2.dp.toPx(), h * .075f), CornerRadius(1.dp.toPx()))
        }

        val light = Offset(w * .859f, h * .31f)
        val button = Offset(w * .914f, light.y)
        drawCircle(colors.onSurface.copy(alpha = .16f), 5.8.dp.toPx(), button)
        drawCircle(bodyTop, 4.7.dp.toPx(), button)
        drawCircle(colors.primary.copy(alpha = .28f), 4.2.dp.toPx(), light)
        drawCircle(colors.primary, 2.1.dp.toPx(), light)

        val slotWidth = (paperWidth.toPx() + 12.dp.toPx()).coerceAtMost(w * .96f)
        val slotLeft = (w - slotWidth) / 2f
        val exitY = PrinterExit.toPx().coerceAtMost(h * .92f)
        val slotTop = exitY - 9.dp.toPx()
        val slotRadius = CornerRadius(5.dp.toPx())
        drawRoundRect(colors.onSurface.copy(alpha = .22f), Offset(slotLeft - 1.dp.toPx(), slotTop - 1.dp.toPx()),
            Size(slotWidth + 2.dp.toPx(), 12.dp.toPx()), slotRadius)
        drawRoundRect(
            Brush.verticalGradient(listOf(Color(0xFF201F21), Color(0xFF424149)), startY = slotTop, endY = exitY),
            Offset(slotLeft, slotTop), Size(slotWidth, 10.dp.toPx()), slotRadius
        )
        drawLine(Color.White.copy(alpha = .17f), Offset(slotLeft + 6.dp.toPx(), slotTop + 2.dp.toPx()),
            Offset(slotLeft + slotWidth - 6.dp.toPx(), slotTop + 2.dp.toPx()), 1.dp.toPx())
    }
}
