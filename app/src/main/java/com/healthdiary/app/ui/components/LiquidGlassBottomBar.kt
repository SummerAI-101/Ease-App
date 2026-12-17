package com.healthdiary.app.ui.components

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastFirstOrNull
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.healthdiary.app.ui.icons.EaseGlyph
import com.healthdiary.app.ui.theme.LocalDarkTheme
import com.healthdiary.app.ui.theme.LocalEaseTokens
import com.healthdiary.app.ui.theme.LocalGlassBlur
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.hazeChild
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

/**
 * 底部液态玻璃导航栏单个 Tab 数据模型。
 */
@Immutable
data class NavItem(
    val label: String,
    val icon: EaseGlyph,
    val selectedIcon: EaseGlyph = icon,
    @androidx.annotation.DrawableRes val skinIcon: Int? = null
)

/**
 * 保留公开物理配置参数（兼容既有调用点；核心动效严格遵循 Kyant0/AndroidLiquidGlass LiquidBottomTabs）。
 */
@Immutable
data class LiquidGlassPhysicsConfig(
    val maxStretchX: Float = 0.22f,
    val maxSquashY: Float = 0.045f,
    val springDampingRatio: Float = 0.65f,
    val springStiffness: Float = 400f,
    val depthEffect: Float = 0.05f,
    val refractionHeight: Dp = 10.dp,
    val refractionAmount: Dp = 14.dp,
    val dispersionRatio: Float = 0.04f
)

object LiquidGlassBarDefaults {
    /** 外层胶囊主体高度：56dp（精巧轻盈的悬浮比例，内胶囊 48dp 与外层完全同心） */
    val DockHeight: Dp = 56.dp
    /** 静止态内胶囊均匀内边距：4dp（内胶囊高 48dp，与 56dp 底座严格同心） */
    val DockPaddingHorizontal: Dp = 4.dp
    val DockPaddingVertical: Dp = 4.dp
    /** 左右外边距：24dp（更轻盈收拢的悬浮观感） */
    val HorizontalMargin: Dp = 24.dp
    /** 胶囊底边距离系统手势安全区上方的悬浮间距：10dp */
    val BottomFloatGap: Dp = 10.dp
    /** 按压时水滴由 graphicsLayer 自由形变，不额外占用布局高度 */
    val LensBleedVertical: Dp = 0.dp
    /** 外层底栏高斯模糊半径：3.5dp（清透薄雾感，背后色彩与内容柔和透出） */
    val BlurRadius: Dp = 3.5.dp
    /** 外层底栏浅色模式底色（轻透 0.10 薄雾玻璃质感） */
    val ContainerLight: Color = Color.White.copy(alpha = 0.10f)
    /** 外层底栏深色模式底色（轻透 0.16 深色薄雾质感） */
    val ContainerDark: Color = Color(0xFF12161E).copy(alpha = 0.16f)
    /** 未选中态文字/图标色 */
    val UnselectedLight: Color = Color(0xFF2B3240)
    val UnselectedDark: Color = Color(0xFFE7ECF5)
    val ActiveBlue: Color = Color(0xFF0088FF)
}

/**
 * 借鉴 **OriginOS 液态玻璃** 空间光学与流体张力的底部悬浮液态玻璃导航栏（零嵌套 record + 120fps）：
 *
 * 1. **Layer 1 连续空间磨砂玻璃底座** (`56dp`, `padding = 4dp`, `CircleShape`)：
 *    `vibrancy(1.5x) + blur(14dp) + lens(18dp, 16dp)` + 空间磨砂乳白/烟熏底色 + 顶部柔光面
 *    + `LiquidHighlight` 边缘光 + `LiquidShadow` 柔影；底层始终完整连贯，未选中图标行在指示胶囊区以 `ClipOp.Difference` 精准让位。
 * 2. **Layer 2 选中态图标离屏捕获层** (`48dp`, 纯图标/文字离屏捕获，零嵌套 `GraphicsLayer.record`)：
 *    全员实心选中色 (`activeTint`) + 按压 `1.0 -> 1.10x` 轻盈放大，供 Layer 3 实时透镜折射。
 * 3. **Layer 3 液态玻璃水滴滑块** (`48dp`, `fillMaxWidth(1/count)`)：
 *    - **不直接采样未模糊的底层页面**：始终浮在 Layer 1 完整的空间磨砂底座之上，彻底杜绝长按滑动时把底座后方内容「挖洞透出来」的问题；
 *    - **静止态 (`pressProgress == 0`)**：克制干净的柔雾胶囊 + 实心选中图标，零额外 GPU RenderEffect 开销；
 *    - **长按 / 滑动 (`pressProgress -> 1`)**：平滑浮起为 3D 立体晶透液滴（柔白/烟熏光面 + 45° 边缘高光 + 内阴影 + 轻柔投影），
 *      随滑动速度 Q 弹拉伸回弹，仅对内部选中图标施加球面透镜折射与克制色散（`depthEffect = true`），
 *      底部始终承接柔和的空间磨砂光感，视觉通透且无杂乱透底。
 */
@Composable
fun LiquidGlassBottomBar(
    items: List<NavItem>,
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    dockHeight: Dp = LiquidGlassBarDefaults.DockHeight,
    dockPaddingHorizontal: Dp = LiquidGlassBarDefaults.DockPaddingHorizontal,
    dockPaddingVertical: Dp = LiquidGlassBarDefaults.DockPaddingVertical,
    horizontalMargin: Dp = LiquidGlassBarDefaults.HorizontalMargin,
    bottomFloatGap: Dp = LiquidGlassBarDefaults.BottomFloatGap,
    includeNavigationBarInsets: Boolean = true,
    activeTint: Color = MaterialTheme.colorScheme.primary,
    inactiveTint: Color? = null,
    physics: LiquidGlassPhysicsConfig = LiquidGlassPhysicsConfig()
) {
    if (items.isEmpty()) return
    val count = items.size
    val clampedSelected = selectedIndex.coerceIn(0, count - 1)
    val latestOnSelect by rememberUpdatedState(onTabSelected)
    val latestSelected by rememberUpdatedState(clampedSelected)

    val dark = LocalDarkTheme.current
    val tokens = LocalEaseTokens.current
    val density = LocalDensity.current
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val view = LocalView.current
    val motionEnabled = rememberMotionEnabled()
    val latestMotionEnabled by rememberUpdatedState(motionEnabled)
    val glassBlurEnabled = LocalGlassBlur.current
    val rootBgSource = LocalRootBackdropLayer.current
    val pageLayerSource = LocalBottomGlassLayer.current
    val canSampleLive = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        (rootBgSource != null || pageLayerSource != null) &&
        glassBlurEnabled && view.isHardwareAccelerated
    val canUseRenderEffects = canSampleLive && isLiquidRenderEffectSupported()

    val resolvedInactive = inactiveTint
        ?: if (dark) LiquidGlassBarDefaults.UnselectedDark else LiquidGlassBarDefaults.UnselectedLight
    val containerColor = when {
        canUseRenderEffects -> if (dark) LiquidGlassBarDefaults.ContainerDark else LiquidGlassBarDefaults.ContainerLight
        dark -> Color(0xFF181C24).copy(alpha = 0.42f)
        else -> Color(0xFFFCFCFE).copy(alpha = 0.42f)
    }

    val screenBackdrop = remember(rootBgSource, pageLayerSource, tokens.bgGradient, canSampleLive) {
        LiveWindowLiquidBackdrop(
            rootBgSource = rootBgSource,
            pageLayerSource = pageLayerSource,
            fallbackGradient = tokens.bgGradient,
            canSampleLive = canSampleLive
        )
    }
    val dockSurfaceBackdrop = rememberCapturedLayerBackdrop()
    val accentTabsBackdrop = rememberCapturedLayerBackdrop()
    val dropletBackdrop = rememberCombinedLiquidBackdrop(dockSurfaceBackdrop, accentTabsBackdrop)

    val animationScope = rememberCoroutineScope()
    var currentIndex by remember { mutableIntStateOf(clampedSelected) }
    var isGestureActive by remember { mutableStateOf(false) }

    val innerHeight = (dockHeight - dockPaddingVertical * 2).coerceAtLeast(36.dp)
    // 液滴按压时自然舒展贴合底座高度（~1.17x），既具弹性立体感，又避免过度溢出底座导致上下透明泛白边
    val pressedScale = remember(innerHeight, dockHeight) {
        ((dockHeight.value + 0.5f) / innerHeight.value.coerceAtLeast(36f)).coerceIn(1.12f, 1.17f)
    }
    val maxBarWidth = when (count) {
        1, 2 -> 240.dp
        3 -> 304.dp
        else -> 368.dp
    }

    val dampedDragAnimation = remember(animationScope, count, pressedScale) {
        KyantDampedDragAnimation(
            animationScope = animationScope,
            initialValue = clampedSelected.toFloat(),
            valueRange = 0f..(count - 1).toFloat(),
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = pressedScale,
            motionEnabledProvider = { latestMotionEnabled }
        )
    }

    LaunchedEffect(clampedSelected, count) {
        if (!isGestureActive && clampedSelected != currentIndex) {
            currentIndex = clampedSelected
            dampedDragAnimation.animateToValue(clampedSelected.toFloat())
        } else if (!isGestureActive && abs(dampedDragAnimation.targetValue - clampedSelected.toFloat()) > 0.01f) {
            dampedDragAnimation.snapToValue(clampedSelected.toFloat())
        }
    }

    val offsetAnimation = remember { Animatable(0f) }
    val cutoutPath = remember { Path() }
    val interactiveHighlight = remember(animationScope) {
        KyantInteractiveHighlight(
            animationScope = animationScope,
            position = { size, _ ->
                val padPx = with(density) { dockPaddingHorizontal.toPx() }
                val tabW = ((size.width - padPx * 2f) / count).coerceAtLeast(1f)
                val fraction = (offsetAnimation.value / size.width.coerceAtLeast(1f)).fastCoerceIn(-1f, 1f)
                val panelOff = with(density) { 3.dp.toPx() * fraction.sign * EaseOut.transform(abs(fraction)) }
                val x = if (isLtr) {
                    padPx + (dampedDragAnimation.value + 0.5f) * tabW + panelOff
                } else {
                    size.width - padPx - (dampedDragAnimation.value + 0.5f) * tabW + panelOff
                }
                Offset(x, size.height / 2f)
            }
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { clip = false }
            .then(if (includeNavigationBarInsets) Modifier.navigationBarsPadding() else Modifier)
            .padding(
                start = horizontalMargin,
                end = horizontalMargin,
                bottom = bottomFloatGap
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = maxBarWidth)
                .height(dockHeight)
                .graphicsLayer { clip = false }
                .pointerInput(count, isLtr) {
                    val padPx = with(density) { dockPaddingHorizontal.toPx() }
                    val dragThreshold = viewConfiguration.touchSlop * 0.35f

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val barW = size.width.toFloat().coerceAtLeast(1f)
                        val tabW = ((barW - padPx * 2f) / count).coerceAtLeast(1f)
                        val maxSlot = (count - 1).toFloat()

                        fun xToSlot(px: Float): Float {
                            val logicalX = if (isLtr) px else barW - px
                            return ((logicalX - padPx) / tabW - 0.5f).coerceIn(0f, maxSlot)
                        }

                        val downSlot = xToSlot(down.position.x).roundToInt().coerceIn(0, count - 1)
                        var lastTickSlot = downSlot
                        var hasDragged = false
                        var totalDragX = 0f

                        isGestureActive = true
                        dampedDragAnimation.press()
                        interactiveHighlight.onPressStart(down.position)
                        if (downSlot != currentIndex) {
                            dampedDragAnimation.updateValue(downSlot.toFloat())
                        }

                        var pointerId = down.id
                        var completedCleanly = false
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.fastFirstOrNull { it.id == pointerId } ?: break
                                if (change.changedToUpIgnoreConsumed()) {
                                    val otherDown = event.changes.fastFirstOrNull { it.pressed }
                                    if (otherDown == null) {
                                        if (hasDragged) change.consume()
                                        completedCleanly = true
                                        break
                                    } else {
                                        pointerId = otherDown.id
                                        continue
                                    }
                                }
                                val delta = change.positionChange()
                                if (delta != Offset.Zero) {
                                    totalDragX += abs(delta.x)
                                    if (!hasDragged && totalDragX > dragThreshold) {
                                        hasDragged = true
                                    }
                                    if (hasDragged) {
                                        change.consume()
                                        val dir = if (isLtr) 1f else -1f
                                        val nextValue = (dampedDragAnimation.targetValue + (delta.x / tabW) * dir)
                                            .fastCoerceIn(0f, maxSlot)
                                        dampedDragAnimation.updateValue(nextValue)
                                        animationScope.launch {
                                            offsetAnimation.snapTo(offsetAnimation.value + delta.x)
                                        }
                                        interactiveHighlight.onMove(change.position)

                                        val hovered = nextValue.fastRoundToInt().coerceIn(0, count - 1)
                                        if (hovered != lastTickSlot) {
                                            lastTickSlot = hovered
                                            performSelectionTick(view)
                                        }
                                    }
                                }
                            }
                        } finally {
                            val targetIndex = when {
                                hasDragged -> dampedDragAnimation.targetValue.fastRoundToInt().coerceIn(0, count - 1)
                                completedCleanly -> downSlot
                                else -> latestSelected
                            }
                            if (!hasDragged && completedCleanly && targetIndex != currentIndex) {
                                performSelectionTick(view)
                            }
                            currentIndex = targetIndex
                            if (completedCleanly || hasDragged) {
                                latestOnSelect(targetIndex)
                            }
                            dampedDragAnimation.updateValue(targetIndex.toFloat())
                            dampedDragAnimation.release()
                            interactiveHighlight.onRelease()
                            animationScope.launch {
                                offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                            }
                            isGestureActive = false
                        }
                    }
                },
            contentAlignment = Alignment.CenterStart
        ) {
            val maxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val tabWidth = with(density) {
                ((maxW - (dockPaddingHorizontal * 2).toPx()) / count).coerceAtLeast(1f)
            }
            val panelOffset by remember(density, maxW) {
                derivedStateOf {
                    val fraction = (offsetAnimation.value / maxW).fastCoerceIn(-1f, 1f)
                    with(density) {
                        3.dp.toPx() * fraction.sign * EaseOut.transform(abs(fraction))
                    }
                }
            }

            // =========================================================================
            // Layer 1: 清透液态玻璃底座（顺序捕获已模糊着色的玻璃表面供 Layer 3 折射，零嵌套 record）
            // =========================================================================
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        translationX = panelOffset
                    }
                    .drawLiquidBackdrop(
                        backdrop = screenBackdrop,
                        shape = { CircleShape },
                        effects = {
                            if (canUseRenderEffects) {
                                vibrancy()
                                blur(LiquidGlassBarDefaults.BlurRadius.toPx())
                                lens(9.dp.toPx(), 7.dp.toPx())
                            }
                        },
                        highlight = {
                            LiquidHighlight(
                                width = 0.55.dp,
                                alpha = if (dark) 0.24f else 0.44f,
                                color = Color.White.copy(alpha = if (dark) 0.30f else 0.48f),
                                blendMode = BlendMode.SrcOver,
                                falloff = 1.9f
                            )
                        },
                        shadow = {
                            LiquidShadow(
                                radius = 16.dp,
                                offset = DpOffset(0.dp, 3.dp),
                                color = Color.Black.copy(alpha = if (dark) 0.16f else 0.06f)
                            )
                        },
                        captureSurfaceTo = dockSurfaceBackdrop,
                        onDrawSurface = {
                            if (panelOffset.isFinite()) drawRect(containerColor)
                        }
                    )
                    .then(interactiveHighlight.modifier)
                    .height(dockHeight)
                    .fillMaxWidth()
                    .padding(horizontal = dockPaddingHorizontal, vertical = dockPaddingVertical),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .selectableGroup()
                        .drawWithContent {
                            val slotPos = if (isLtr) dampedDragAnimation.value
                            else (count - 1f - dampedDragAnimation.value)
                            val vel = dampedDragAnimation.velocity / 10f
                            val sx = dampedDragAnimation.scaleX / (1f - (vel * 0.55f).fastCoerceIn(-0.14f, 0.14f))
                            val sy = dampedDragAnimation.scaleY * (1f - (vel * 0.18f).fastCoerceIn(-0.05f, 0.05f))
                            val w = tabWidth * sx
                            val h = size.height * sy
                            val cx = (slotPos + 0.5f) * tabWidth
                            val cy = size.height * 0.5f
                            val r = minOf(w, h) * 0.5f
                            cutoutPath.rewind()
                            cutoutPath.addRoundRect(
                                RoundRect(
                                    left = cx - w * 0.5f,
                                    top = cy - h * 0.5f,
                                    right = cx + w * 0.5f,
                                    bottom = cy + h * 0.5f,
                                    cornerRadius = CornerRadius(r, r)
                                )
                            )
                            clipPath(cutoutPath, clipOp = ClipOp.Difference) {
                                this@drawWithContent.drawContent()
                            }
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEachIndexed { index, item ->
                        KyantLiquidTabCell(
                            item = item,
                            selected = index == clampedSelected,
                            isAccentLayer = false,
                            tint = resolvedInactive,
                            scaleProvider = { 1f },
                            onSemanticClick = { latestOnSelect(index) }
                        )
                    }
                }
            }

            // =========================================================================
            // Layer 2: 纯选中色图标离屏捕获层（无嵌套 record，供 Layer 3 静止/透镜折射复用）
            // =========================================================================
            Row(
                modifier = Modifier
                    .clearAndSetSemantics {}
                    .graphicsLayer {
                        translationX = panelOffset
                    }
                    .padding(horizontal = dockPaddingHorizontal)
                    .height(innerHeight)
                    .fillMaxWidth()
                    .captureInvisibleLayer(
                        backdrop = accentTabsBackdrop,
                        invalidationTick = { dampedDragAnimation.pressProgress + panelOffset }
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { index, item ->
                    KyantLiquidTabCell(
                        item = item,
                        selected = index == clampedSelected,
                        isAccentLayer = true,
                        tint = activeTint,
                        scaleProvider = { lerp(1f, 1.10f, dampedDragAnimation.pressProgress) },
                        onSemanticClick = {}
                    )
                }
            }

            // =========================================================================
            // Layer 3: 液态玻璃折射水滴
            // - 采样「已模糊磨砂的底座表面 dockSurfaceBackdrop + 选中图标 accentTabsBackdrop」：
            //   既彻底杜绝把底座后方清晰页面透出来，又让球面透镜真正折射底座玻璃边缘与图标！
            // - 零多余乳白覆层，纯靠光学透镜折射 + 7 波段色散 + 45° 边缘高光 + 柔影呈现液态玻璃质感。
            // =========================================================================
            Box(
                modifier = Modifier
                    .padding(horizontal = dockPaddingHorizontal)
                    .graphicsLayer {
                        clip = false
                        translationX = if (isLtr) {
                            dampedDragAnimation.value * tabWidth + panelOffset
                        } else {
                            (count - 1f - dampedDragAnimation.value) * tabWidth + panelOffset
                        }
                    }
                    .drawLiquidBackdrop(
                        backdrop = dropletBackdrop,
                        shape = { CircleShape },
                        dynamicEffects = true,
                        drawBackdropCondition = { dampedDragAnimation.pressProgress > 0.005f },
                        effects = {
                            if (canUseRenderEffects) {
                                val progress = dampedDragAnimation.pressProgress
                                if (progress > 0.005f) {
                                    lens(
                                        refractionHeight = 12.dp.toPx() * progress,
                                        refractionAmount = 18.dp.toPx() * progress,
                                        depthEffect = true,
                                        chromaticAberration = true,
                                        dispersionStrength = 0.78f
                                    )
                                }
                            }
                        },
                        highlight = {
                            val progress = dampedDragAnimation.pressProgress
                            if (progress > 0.005f) {
                                // 克制的 45° 定向光学微高光（高 falloff + SrcOver），彻底消除长按时整圈发白的「白边」感
                                LiquidHighlight(
                                    width = 0.5.dp,
                                    alpha = progress * (if (dark) 0.34f else 0.28f),
                                    color = Color.White.copy(alpha = if (dark) 0.40f else 0.48f),
                                    blendMode = BlendMode.SrcOver,
                                    falloff = 2.6f
                                )
                            } else null
                        },
                        shadow = {
                            val progress = dampedDragAnimation.pressProgress
                            if (progress > 0.005f) {
                                LiquidShadow(
                                    radius = 16.dp,
                                    offset = DpOffset(0.dp, 3.dp),
                                    color = Color.Black.copy(alpha = if (dark) 0.30f else 0.12f),
                                    alpha = progress
                                )
                            } else null
                        },
                        innerShadow = {
                            val progress = dampedDragAnimation.pressProgress
                            if (progress > 0.005f) {
                                LiquidInnerShadow(
                                    radius = 7.dp * progress,
                                    color = Color.Black.copy(alpha = if (dark) 0.22f else 0.10f),
                                    alpha = progress
                                )
                            } else null
                        },
                        layerBlock = {
                            scaleX = dampedDragAnimation.scaleX
                            scaleY = dampedDragAnimation.scaleY
                            val velocity = dampedDragAnimation.velocity / 10f
                            scaleX /= 1f - (velocity * 0.55f).fastCoerceIn(-0.14f, 0.14f)
                            scaleY *= 1f - (velocity * 0.18f).fastCoerceIn(-0.05f, 0.05f)
                        },
                        onDrawSurface = {
                            val slotPos = if (isLtr) dampedDragAnimation.value
                            else (count - 1f - dampedDragAnimation.value)
                            val sync = slotPos + panelOffset
                            val progress = dampedDragAnimation.pressProgress.coerceIn(0f, 1f)
                            val restAlpha = (1f - progress).coerceIn(0f, 1f)
                            if (sync.isFinite() && restAlpha > 0.001f) {
                                drawRect(
                                    color = if (!dark) Color.Black.copy(alpha = 0.06f)
                                    else Color.White.copy(alpha = 0.11f),
                                    alpha = restAlpha
                                )
                            }
                            if (progress <= 0.005f && accentTabsBackdrop.hasRecorded &&
                                accentTabsBackdrop.graphicsLayer.size.width > 0 &&
                                accentTabsBackdrop.graphicsLayer.size.height > 0
                            ) {
                                translate(left = -slotPos * tabWidth, top = 0f) {
                                    drawLayer(accentTabsBackdrop.graphicsLayer)
                                }
                            } else if (sync.isFinite() && progress > 0.005f && dark) {
                                // 仅深色模式保留极轻透光微提，浅色模式保持纯光学折射不叠白雾
                                drawRect(Color.White.copy(alpha = 0.03f * progress))
                            }
                        }
                    )
                    .height(innerHeight)
                    .fillMaxWidth(1f / count)
            )
        }
    }
}

@Composable
private fun RowScope.KyantLiquidTabCell(
    item: NavItem,
    selected: Boolean,
    isAccentLayer: Boolean,
    tint: Color,
    scaleProvider: () -> Float,
    onSemanticClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .then(
                if (!isAccentLayer) {
                    Modifier.semantics {
                        role = Role.Tab
                        this.selected = selected
                        contentDescription = item.label
                        onClick {
                            onSemanticClick()
                            true
                        }
                    }
                } else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.graphicsLayer {
                val s = scaleProvider()
                scaleX = s
                scaleY = s
            },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.5.dp)
        ) {
            if (item.skinIcon != null) {
                Image(
                    painterResource(item.skinIcon), null,
                    Modifier.size(20.dp).graphicsLayer {
                        scaleX = if (isAccentLayer) 1.18f else 1.08f
                        scaleY = scaleX
                        translationY = -1.5.dp.toPx()
                    },
                    alpha = if (isAccentLayer) 1f else .76f
                )
            } else EaseIcon(
                glyph = if (isAccentLayer) item.selectedIcon else item.icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = tint
            )
            EaseCompactText(
                text = item.label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    lineHeight = 11.sp,
                    fontWeight = if (isAccentLayer) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = tint,
                maxLines = 1
            )
        }
    }
}

/**
 * 供首页悬浮快捷胶囊 (`DualQuickActions.kt`) 复用的统一 Kyant0 液态玻璃底板。
 */
@Composable
internal fun DockGlassBackdrop(
    dark: Boolean,
    canSampleBlur: Boolean,
    backdrop: dev.chrisbanes.haze.HazeState?,
    blurRadius: Dp = LiquidGlassBarDefaults.BlurRadius
) {
    val tokens = LocalEaseTokens.current
    val rootBgSource = LocalRootBackdropLayer.current
    val pageLayerSource = LocalBottomGlassLayer.current
    val hasLayerBackdrop = canSampleBlur &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        (rootBgSource != null || pageLayerSource != null)
    val containerColor = if (dark) LiquidGlassBarDefaults.ContainerDark else LiquidGlassBarDefaults.ContainerLight

    if (hasLayerBackdrop) {
        val liveBackdrop = remember(rootBgSource, pageLayerSource, tokens.bgGradient) {
            LiveWindowLiquidBackdrop(
                rootBgSource = rootBgSource,
                pageLayerSource = pageLayerSource,
                fallbackGradient = tokens.bgGradient,
                canSampleLive = true
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .drawLiquidBackdrop(
                    backdrop = liveBackdrop,
                    shape = { CircleShape },
                    effects = {
                        vibrancy()
                        blur(blurRadius.toPx())
                        lens(9.dp.toPx(), 7.dp.toPx())
                    },
                    highlight = {
                        LiquidHighlight(
                            width = 0.55.dp,
                            alpha = if (dark) 0.24f else 0.42f,
                            color = Color.White.copy(alpha = if (dark) 0.30f else 0.48f),
                            blendMode = BlendMode.SrcOver,
                            falloff = 1.9f
                        )
                    },
                    shadow = null,
                    onDrawSurface = { drawRect(containerColor) }
                )
        )
    } else if (canSampleBlur && backdrop != null) {
        Box(
            Modifier
                .fillMaxSize()
                .hazeChild(
                    state = backdrop,
                    shape = CircleShape,
                    style = HazeStyle(
                        tint = Color.Transparent,
                        blurRadius = blurRadius,
                        noiseFactor = 0f
                    )
                )
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(containerColor, CircleShape)
                .border(
                    width = 0.65.dp,
                    brush = Brush.verticalGradient(
                        0f to Color.White.copy(alpha = if (dark) 0.26f else 0.48f),
                        1f to Color.White.copy(alpha = if (dark) 0.10f else 0.20f)
                    ),
                    shape = CircleShape
                )
        )
    } else {
        val fallbackColor = if (dark) Color(0xFF1F242E).copy(alpha = 0.56f) else Color(0xFFFAFAFA).copy(alpha = 0.62f)
        Box(
            Modifier
                .fillMaxSize()
                .background(fallbackColor, CircleShape)
                .border(
                    width = 0.65.dp,
                    brush = Brush.verticalGradient(
                        0f to Color.White.copy(alpha = if (dark) 0.24f else 0.52f),
                        1f to Color.White.copy(alpha = if (dark) 0.10f else 0.20f)
                    ),
                    shape = CircleShape
                )
        )
    }
}
