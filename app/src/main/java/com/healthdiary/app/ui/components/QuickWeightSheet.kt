package com.healthdiary.app.ui.components

import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.ui.theme.headingArt
import com.healthdiary.app.ui.theme.LocalMemberSkin
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import com.healthdiary.app.ui.components.EaseIcon as Icon
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.BodyMetrics
import com.healthdiary.app.data.entity.BodyRecordEntity
import com.healthdiary.app.ui.agenda.TimePickerSheet
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.ui.theme.LocalDarkTheme
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private const val MinWeightKg = 20f
private const val MaxWeightKg = 250f

/** 精致精密刻度尺体重录入面板：支持手指横滑精密刻度尺（0.1kg 触感反馈）、快捷微调按钮及点数字手动键入。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickWeightSheet(container: AppContainer, date: String, onClose: () -> Unit) {
    val metrics by container.repository.currentMetrics.collectAsStateWithLifecycle(initialValue = BodyMetrics(0f, 0f))
    val readOnly by container.readOnly.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    var value by rememberSaveable(date) { mutableStateOf("") }
    var baseline by rememberSaveable(date) { mutableStateOf("") }
    var touched by rememberSaveable(date) { mutableStateOf(false) }
    var typingMode by rememberSaveable(date) { mutableStateOf(false) }
    val defaultTime by rememberSaveable(date) { mutableStateOf(DateUtils.currentTime().takeIf { date == DateUtils.today() }) }
    var time by rememberSaveable(date) { mutableStateOf(defaultTime) }
    val previous by remember(container, date, time) { container.repository.bodyDao.observeLatestWeightAt(date, time) }
        .collectAsStateWithLifecycle(initialValue = null)
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var comparedOnSave by remember(date) { mutableStateOf<Float?>(null) }
    var saved by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val dark = LocalDarkTheme.current
    val numberPulse = remember { Animatable(1f) }
    val saveEffect = remember { Animatable(0f) }

    LaunchedEffect(saved) {
        if (saved) {
            coroutineScope {
                launch {
                    numberPulse.snapTo(0.92f)
                    numberPulse.animateTo(1.15f, tween(160, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)))
                    numberPulse.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 360f))
                }
                launch {
                    saveEffect.snapTo(0f)
                    saveEffect.animateTo(1f, tween(760, easing = CubicBezierEasing(0.16f, 1f, 0.30f, 1f)))
                }
            }
            kotlinx.coroutines.delay(580)
            onClose()
        }
    }
    LaunchedEffect(previous, metrics.weightKg, date) {
        val suggested = previous ?: metrics.weightKg.takeIf { date == DateUtils.today() && it > 0 } ?: 60.0f
        if (!touched && !saving) {
            value = Format.weight(suggested)
            baseline = value
        }
    }

    val currentWeight = value.toFloatOrNull()?.coerceIn(MinWeightKg, MaxWeightKg) ?: 60.0f
    val refWeight = if (saving) comparedOnSave else previous
    val delta = if (refWeight != null && refWeight > 0f) currentWeight - refWeight else null

    fun setWeightFromDial(nextKg: Float, withBounce: Boolean = false) {
        if (saving || readOnly) return
        val snapped = ((nextKg.coerceIn(MinWeightKg, MaxWeightKg) * 10f).roundToInt() / 10f)
        val formatted = Format.weight(snapped)
        if (formatted != value) {
            value = formatted
            touched = true
            error = null
            if (withBounce) {
                scope.launch {
                    numberPulse.snapTo(1.06f)
                    numberPulse.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium))
                }
            }
        }
    }

    val hasEdits by rememberUpdatedState((touched && value != baseline) || time != defaultTime)
    fun dismiss() { if (saving) return; if (hasEdits) confirmDiscard = true else onClose() }
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { target ->
            if (target == SheetValue.Hidden && (saving || hasEdits)) {
                dismiss()
                false
            } else true
        }
    )

    AppBottomSheet(
        onDismiss = ::dismiss,
        sheetState = sheetState,
        scrollable = true,
        dismissOnBackPress = !saving,
        dismissOnClickOutside = !saving
    ) {
        SheetHeaderWithAction("记录体重",
            art = LocalMemberSkin.current?.headingArt(Routes.WEIGHT_CHANGE), action = null)
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. 顶部轻量日期 + 时间选择胶囊条
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    Modifier
                        .clip(CircleShape)
                        .background(colors.surfaceContainerLow)
                        .border(0.75.dp, colors.outlineVariant.copy(alpha = 0.45f), CircleShape)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(EaseIcons.CalendarToday, null, Modifier.size(13.dp), tint = colors.onSurfaceVariant)
                    Text(DateUtils.display(date), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                }
                WeightTimePill(time, enabled = !saving && !readOnly) { time = it; error = null }
            }

            Spacer(Modifier.height(18.dp))

            // 2. 中央大号体重数字展示舞台（保存后直接在数字上庆祝/鼓励，不在底部额外加条）
            val savedKind = remember(saved, delta, refWeight) {
                if (!saved) null
                else when {
                    delta == null -> WeightResponseKind.FIRST
                    abs(delta) <= 0.04f -> WeightResponseKind.STEADY
                    refWeight != null && abs(delta) >= maxOf(5f, refWeight * 0.05f) -> WeightResponseKind.REVIEW
                    delta < 0f -> WeightResponseKind.DOWN
                    else -> WeightResponseKind.UP
                }
            }
            val celebrateGreen = if (dark) Color(0xFF63E6A8) else Color(0xFF1F9D63)
            val encourageAmber = if (dark) Color(0xFFF6B959) else Color(0xFFD9822B)
            val heroNumberColor by animateColorAsState(
                targetValue = when (savedKind) {
                    WeightResponseKind.DOWN -> celebrateGreen
                    WeightResponseKind.UP, WeightResponseKind.REVIEW -> encourageAmber
                    WeightResponseKind.STEADY, WeightResponseKind.FIRST -> colors.primary
                    else -> colors.onSurface
                },
                animationSpec = tween(240),
                label = "weightHeroColor"
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { clip = false },
                contentAlignment = Alignment.Center
            ) {
                // 保存瞬间在体重数字周围绽放的庆祝礼花 / 鼓励暖光环
                if (saved && saveEffect.value > 0.005f) {
                    val p = saveEffect.value
                    Canvas(Modifier.size(width = 240.dp, height = 110.dp)) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f - 8.dp.toPx()
                        val auraAlpha = (1f - p * 0.75f).coerceIn(0f, 1f) * (if (dark) 0.30f else 0.22f)
                        val haloColor = when (savedKind) {
                            WeightResponseKind.DOWN -> celebrateGreen
                            WeightResponseKind.UP, WeightResponseKind.REVIEW -> encourageAmber
                            else -> colors.primary
                        }
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(haloColor.copy(alpha = auraAlpha), Color.Transparent),
                                center = Offset(cx, cy),
                                radius = (42.dp + 54.dp * p).toPx()
                            ),
                            radius = (42.dp + 54.dp * p).toPx(),
                            center = Offset(cx, cy)
                        )
                        if (p < 0.96f) {
                            drawCircle(
                                color = haloColor.copy(alpha = (1f - p) * (1f - p) * 0.52f),
                                radius = (26.dp + 60.dp * p).toPx(),
                                center = Offset(cx, cy),
                                style = Stroke(width = (2.6f - 1.6f * p).dp.toPx())
                            )
                        }
                        when (savedKind) {
                            WeightResponseKind.DOWN, WeightResponseKind.FIRST -> {
                                // 瘦了 / 首条记录：14 颗彩色礼花粒子绕数字四散庆祝！
                                val palette = listOf(
                                    celebrateGreen,
                                    Color(0xFFF5B544),
                                    Color(0xFF54B6FF),
                                    Color(0xFFFF79A8)
                                )
                                val count = 14
                                for (i in 0 until count) {
                                    val angle = (2.0 * PI * i / count) - PI / 2.0
                                    val rx = (48.dp + (44.dp + 14.dp * (i % 3)) * p).toPx()
                                    val ry = (22.dp + (30.dp + 10.dp * (i % 2)) * p).toPx()
                                    val sx = cx + cos(angle).toFloat() * rx
                                    val sy = cy + sin(angle).toFloat() * ry - 6.dp.toPx() * p
                                    val dotAlpha = (1f - p * p).coerceIn(0f, 1f)
                                    val dotR = (4.0f - 2.0f * p).coerceAtLeast(1.2f).dp.toPx()
                                    drawCircle(
                                        color = palette[i % palette.size].copy(alpha = dotAlpha),
                                        radius = dotR,
                                        center = Offset(sx, sy)
                                    )
                                }
                            }
                            WeightResponseKind.STEADY -> {
                                // 持平稳住：6 颗柔和星点轻轻亮起
                                for (i in 0 until 6) {
                                    val angle = (2.0 * PI * i / 6) - PI / 6.0
                                    val rx = (52.dp + 32.dp * p).toPx()
                                    val ry = (20.dp + 20.dp * p).toPx()
                                    val sx = cx + cos(angle).toFloat() * rx
                                    val sy = cy + sin(angle).toFloat() * ry
                                    val dotAlpha = (1f - p * p).coerceIn(0f, 1f) * 0.85f
                                    drawCircle(
                                        color = colors.primary.copy(alpha = dotAlpha),
                                        radius = (3.0f - 1.4f * p).coerceAtLeast(1f).dp.toPx(),
                                        center = Offset(sx, sy)
                                    )
                                }
                            }
                            else -> {
                                // 胖了：柔和的暖金呼吸双光环，温柔鼓励不刺眼
                                if (p < 0.95f) {
                                    drawCircle(
                                        color = encourageAmber.copy(alpha = (1f - p) * 0.34f),
                                        radius = (40.dp + 44.dp * p).toPx(),
                                        center = Offset(cx, cy),
                                        style = Stroke(width = (1.6f - 0.8f * p).dp.toPx())
                                    )
                                }
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(enabled = !saving && !readOnly) { typingMode = !typingMode }
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.graphicsLayer {
                            scaleX = numberPulse.value
                            scaleY = numberPulse.value
                        }
                    ) {
                        Text(
                            value.ifBlank { "—" },
                            style = MaterialTheme.typography.displayMedium.copy(
                                fontSize = 52.sp,
                                lineHeight = 56.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-1.5).sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = heroNumberColor
                        )
                        Text(
                            "kg",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (saved) heroNumberColor else colors.primary,
                            modifier = Modifier.padding(bottom = 9.dp)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    // 原位置的动态差值 / 保存后原位切换为庆祝或鼓励语（不在底部堆叠新元素）
                    val pillColor by animateColorAsState(
                        targetValue = when {
                            savedKind == WeightResponseKind.DOWN -> celebrateGreen
                            savedKind == WeightResponseKind.UP || savedKind == WeightResponseKind.REVIEW -> encourageAmber
                            savedKind == WeightResponseKind.STEADY || savedKind == WeightResponseKind.FIRST -> colors.primary
                            delta != null && delta < -0.04f -> celebrateGreen
                            delta != null && delta > 0.04f -> Color(0xFFD96B52)
                            else -> colors.onSurfaceVariant
                        },
                        animationSpec = tween(200),
                        label = "weightDeltaColor"
                    )
                    val pillText = when (savedKind) {
                        WeightResponseKind.DOWN -> "轻了 ${Format.weight(abs(delta!!))} kg · 给你撒花啦"
                        WeightResponseKind.UP -> "多了 ${Format.weight(abs(delta!!))} kg · 一起看长期变化"
                        WeightResponseKind.REVIEW -> "相差 ${Format.weight(abs(delta!!))} kg · 再核对一下吧"
                        WeightResponseKind.STEADY -> "和上次一样稳"
                        WeightResponseKind.FIRST -> "体重曲线有了第一个点"
                        else -> when {
                            delta == null -> if (typingMode) "点击数字切回刻度尺" else "左右滑动刻度尺 · 点击数字可手动输入"
                            delta < -0.04f -> "较上次下降 ${Format.weight(abs(delta))} kg"
                            delta > 0.04f -> "较上次上升 ${Format.weight(abs(delta))} kg"
                            else -> "与上次记录持平"
                        }
                    }
                    val showCapsule = saved || delta != null
                    AnimatedContent(
                        targetState = pillText to showCapsule,
                        transitionSpec = {
                            (fadeIn(tween(200)) + scaleIn(initialScale = 0.92f, animationSpec = tween(220)))
                                .togetherWith(fadeOut(tween(130)))
                        },
                        label = "weightHeroCaption"
                    ) { (text, isCapsule) ->
                        if (isCapsule) {
                            Text(
                                text,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (saved) FontWeight.SemiBold else FontWeight.Medium,
                                color = pillColor,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(pillColor.copy(alpha = if (saved) 0.15f else 0.11f))
                                    .then(
                                        if (saved) Modifier.border(0.8.dp, pillColor.copy(alpha = 0.35f), CircleShape)
                                        else Modifier
                                    )
                                    .padding(horizontal = 13.dp, vertical = 4.5.dp)
                            )
                        } else {
                            Text(
                                text,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant.copy(alpha = 0.72f)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // 3. 精密横滑刻度尺 / 键盘精确输入 丝滑切换
            AnimatedContent(
                targetState = typingMode,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                label = "weightInputMode"
            ) { isTyping ->
                if (isTyping) {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppTextField(
                            value = value,
                            onValueChange = { if (!saving) { value = it; touched = true; error = null } },
                            placeholder = "输入体重",
                            suffix = "kg",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { focus.clearFocus(); typingMode = false }) {
                                Text("切回刻度尺", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                } else {
                    Column(
                        Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        WeightRulerDial(
                            weightKg = currentWeight,
                            enabled = !saving && !readOnly,
                            onWeightChange = { setWeightFromDial(it, withBounce = false) }
                        )
                        // 一指快捷微调胶囊：-0.5 / -0.1 / +0.1 / +0.5
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(-0.5f to "-0.5", -0.1f to "-0.1", 0.1f to "+0.1", 0.5f to "+0.5").forEach { (step, label) ->
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .clip(CircleShape)
                                        .background(colors.surfaceContainerLow)
                                        .border(0.75.dp, colors.outlineVariant.copy(alpha = 0.45f), CircleShape)
                                        .clickable(enabled = !saving && !readOnly) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            setWeightFromDial(currentWeight + step, withBounce = true)
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (step < 0f) colors.onSurface else colors.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            error?.let {
                Text(
                    it,
                    color = colors.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            Spacer(Modifier.height(20.dp))

            EasePrimaryButton(
                label = if (saved) "已保存" else if (saving) "正在保存…" else "保存体重",
                onClick = {
                    if (container.readOnly.value) { showCannotEdit(); return@EasePrimaryButton }
                    val number = value.toFloatOrNull()
                    if (number == null || !number.isFinite() || number !in 20f..350f) {
                        error = "请输入 20–350 kg 的有效体重"
                        return@EasePrimaryButton
                    }
                    val recordedTime = time
                    if (recordedTime == null) {
                        error = "请选择称重时间"
                        return@EasePrimaryButton
                    }
                    focus.clearFocus()
                    comparedOnSave = previous
                    saving = true
                    scope.launch {
                        try {
                            container.repository.bodyDao.insert(BodyRecordEntity(date = date, weightKg = number, timeHhmm = recordedTime))
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            saved = true
                        } catch (_: Exception) {
                            saving = false
                            error = "保存失败 · 输入已保留 · 请重试"
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !saving
            )
            Spacer(Modifier.height(22.dp))
        }
    }

    if (confirmDiscard) {
        EaseAlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("放弃这次编辑？") },
            text = { Text("体重还没有保存") },
            confirmButton = { TextButton(onClick = onClose) { Text("放弃编辑") } },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("继续填写") } }
        )
    }
}

/**
 * 精密可拖拽体重刻度尺：
 * - 每 0.1 kg 一小格，每 0.5 kg 中格，每 1.0 kg 大格并标注整数刻度；
 * - 拖拽时每跨过 0.1 kg 自动触发轻盈触感反馈，两侧带柔雾渐变消隐。
 */
@Composable
private fun WeightRulerDial(
    weightKg: Float,
    enabled: Boolean,
    onWeightChange: (Float) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val stepPx = with(density) { 10.dp.toPx() }
    val latestWeight by rememberUpdatedState(weightKg)
    val latestOnChange by rememberUpdatedState(onWeightChange)

    // 连续浮点值驱动跟手拖拽，保证丝滑无卡顿
    var liveValue by remember { mutableFloatStateOf(weightKg) }
    LaunchedEffect(weightKg) {
        if (abs(liveValue - weightKg) > 0.05f) liveValue = weightKg
    }

    val shape = RoundedCornerShape(18.dp)
    val surfaceBg = colors.surfaceContainerLow
    val majorColor = colors.onSurface.copy(alpha = 0.45f)
    val minorColor = colors.onSurface.copy(alpha = 0.18f)
    val labelColor = colors.onSurfaceVariant.copy(alpha = 0.72f)
    val needleColor = colors.primary
    val labelStyle = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, color = labelColor)

    Box(
        Modifier
            .fillMaxWidth()
            .height(92.dp)
            .clip(shape)
            .background(surfaceBg)
            .border(0.75.dp, colors.outlineVariant.copy(alpha = 0.42f), shape)
            .pointerInput(enabled, stepPx) {
                if (!enabled) return@pointerInput
                var lastTick = (latestWeight * 10f).roundToInt()
                detectHorizontalDragGestures(
                    onDragStart = {
                        liveValue = latestWeight
                        lastTick = (latestWeight * 10f).roundToInt()
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val deltaKg = -dragAmount / stepPx * 0.1f
                        val next = (liveValue + deltaKg).coerceIn(MinWeightKg, MaxWeightKg)
                        liveValue = next
                        val nextTick = (next * 10f).roundToInt()
                        if (nextTick != lastTick) {
                            lastTick = nextTick
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            latestOnChange(nextTick / 10f)
                        }
                    },
                    onDragEnd = {
                        val snapped = (liveValue * 10f).roundToInt() / 10f
                        liveValue = snapped
                        latestOnChange(snapped)
                    }
                )
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val topY = 14.dp.toPx()
            val halfVisibleTenths = ((size.width / 2f) / stepPx).toInt() + 2
            val centerTenths = liveValue * 10f
            val firstTick = (centerTenths.toInt() - halfVisibleTenths).coerceAtLeast((MinWeightKg * 10).toInt())
            val lastTick = (centerTenths.toInt() + halfVisibleTenths).coerceAtMost((MaxWeightKg * 10).toInt())

            for (t in firstTick..lastTick) {
                val x = cx + (t - centerTenths) * stepPx
                if (x < -12f || x > size.width + 12f) continue
                val isMajor = t % 10 == 0
                val isHalf = t % 5 == 0 && !isMajor
                val tickH = when {
                    isMajor -> 32.dp.toPx()
                    isHalf -> 22.dp.toPx()
                    else -> 13.dp.toPx()
                }
                val strokeW = when {
                    isMajor -> 2.dp.toPx()
                    isHalf -> 1.4.dp.toPx()
                    else -> 1.dp.toPx()
                }
                val distAlpha = (1f - (abs(x - cx) / (size.width * 0.52f)).coerceIn(0f, 1f)).coerceIn(0.15f, 1f)
                drawLine(
                    color = (if (isMajor) majorColor else minorColor).copy(
                        alpha = (if (isMajor) 0.55f else if (isHalf) 0.34f else 0.22f) * distAlpha
                    ),
                    start = Offset(x, topY),
                    end = Offset(x, topY + tickH),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round
                )
                if (isMajor) {
                    val kgLabel = (t / 10).toString()
                    val layout = textMeasurer.measure(kgLabel, style = labelStyle)
                    drawText(
                        textLayoutResult = layout,
                        color = labelColor.copy(alpha = 0.85f * distAlpha),
                        topLeft = Offset(x - layout.size.width / 2f, topY + 38.dp.toPx())
                    )
                }
            }

            // 中央主色精密指示指针
            drawLine(
                color = needleColor,
                start = Offset(cx, 6.dp.toPx()),
                end = Offset(cx, 54.dp.toPx()),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(
                color = needleColor,
                radius = 4.dp.toPx(),
                center = Offset(cx, 6.dp.toPx())
            )
        }

        // 左右柔雾渐变收边
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .width(34.dp)
                .background(Brush.horizontalGradient(listOf(surfaceBg, Color.Transparent)))
        )
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(34.dp)
                .background(Brush.horizontalGradient(listOf(Color.Transparent, surfaceBg)))
        )
    }
}

@Composable
private fun WeightTimePill(time: String?, enabled: Boolean = true, onTimeChange: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .clip(CircleShape)
            .background(colors.primary.copy(alpha = 0.10f))
            .border(0.75.dp, colors.primary.copy(alpha = 0.24f), CircleShape)
            .clickable(enabled = enabled) { focus.clearFocus(); open = true }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(EaseIcons.Schedule, null, Modifier.size(13.dp), tint = colors.primary)
        Text(
            time ?: "选择时间",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.primary
        )
    }
    if (open) {
        TimePickerSheet(
            initial = time ?: DateUtils.currentTime(),
            showQuickTimes = false,
            onConfirm = { onTimeChange(it); open = false },
            onDismiss = { open = false }
        )
    }
}

@Composable
internal fun WeightTimeField(time: String?, enabled: Boolean = true, onTimeChange: (String) -> Unit) {
    WeightTimePill(time = time, enabled = enabled, onTimeChange = onTimeChange)
}
