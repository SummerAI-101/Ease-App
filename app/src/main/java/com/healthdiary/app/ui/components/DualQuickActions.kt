package com.healthdiary.app.ui.components

import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.ui.theme.LocalDarkTheme
import com.healthdiary.app.util.RecordArcPoint
import com.healthdiary.app.util.recordArcAnimatedPoint
import com.healthdiary.app.util.recordArcPoints
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// 当前浮动按钮实际占用高度及其与底栏的间距，只用于列表末尾滚动避让。
internal val LocalQuickActionClearance = compositionLocalOf { 0.dp }

/**
 * 首页右下角「轻雾淡雅一体悬浮胶囊」（92dp × 44dp）：
 * - 极度克制淡化，不抢主内容视觉：素雅半透浅雾白底 + 0.75dp 极细描边 + 羽量微影；
 * - 拍照与「+」合而为一、左右轻盈对称，中置极细浅灰呼吸竖线；
 * - 图标采用柔和低饱和灰蓝墨色，长按「+」收为 44dp 浅雾圆钮并展开 3 颗同质感快捷圆钮。
 */
internal val QuickActionsHeight = 44.dp
internal val QuickActionsWidth = 92.dp
internal val QuickActionsGapAboveBar = 14.dp

@Composable
fun DualQuickActions(
    currentRoute: String?,
    open: Boolean,
    onAdd: () -> Unit,
    onCamera: () -> Unit,
    onRecord: (Int) -> Unit
) {
    if (com.healthdiary.app.ui.theme.LocalOpenWallpaper.current) {
        com.healthdiary.app.ui.theme.WallpaperOverlay {
            DualQuickActions(currentRoute, open, onAdd, onCamera, onRecord)
        }
        return
    }
    val custom = com.healthdiary.app.ui.theme.LocalCustomWallpaper.current != null
    val colors = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var expanded by remember { mutableStateOf(false) }
    var hover by remember { mutableStateOf<Int?>(null) }
    var plusPressed by remember { mutableStateOf(false) }
    var instantHidden by remember { mutableStateOf(false) }
    var barCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var plusCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val enabled = rememberMotionEnabled()
    val haptic = LocalHapticFeedback.current

    val cameraInteraction = remember { MutableInteractionSource() }
    val cameraPressed by cameraInteraction.collectIsPressedAsState()
    val cameraIconScale by animateFloatAsState(
        targetValue = if (cameraPressed) 0.88f else 1f,
        animationSpec = if (enabled) spring(dampingRatio = 0.56f, stiffness = 540f) else snap(),
        label = "cameraIconScale"
    )
    val plusIconScale by animateFloatAsState(
        targetValue = if (plusPressed) 0.88f else 1f,
        animationSpec = if (enabled) spring(dampingRatio = 0.56f, stiffness = 540f) else snap(),
        label = "plusIconScale"
    )
    val pillScale by animateFloatAsState(
        targetValue = if (cameraPressed || plusPressed) 0.97f else 1f,
        animationSpec = if (enabled) spring(dampingRatio = 0.62f, stiffness = 540f) else snap(),
        label = "quickPillScale"
    )
    val turn by animateFloatAsState(
        targetValue = if (expanded || open) 45f else 0f,
        animationSpec = if (enabled) spring(dampingRatio = 0.64f, stiffness = Spring.StiffnessMedium) else snap(),
        label = "plusOrbTurn"
    )

    // Keep the shared record dispatcher IDs: 0 = food, 2 = exercise, 4 = AI.
    val recordIds = remember { listOf(0, 2, 4) }
    val phases = remember { List(recordIds.size) { Animatable(0f) } }

    fun forceResetImmediate() {
        instantHidden = true
        expanded = false
        hover = null
        plusPressed = false
        scope.launch {
            phases.forEach { it.snapTo(0f) }
        }
    }

    val selectRecord by rememberUpdatedState(onRecord)
    val shortPress by rememberUpdatedState(onAdd)

    fun triggerRecordAndSnapClose(recordId: Int) {
        instantHidden = true
        expanded = false
        hover = null
        plusPressed = false
        scope.launch {
            phases.forEach { it.snapTo(0f) }
            selectRecord(recordId)
        }
    }

    BackHandler(expanded) {
        expanded = false
        hover = null
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_RESUME) {
                forceResetImmediate()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            expanded = false
            hover = null
            plusPressed = false
            instantHidden = true
        }
    }

    LaunchedEffect(currentRoute) {
        if (currentRoute != Routes.HOME || expanded || phases.any { it.value > 0f }) {
            instantHidden = true
            expanded = false
            hover = null
            plusPressed = false
            phases.forEach { it.snapTo(0f) }
        }
    }

    LaunchedEffect(expanded, enabled, instantHidden) {
        if (instantHidden && !expanded) {
            phases.forEach { it.snapTo(0f) }
            return@LaunchedEffect
        }
        coroutineScope {
            phases.forEachIndexed { i, phase ->
                launch {
                    if (expanded && enabled) delay(i * 32L)
                    phase.animateTo(
                        if (expanded) 1f else 0f,
                        tween(if (enabled) (if (expanded) 260 else 120) else 0, easing = FastOutSlowInEasing)
                    )
                }
            }
        }
    }

    val primary = colors.primary
    // 淡淡素雅浅雾质感：融入背景、毫不刺眼
    val mistSurface = if (dark) Color(0xD8212631) else Color(0xEBFFFFFF)
    val mistBorder = if (dark) Color.White.copy(alpha = 0.11f) else Color(0xFFE1E7F2)
    val dividerColor = if (dark) Color.White.copy(alpha = 0.12f) else Color(0xFFDCE3EF)
    val cameraInk = if (dark) Color(0xFFB8C2D4) else colors.onSurfaceVariant.copy(alpha = 0.72f)
    val plusInk = if (dark) Color(0xFFD6E2FA) else lerp(colors.onSurfaceVariant, primary, 0.42f)
    val pressHalo = if (dark) Color.White.copy(alpha = 0.08f) else colors.onSurface.copy(alpha = 0.055f)

    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(QuickActionsHeight)
            .graphicsLayer { clip = false }
            .onGloballyPositioned { barCoordinates = it }
    ) {
        val width = maxWidth
        val origin = RecordArcPoint(width.value - QuickActionsHeight.value * 0.5f, QuickActionsHeight.value * 0.5f)
        val density = LocalDensity.current
        val points = remember(width) { recordArcPoints(width.value) }
        val labels = listOf("饮食记录", "运动记录", "AI 记录")
        val icons = listOf(QuickActionArtwork.Food, QuickActionArtwork.Exercise, QuickActionArtwork.Ai)
        val arcTints = remember(dark) {
            if (dark) listOf(Color(0xFFE09782), Color(0xFF70C5A2), Color(0xFFA09AE0))
            else listOf(Color(0xFFD67A62), Color(0xFF42A681), Color(0xFF7872CC))
        }

        val cameraVisible = !expanded
        val cameraAlpha by animateFloatAsState(
            targetValue = if (cameraVisible) 1f else 0f,
            animationSpec = if (enabled) tween(if (cameraVisible) 180 else 90, easing = FastOutSlowInEasing) else snap(),
            label = "quickCameraAlpha"
        )
        val animatedPillWidth by animateDpAsState(
            targetValue = if (expanded) QuickActionsHeight else QuickActionsWidth,
            animationSpec = if (enabled) spring(dampingRatio = 0.78f, stiffness = 540f) else snap(),
            label = "quickPillWidth"
        )
        val animatedPillLeft = width - animatedPillWidth

        // 1. 长按展开的 3 颗同款浅雾淡雅圆钮
        if (!instantHidden && (expanded || phases.any { it.value > 0.005f })) {
            points.forEachIndexed { index, point ->
                val phase = phases[index].value
                if (phase > 0.005f) {
                    val isHovered = hover == index
                    val grow by animateFloatAsState(
                        if (isHovered) 1.14f else 1f,
                        if (enabled) spring(dampingRatio = 0.58f, stiffness = 480f) else snap(),
                        label = "arcHover"
                    )
                    val orbBg by animateColorAsState(
                        targetValue = if (isHovered) primary.copy(alpha = if (dark) 0.28f else 0.14f) else mistSurface,
                        animationSpec = tween(120),
                        label = "arcOrbBg"
                    )
                    val orbTint by animateColorAsState(
                        targetValue = if (isHovered) primary else arcTints[index],
                        animationSpec = tween(120),
                        label = "arcIconTint"
                    )
                    Box(
                        Modifier
                            .offset(x = (point.x - 22).dp, y = (point.y - 22).dp)
                            .size(44.dp)
                            .zIndex(10f)
                            .graphicsLayer {
                                alpha = phase
                                scaleX = (0.66f + 0.34f * phase) * grow
                                scaleY = scaleX
                                val position = recordArcAnimatedPoint(origin, point, phase)
                                translationX = (position.x - point.x).dp.toPx()
                                translationY = (position.y - point.y).dp.toPx()
                                rotationZ = if (isHovered) -4f * (grow - 1f) / 0.14f else 0f
                            }
                            .shadow(
                                elevation = if (isHovered) 6.dp else 3.5.dp,
                                shape = CircleShape,
                                clip = false,
                                ambientColor = Color.Black.copy(alpha = if (dark) 0.20f else 0.05f),
                                spotColor = Color.Black.copy(alpha = if (dark) 0.28f else 0.08f)
                            )
                            .clip(CircleShape)
                            .background(orbBg, CircleShape)
                            .border(0.75.dp, if (isHovered) primary.copy(alpha = 0.35f) else mistBorder, CircleShape)
                            .clickable { triggerRecordAndSnapClose(recordIds[index]) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            icons[index],
                            labels[index],
                            tint = orbTint,
                            modifier = Modifier
                                .size(19.dp)
                                .graphicsLayer { if (index == 1) rotationZ = -20f }
                        )
                    }
                }
            }
        }

        // 2. 轻雾淡雅一体胶囊（拍照 | 极细竖线 | +），静谧不扎眼
        Box(
            modifier = Modifier
                .offset(x = animatedPillLeft)
                .width(animatedPillWidth)
                .height(QuickActionsHeight)
                .graphicsLayer {
                    scaleX = pillScale
                    scaleY = pillScale
                }
                .shadow(
                    elevation = if (dark) 4.dp else 3.5.dp,
                    shape = CircleShape,
                    clip = false,
                    ambientColor = Color.Black.copy(alpha = if (dark) 0.20f else 0.045f),
                    spotColor = Color.Black.copy(alpha = if (dark) 0.28f else 0.075f)
                )
                .clip(CircleShape)
                .background(mistSurface, CircleShape)
                .border(0.75.dp, mistBorder, CircleShape)
        ) {
            // 左半：柔和灰蓝拍照图标
            if (cameraAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .width(QuickActionsWidth - QuickActionsHeight)
                        .fillMaxHeight()
                        .graphicsLayer {
                            alpha = cameraAlpha
                            scaleX = 0.80f + 0.20f * cameraAlpha
                            scaleY = scaleX
                        }
                        .clickable(
                            interactionSource = cameraInteraction,
                            indication = null,
                            enabled = cameraVisible,
                            role = Role.Button,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                forceResetImmediate()
                                onCamera()
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (cameraPressed) {
                        Box(Modifier.size(34.dp).clip(CircleShape).background(pressHalo))
                    }
                    Icon(
                        EaseIcons.QuickCameraBold,
                        "拍照识别",
                        tint = cameraInk,
                        modifier = Modifier
                            .size(18.dp)
                            .graphicsLayer {
                                scaleX = cameraIconScale
                                scaleY = cameraIconScale
                            }
                    )
                }

                // 中央极淡呼吸分隔竖线
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset(x = 1.dp)
                        .width(0.8.dp)
                        .height(14.dp)
                        .graphicsLayer { alpha = cameraAlpha }
                        .clip(CircleShape)
                        .background(dividerColor)
                )
            }

            // 右半：温和浅蓝灰「+」
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(QuickActionsHeight)
                    .fillMaxHeight()
                    .onGloballyPositioned { plusCoordinates = it }
                    .semantics {
                        contentDescription = "快捷记录"
                        role = Role.Button
                        onClick {
                            forceResetImmediate()
                            shortPress()
                            true
                        }
                        onLongClick("展开弧形菜单") {
                            instantHidden = false
                            expanded = true
                            true
                        }
                    }
                    .pointerInput(currentRoute, width, custom) {
                        awaitEachGesture {
                            var navigated = false
                            try {
                                val down = awaitFirstDown()
                                plusPressed = true
                                val longPress = awaitLongPressOrCancellation(down.id)
                                if (longPress == null) {
                                    if (currentEvent.changes.any { it.id == down.id && !it.pressed && !it.isConsumed }) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        forceResetImmediate()
                                        shortPress()
                                    }
                                } else {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    instantHidden = false
                                    expanded = true
                                    hover = null
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                        val p = change.position
                                        val local = plusCoordinates?.let { barCoordinates?.localPositionOf(it, p) }
                                        val x = if (local != null) {
                                            with(density) { local.x.toDp().value }
                                        } else {
                                            with(density) { p.x.toDp().value } + (width - QuickActionsHeight).value
                                        }
                                        val y = if (local != null) {
                                            with(density) { local.y.toDp().value }
                                        } else {
                                            with(density) { p.y.toDp().value }
                                        }
                                        val next = points.indices
                                            .filter { phases[it].value >= 0.55f }
                                            .minByOrNull { index ->
                                                val animated = recordArcAnimatedPoint(origin, points[index], phases[index].value)
                                                kotlin.math.hypot(animated.x - x, animated.y - y)
                                            }
                                            ?.takeIf { index ->
                                                val animated = recordArcAnimatedPoint(origin, points[index], phases[index].value)
                                                kotlin.math.hypot(animated.x - x, animated.y - y) <= 29f
                                            }
                                        if (next != hover && next != null) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        hover = next
                                        change.consume()
                                        if (!change.pressed) {
                                            val selected = hover
                                            if (selected != null) {
                                                navigated = true
                                                triggerRecordAndSnapClose(recordIds[selected])
                                            } else {
                                                expanded = false
                                                hover = null
                                            }
                                            break
                                        }
                                    }
                                }
                            } finally {
                                if (!navigated) {
                                    expanded = false
                                    hover = null
                                }
                                plusPressed = false
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                if (plusPressed) {
                    Box(Modifier.size(34.dp).clip(CircleShape).background(pressHalo))
                }
                Icon(
                    EaseIcons.QuickPlusBold,
                    null,
                    tint = plusInk,
                    modifier = Modifier
                        .size(19.dp)
                        .graphicsLayer {
                            scaleX = plusIconScale
                            scaleY = plusIconScale
                            rotationZ = turn
                        }
                )
            }
        }
    }
}
