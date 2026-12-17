package com.healthdiary.app.ui.components

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.theme.LocalDarkTheme
import com.healthdiary.app.ui.theme.LocalEaseTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 全 App **唯一**的「操作反馈」提示（严格主题自适应 + 趣味灵动交互胶囊）。
 */
object EaseToast {

    private var seq = 0

    internal val currentSeq: Int get() = seq

    internal var current by mutableStateOf<EaseToastMessage?>(null)
        private set

    fun showSuccess(
        message: String,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null
    ) {
        seq += 1
        current = EaseToastMessage(
            id = seq,
            text = message,
            kind = EaseToastKind.SUCCESS,
            actionLabel = actionLabel,
            onAction = onAction,
            durationMillis = if (actionLabel != null) UNDO_MS else SUCCESS_MS,
            createdAtUptimeMs = SystemClock.uptimeMillis()
        )
    }

    fun showError(message: String) {
        seq += 1
        current = EaseToastMessage(
            id = seq,
            text = message,
            kind = EaseToastKind.ERROR,
            actionLabel = null,
            onAction = null,
            durationMillis = ERROR_MS,
            createdAtUptimeMs = SystemClock.uptimeMillis()
        )
    }

    fun dismiss() {
        current = null
    }

    internal fun clear(id: Int) {
        if (current?.id == id) current = null
    }
}

private const val SUCCESS_MS = 2_000L
private const val ERROR_MS = 2_600L
private const val UNDO_MS = 3_900L
private const val EXIT_MS = 170L
private const val EXIT_INT_MS = 170

private val ToastEaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val ToastErrorCoral = Color(0xFFEC4E56)
private val ToastErrorDark = Color(0xFFFF6E76)

internal enum class EaseToastKind { SUCCESS, ERROR }

internal data class EaseToastMessage(
    val id: Int,
    val text: String,
    val kind: EaseToastKind,
    val actionLabel: String?,
    val onAction: (() -> Unit)?,
    val durationMillis: Long,
    val createdAtUptimeMs: Long = SystemClock.uptimeMillis()
)

/**
 * 顶部主题自适应悬浮反馈胶囊 host：
 * - 视觉底线：外壳材质（液态玻璃 / 纸感 / 暖白 / 纯白 / 深色）、描边、投影与主强调色 100% 跟随当前主题；
 * - 趣味微交互：灵动弹性绽放 + 入场斜向柔光扫过 + 成功星芒涟漪粒子 + 下拉果冻拉伸回弹 + 上滑跟手抛离 + 按住暂停。
 */
@Composable
fun EaseToastHost(
    modifier: Modifier = Modifier,
    ignoreExistingOnMount: Boolean = false
) {
    val mountSeq = remember(ignoreExistingOnMount) {
        if (ignoreExistingOnMount) EaseToast.currentSeq else 0
    }
    val rawPending = EaseToast.current
    val pending = rawPending?.takeIf { msg ->
        if (msg.id <= mountSeq) return@takeIf false
        val age = SystemClock.uptimeMillis() - msg.createdAtUptimeMs
        age <= msg.durationMillis + 1_500L
    }

    val motionEnabled = rememberMotionEnabled()
    var shown by remember { mutableStateOf<EaseToastMessage?>(null) }
    var visible by remember { mutableStateOf(false) }
    var paused by remember { mutableStateOf(false) }
    val countdown = remember { Animatable(1f) }

    LaunchedEffect(pending?.id) {
        val msg = pending
        if (msg == null) {
            visible = false
            paused = false
            delay(EXIT_MS)
            if (EaseToast.current == null || EaseToast.current?.id != shown?.id) {
                shown = null
            }
            return@LaunchedEffect
        }
        paused = false
        countdown.snapTo(1f)
        shown = msg
        visible = true
    }

    // 不将 visible 纳入 key，确保到期后 EaseToast.clear 必执行，彻底避免幽灵重放
    LaunchedEffect(shown?.id, paused) {
        val msg = shown ?: return@LaunchedEffect
        if (paused) return@LaunchedEffect
        val remainingMs = (msg.durationMillis * countdown.value).toLong().coerceAtLeast(120L)
        countdown.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = remainingMs.toInt(), easing = LinearEasing)
        )
        if (!paused) {
            EaseToast.clear(msg.id)
        }
    }

    val enterTransition = remember(motionEnabled) {
        if (motionEnabled) {
            fadeIn(tween(140, easing = FastOutSlowInEasing)) +
                scaleIn(
                    initialScale = 0.78f,
                    transformOrigin = TransformOrigin(0.5f, 0f),
                    animationSpec = spring(dampingRatio = 0.62f, stiffness = 440f)
                ) +
                slideInVertically(
                    animationSpec = spring(dampingRatio = 0.68f, stiffness = 450f)
                ) { -(it * 0.65f).toInt() }
        } else {
            fadeIn(tween(110))
        }
    }
    val exitTransition = remember(motionEnabled) {
        if (motionEnabled) {
            fadeOut(tween(EXIT_INT_MS, easing = FastOutSlowInEasing)) +
                scaleOut(
                    targetScale = 0.88f,
                    transformOrigin = TransformOrigin(0.5f, 0f),
                    animationSpec = tween(EXIT_INT_MS, easing = FastOutSlowInEasing)
                ) +
                slideOutVertically(
                    animationSpec = tween(EXIT_INT_MS, easing = FastOutSlowInEasing)
                ) { -(it * 0.45f).toInt() }
        } else {
            fadeOut(tween(110))
        }
    }

    Box(
        modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .displayCutoutPadding()
            .padding(top = 6.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = enterTransition,
            exit = exitTransition
        ) {
            shown?.let { msg ->
                Box(Modifier.fillMaxWidth(0.90f), contentAlignment = Alignment.Center) {
                    com.healthdiary.app.ui.theme.WallpaperOverlay {
                        ThemeAdaptiveToastPill(
                            msg = msg,
                            countdownProgress = countdown.value,
                            motionEnabled = motionEnabled,
                            onPauseChanged = { paused = it }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeAdaptiveToastPill(
    msg: EaseToastMessage,
    countdownProgress: Float,
    motionEnabled: Boolean,
    onPauseChanged: (Boolean) -> Unit
) {
    val dark = LocalDarkTheme.current
    val tokens = LocalEaseTokens.current
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val isSuccess = msg.kind == EaseToastKind.SUCCESS

    // 100% 跟随当前主题主色与材质
    val primary = colors.primary
    val inkColor = lerp(colors.onSurface, colors.onSurfaceVariant, .34f)
    val accentColor = if (isSuccess) primary else if (dark) ToastErrorDark else ToastErrorCoral
    val badgeTop = accentColor.copy(.12f)
    val badgeBottom = accentColor.copy(.19f)
    val base = colors.surface.copy(alpha = if (dark) .94f else .92f)
    val bodyBrush = Brush.horizontalGradient(listOf(lerp(base, accentColor, .035f), base))
    val rimBrush = Brush.verticalGradient(listOf(accentColor.copy(.08f), accentColor.copy(.14f)))

    val shadowColor = if (dark) Color.Black else tokens.cardShadow
    val shadowAmbient = if (dark) 0.34f else (tokens.shadowAmbient * 1.15f).coerceIn(0.05f, 0.12f)
    val shadowSpot = if (dark) 0.44f else (tokens.shadowSpot * 1.10f).coerceIn(0.09f, 0.18f)

    // 趣味微动效状态：手绘对勾 + 星芒粒子绽放 + 斜向柔光扫过 + 连续弹跳
    val checkDraw = remember(msg.id) { Animatable(if (motionEnabled) 0f else 1f) }
    val sparkBurst = remember(msg.id) { Animatable(0f) }
    val sheenSweep = remember(msg.id) { Animatable(0f) }
    val pillPulse = remember { Animatable(1f) }
    var lastId by remember { mutableStateOf(msg.id) }

    LaunchedEffect(msg.id, motionEnabled) {
        if (!motionEnabled) {
            checkDraw.snapTo(1f)
            sparkBurst.snapTo(0f)
            sheenSweep.snapTo(1f)
            pillPulse.snapTo(1f)
            lastId = msg.id
            return@LaunchedEffect
        }
        // 胶囊表面轻盈流光扫过一次
        launch {
            delay(70)
            sheenSweep.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
        }
        if (isSuccess) {
            launch {
                delay(40)
                checkDraw.animateTo(1f, tween(250, easing = ToastEaseOut))
            }
            launch {
                delay(75)
                sparkBurst.animateTo(1f, tween(430, easing = ToastEaseOut))
            }
        }
        if (lastId != msg.id) {
            lastId = msg.id
            pillPulse.animateTo(1.045f, tween(75, easing = FastOutSlowInEasing))
            pillPulse.animateTo(1f, spring(dampingRatio = 0.56f, stiffness = 480f))
        }
    }

    val dismissPx = with(density) { 18.dp.toPx() }
    val maxPullDownPx = with(density) { 18.dp.toPx() }
    val dragOffsetY = remember(msg.id) { Animatable(0f) }
    val pillInteraction = remember { MutableInteractionSource() }
    val pillPressed by pillInteraction.collectIsPressedAsState()

    LaunchedEffect(pillPressed) {
        onPauseChanged(pillPressed)
    }

    Box(
        modifier = Modifier
            .graphicsLayer {
                val dy = dragOffsetY.value
                translationY = dy
                val upProgress = (-dy / (dismissPx * 2.2f)).coerceIn(0f, 1f)
                // 下拉果冻橡皮筋微拉伸效果（Y 微拉长、X 微内收），松手弹性 Q 弹复位
                val downRatio = (dy / maxPullDownPx).coerceIn(0f, 1f)
                alpha = 1f - upProgress * 0.48f
                val pressScale = if (pillPressed) 0.965f else 1f
                val baseScale = pillPulse.value * pressScale * (1f - upProgress * 0.05f)
                scaleX = baseScale * (1f - downRatio * 0.035f)
                scaleY = baseScale * (1f + downRatio * 0.085f)
            }
            .pointerInput(msg.id) {
                detectVerticalDragGestures(
                    onDragStart = {
                        onPauseChanged(true)
                        scope.launch { dragOffsetY.stop() }
                    },
                    onDragEnd = {
                        onPauseChanged(false)
                        if (dragOffsetY.value < -dismissPx) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            EaseToast.dismiss()
                        } else {
                            if (dragOffsetY.value > maxPullDownPx * 0.35f) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            scope.launch {
                                // 果冻回弹弹簧
                                dragOffsetY.animateTo(0f, spring(dampingRatio = 0.48f, stiffness = 420f))
                            }
                        }
                    },
                    onDragCancel = {
                        onPauseChanged(false)
                        scope.launch {
                            dragOffsetY.animateTo(0f, spring(dampingRatio = 0.56f, stiffness = 460f))
                        }
                    },
                    onVerticalDrag = { _, dy ->
                        val next = dragOffsetY.value + if (dy > 0f) dy * 0.34f else dy * 0.92f
                        val clamped = next.coerceIn(-dismissPx * 2.5f, maxPullDownPx)
                        scope.launch { dragOffsetY.snapTo(clamped) }
                    }
                )
            }
            .shadow(
                elevation = 3.dp,
                shape = CircleShape,
                clip = false,
                ambientColor = shadowColor.copy(alpha = shadowAmbient * .45f),
                spotColor = shadowColor.copy(alpha = shadowSpot * .5f)
            )
            .clip(CircleShape)
            .background(bodyBrush, CircleShape)
            .drawWithContent {
                drawContent()
                // 入场斜向柔光扫过（玻璃与浅深主题均轻盈克制，不刺眼）
                val sweep = sheenSweep.value
                if (sweep in 0.01f..0.99f) {
                    val bandW = size.width * 0.32f
                    val centerX = -bandW + (size.width + bandW * 2f) * sweep
                    val sheenAlpha = if (dark) .10f else .52f
                    val sheenColor = Color.White.copy(alpha = sheenAlpha * .24f)
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(Color.Transparent, sheenColor, Color.Transparent),
                            start = Offset(centerX - bandW * 0.5f, 0f),
                            end = Offset(centerX + bandW * 0.5f, size.height)
                        )
                    )
                }
                if (msg.actionLabel != null && countdownProgress > 0.005f) {
                    val barH = 2.dp.toPx()
                    val barW = size.width * countdownProgress.coerceIn(0f, 1f)
                    drawRect(
                        brush = Brush.horizontalGradient(
                            listOf(
                                primary.copy(alpha = 0.25f),
                                primary.copy(alpha = 0.82f)
                            ),
                            startX = 0f,
                            endX = barW.coerceAtLeast(1f)
                        ),
                        topLeft = Offset(0f, size.height - barH),
                        size = Size(barW, barH)
                    )
                }
            }
            .border(0.8.dp, rimBrush, CircleShape)
            .clickable(
                interactionSource = pillInteraction,
                indication = null
            ) {
                if (msg.actionLabel == null) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    EaseToast.dismiss()
                }
            }
            .animateContentSize(
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f)
            )
    ) {
        Row(
            modifier = Modifier.padding(
                start = 8.dp,
                end = if (msg.actionLabel != null) 6.dp else 15.dp,
                top = 7.dp,
                bottom = 7.dp
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 主题色立体微徽章 + 成功 6 点星芒涟漪粒子
            Box(
                modifier = Modifier.size(26.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isSuccess && sparkBurst.value in 0.01f..0.99f) {
                    ToastSparkBurst(
                        progress = sparkBurst.value,
                        color = accentColor.copy(.40f),
                        modifier = Modifier.size(26.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Brush.verticalGradient(listOf(badgeTop, badgeBottom))),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSuccess) {
                        AnimatedCheckMark(
                            progress = checkDraw.value,
                            color = lerp(primary, colors.onSurface, .18f),
                            modifier = Modifier.size(11.dp)
                        )
                    } else {
                        AnimatedErrorMark(
                            color = lerp(accentColor, colors.onSurface, .22f),
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.width(7.dp))

            AnimatedContent(
                targetState = com.healthdiary.app.util.AppCopy.notice(msg.text),
                transitionSpec = {
                    if (motionEnabled) {
                        (fadeIn(tween(140)) + slideInVertically(tween(160)) { it / 3 }) togetherWith
                            (fadeOut(tween(90)) + slideOutVertically(tween(110)) { -it / 3 })
                    } else {
                        fadeIn(tween(80)) togetherWith fadeOut(tween(80))
                    }
                },
                label = "toastTextSwap",
                modifier = Modifier.weight(1f, fill = false)
            ) { text ->
                Text(
                    text = text,
                    color = inkColor,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.5.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.1.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (msg.actionLabel != null) {
                Spacer(Modifier.width(9.dp))
                val actionInteraction = remember { MutableInteractionSource() }
                val actionPressed by actionInteraction.collectIsPressedAsState()
                Box(
                    modifier = Modifier
                        .graphicsLayer {
                            val s = if (actionPressed) 0.90f else 1f
                            scaleX = s
                            scaleY = s
                        }
                        .clip(CircleShape)
                        .background(
                            primary.copy(
                                alpha = if (dark) (if (actionPressed) 0.30f else 0.20f)
                                else (if (actionPressed) 0.20f else 0.12f)
                            )
                        )
                        .clickable(
                            interactionSource = actionInteraction,
                            indication = null
                        ) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            msg.onAction?.invoke()
                            EaseToast.dismiss()
                        }
                        .padding(horizontal = 10.5.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = msg.actionLabel,
                        color = primary,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 12.sp,
                            lineHeight = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** 围绕成功圆标向外轻盈绽放的 6 颗主题色微星点 + 细光环 */
@Composable
private fun ToastSparkBurst(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier) {
        val p = progress.coerceIn(0f, 1f)
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val maxR = size.minDimension * 0.49f
        val alpha = (1f - p).coerceIn(0f, 1f)

        // 扩散柔光细环
        drawCircle(
            color = color.copy(alpha = alpha * 0.38f),
            radius = maxR * (0.62f + 0.38f * p),
            center = Offset(cx, cy),
            style = Stroke(width = 1.2.dp.toPx() * (1f - p * 0.6f))
        )
        // 6 颗微星点沿 60° 均分绽放
        val dotR = 1.25.dp.toPx() * (1f - p * 0.55f)
        val dist = maxR * (0.68f + 0.32f * p)
        for (i in 0 until 6) {
            val angle = (i * 60.0 - 30.0) * PI / 180.0
            drawCircle(
                color = color.copy(alpha = alpha * 0.72f),
                radius = dotR,
                center = Offset(
                    x = cx + (cos(angle) * dist).toFloat(),
                    y = cy + (sin(angle) * dist).toFloat()
                )
            )
        }
    }
}

@Composable
private fun AnimatedCheckMark(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    val path = remember { Path() }
    Canvas(modifier) {
        val p = progress.coerceIn(0f, 1f)
        if (p <= 0.001f) return@Canvas
        val w = size.width
        val h = size.height
        val start = Offset(w * 0.15f, h * 0.53f)
        val mid = Offset(w * 0.41f, h * 0.78f)
        val end = Offset(w * 0.87f, h * 0.24f)

        val split = 0.38f
        path.rewind()
        path.moveTo(start.x, start.y)
        if (p <= split) {
            val t = (p / split).coerceIn(0f, 1f)
            path.lineTo(
                start.x + (mid.x - start.x) * t,
                start.y + (mid.y - start.y) * t
            )
        } else {
            val t = ((p - split) / (1f - split)).coerceIn(0f, 1f)
            path.lineTo(mid.x, mid.y)
            path.lineTo(
                mid.x + (end.x - mid.x) * t,
                mid.y + (end.y - mid.y) * t
            )
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(
                width = 2.0.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}

@Composable
private fun AnimatedErrorMark(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier) {
        val cx = size.width * 0.5f
        val strokeW = 2.0.dp.toPx()
        drawLine(
            color = color,
            start = Offset(cx, size.height * 0.17f),
            end = Offset(cx, size.height * 0.56f),
            strokeWidth = strokeW,
            cap = StrokeCap.Round
        )
        drawCircle(
            color = color,
            radius = strokeW * 0.58f,
            center = Offset(cx, size.height * 0.80f)
        )
    }
}
