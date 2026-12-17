package com.healthdiary.app.ui.diet

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.ui.components.*
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.util.Format
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal fun portionPercent(grams: Float, referenceGrams: Float): Int =
    if (referenceGrams > 0f && referenceGrams.isFinite() && grams.isFinite())
        (grams / referenceGrams * 100f).roundToInt() else 100

/** 百分比按钮左右内边距。横向恢复原来的 8dp——名称和百分比的距离不动。 */
internal val PortionBadgeStartPadding = 8.dp
internal val PortionBadgeEndPadding = 8.dp
private val PortionBadgeFontSize = 16.sp
private val PortionBadgeInk = Color(0xFF858585)

/**
 * Direct entry beside the name; a whole portion starts at 100%.
 *
 * ⚠️ **不要**给这个按钮设最小高度。它和名称在同一行，一旦有 44dp 的触控高度，
 * 「名称行」就会被撑到 44dp 高（文字只有约 20dp），名称和下面的重量/时间之间
 * 就会空出约 12dp 的无意义留白——整条食物看起来又高又松。
 * 现在按钮高度就是文字行高，垂直留白交给行间距本身。
 */
@Composable
internal fun FoodPortionBadge(grams: Float, referenceGrams: Float, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = "修改食用分量", onClick = onClick)
            .padding(start = PortionBadgeStartPadding, end = PortionBadgeEndPadding)
            .semantics { contentDescription = "修改食用分量" },
        contentAlignment = Alignment.CenterStart
    ) {
        // lineHeight 压到 20sp：默认按 bodyLarge 缩放后是 23.5sp，会把名称行抬高 3dp
        Text("${portionPercent(grams, referenceGrams)}%", fontSize = PortionBadgeFontSize,
            lineHeight = 20.sp, fontWeight = FontWeight.Medium,
            color = PortionBadgeInk.copy(alpha = if (enabled) 1f else .38f))
    }
}

/** 百分比按钮实际占的宽度（含内边距），给同一行的名称算可用宽度用。 */
@Composable
internal fun portionBadgeWidth(grams: Float, referenceGrams: Float): Dp {
    val measurer = rememberTextMeasurer()
    val widthPx = measurer.measure("${portionPercent(grams, referenceGrams)}%",
        style = TextStyle(fontSize = PortionBadgeFontSize, fontWeight = FontWeight.Medium)).size.width
    return with(LocalDensity.current) { widthPx.toDp() } + PortionBadgeStartPadding + PortionBadgeEndPadding
}

/** The reference is an immutable whole portion; moving the slider never compounds a ratio. */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun FoodPortionSheet(
    name: String,
    referenceGrams: Float,
    referenceKcal: Float,
    currentGrams: Float,
    onApply: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    var percent by remember(referenceGrams, currentGrams) {
        mutableIntStateOf(portionPercent(currentGrams, referenceGrams).coerceIn(10, 300))
    }
    AppBottomSheet(onDismiss = onDismiss, scrollable = true) {
        val colors = MaterialTheme.colorScheme
        val type = MaterialTheme.typography
        Column(
            Modifier.fillMaxWidth()
                .semantics { paneTitle = "$name · 食用份量" }
                .padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("食用份量", style = type.titleMedium, color = colors.onSurface)
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("$percent%", fontSize = 32.sp, fontWeight = FontWeight.SemiBold, color = colors.primary)
                Text(
                    "${Format.kcal(referenceKcal)} kcal → ${Format.kcal(referenceKcal * percent / 100f)} kcal",
                    style = type.bodySmall, color = colors.onSurfaceVariant, textAlign = TextAlign.Center
                )
            }
            PortionRuler(percent, { percent = it })
            Button(
                onClick = { onApply(referenceGrams * percent / 100f) },
                enabled = referenceGrams.isFinite() && referenceGrams > 0f,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("保存", style = type.labelLarge, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun PortionRuler(percent: Int, onChange: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val step = 5.dp
    val stepPx = with(density) { step.roundToPx().toFloat() }
    val scroll = rememberScrollState(((percent - 10) * stepPx).roundToInt())
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val latestOnChange by rememberUpdatedState(onChange)
    val latestPercent by rememberUpdatedState(percent)
    LaunchedEffect(scroll, stepPx) {
        snapshotFlow { (10 + scroll.value / stepPx).roundToInt().coerceIn(10, 300) }
            .distinctUntilChanged().collect { value ->
                if (value != latestPercent && scroll.isScrollInProgress) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                latestOnChange(value)
            }
    }
    LaunchedEffect(scroll.isScrollInProgress) {
        if (!scroll.isScrollInProgress) scroll.animateScrollTo(((percent - 10) * stepPx).roundToInt())
    }
    BoxWithConstraints(Modifier.fillMaxWidth().height(46.dp).semantics {
        contentDescription = "食用分量刻度尺"
        progressBarRangeInfo = ProgressBarRangeInfo(percent.toFloat(), 10f..300f, 289)
        setProgress { requested ->
            val next = requested.roundToInt().coerceIn(10, 300)
            latestOnChange(next)
            scope.launch { scroll.scrollTo(((next - 10) * stepPx).roundToInt()) }
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            true
        }
    }, contentAlignment = Alignment.Center) {
        Row(Modifier.fillMaxWidth().horizontalScroll(scroll)
            .padding(horizontal = (maxWidth - step) / 2), verticalAlignment = Alignment.CenterVertically) {
            (10..300).forEach { value ->
                Canvas(Modifier.width(step).height(46.dp)) {
                    if (value % 5 == 0) {
                        val major = value % 25 == 0
                        val halfHeight = (if (major) 8.dp else 3.dp).toPx()
                        drawLine(if (major) colors.primary.copy(alpha = .55f) else colors.outlineVariant,
                            Offset(size.width / 2, size.height / 2 - halfHeight),
                            Offset(size.width / 2, size.height / 2 + halfHeight), 2.dp.toPx(), StrokeCap.Round)
                    }
                }
            }
        }
        Box(Modifier.size(18.dp, 34.dp).background(colors.primaryContainer, RoundedCornerShape(9.dp)),
            contentAlignment = Alignment.Center) {
            Box(Modifier.size(4.dp, 22.dp).background(colors.primary, RoundedCornerShape(2.dp)))
        }
    }
}
