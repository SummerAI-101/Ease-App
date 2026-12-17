package com.healthdiary.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.theme.LocalCustomWallpaper
import com.healthdiary.app.ui.theme.LocalDarkTheme
import com.healthdiary.app.ui.theme.LocalEaseTokens
import com.healthdiary.app.ui.theme.LocalGlassBlur
import com.healthdiary.app.ui.theme.LocalHazeState
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.hazeChild
import kotlin.math.roundToInt

internal const val ScrollingDateItemKey = "date-strip"

/** True while rendering inside [ScrollingGlassHeader]'s heading slot so nested bars avoid doubling plates. */
internal val LocalInsideGlassHeader = staticCompositionLocalOf { false }

/** Top content clearance provided by an enclosing [ScrollingGlassHeader]. */
internal val LocalGlassHeaderTopInset = staticCompositionLocalOf { 0.dp }

@Composable
internal fun ScrollingGlassHeader(
    state: LazyListState,
    minimumHeight: Dp = 60.dp,
    heading: @Composable () -> Unit,
    content: @Composable (topInset: Dp) -> Unit
) {
    val density = LocalDensity.current
    val revealRange = with(density) { 84.dp.toPx() }
    val target by remember(state, revealRange) {
        derivedStateOf {
            if (state.firstVisibleItemIndex > 0) 1f
            else (state.firstVisibleItemScrollOffset / revealRange).coerceIn(0f, 1f)
        }
    }
    ScrollingGlassHeaderShell(
        targetStrength = target,
        minimumHeight = minimumHeight,
        heading = heading,
        content = content
    )
}

@Composable
internal fun ScrollingGlassHeader(
    scrollState: ScrollState,
    minimumHeight: Dp = 60.dp,
    heading: @Composable () -> Unit,
    content: @Composable (topInset: Dp) -> Unit
) {
    val density = LocalDensity.current
    val revealRange = with(density) { 84.dp.toPx() }
    val target by remember(scrollState, revealRange) {
        derivedStateOf {
            (scrollState.value / revealRange).coerceIn(0f, 1f)
        }
    }
    ScrollingGlassHeaderShell(
        targetStrength = target,
        minimumHeight = minimumHeight,
        heading = heading,
        content = content
    )
}

@Composable
internal fun ScrollingGlassHeader(
    gridState: LazyGridState,
    minimumHeight: Dp = 60.dp,
    heading: @Composable () -> Unit,
    content: @Composable (topInset: Dp) -> Unit
) {
    val density = LocalDensity.current
    val revealRange = with(density) { 84.dp.toPx() }
    val target by remember(gridState, revealRange) {
        derivedStateOf {
            if (gridState.firstVisibleItemIndex > 0) 1f
            else (gridState.firstVisibleItemScrollOffset / revealRange).coerceIn(0f, 1f)
        }
    }
    ScrollingGlassHeaderShell(
        targetStrength = target,
        minimumHeight = minimumHeight,
        heading = heading,
        content = content
    )
}

/**
 * 子页面统一「顶栏毛玻璃悬浮底座」容器（LazyGridState 版）。
 */
@Composable
internal fun SubPageGlassScroll(
    title: String,
    onBack: () -> Unit,
    gridState: LazyGridState = rememberLazyGridState(),
    actions: @Composable () -> Unit = {},
    content: @Composable (topInset: Dp) -> Unit
) {
    ScrollingGlassHeader(
        gridState = gridState,
        minimumHeight = 60.dp,
        heading = { SubTopBar(title, onBack = onBack, actions = actions) },
        content = content
    )
}

/**
 * 子页面统一「顶栏毛玻璃悬浮底座」容器（NestedScroll 版）：
 * 适用于内部包含多子页签、复杂嵌套或独立列表的页面，自动监听子级滚动驱动液态玻璃模糊与折射。
 */
@Composable
internal fun SubPageGlassNestedScroll(
    title: String,
    onBack: () -> Unit,
    actions: @Composable () -> Unit = {},
    resetKey: Any? = Unit,
    content: @Composable (topInset: Dp) -> Unit
) {
    val density = LocalDensity.current
    val revealRange = with(density) { 84.dp.toPx() }
    var scrollOffsetPx by remember(resetKey) { mutableFloatStateOf(0f) }
    val nestedConnection = remember(resetKey) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                scrollOffsetPx = (scrollOffsetPx - consumed.y).coerceAtLeast(0f)
                return Offset.Zero
            }
        }
    }
    val target = (scrollOffsetPx / revealRange).coerceIn(0f, 1f)
    ScrollingGlassHeaderShell(
        targetStrength = target,
        minimumHeight = 60.dp,
        heading = { SubTopBar(title, onBack = onBack, actions = actions) }
    ) { topInset ->
        Box(Modifier.fillMaxSize().nestedScroll(nestedConnection)) {
            content(topInset)
        }
    }
}

@Composable
internal fun navigationBarBottomInset(): Dp =
    WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

/**
 * 子页面统一「顶栏毛玻璃悬浮底座」容器（LazyListState 版），
 * 与首页 / 饮食 / 运动 / 个人空间完全一致：内容滚至顶栏后方时实时模糊透出。
 */
@Composable
internal fun SubPageGlassScroll(
    title: String,
    onBack: () -> Unit,
    listState: LazyListState = rememberLazyListState(),
    actions: @Composable () -> Unit = {},
    content: @Composable (topInset: Dp) -> Unit
) {
    ScrollingGlassHeader(
        state = listState,
        minimumHeight = 60.dp,
        heading = { SubTopBar(title, onBack = onBack, actions = actions) },
        content = content
    )
}

/**
 * 子页面统一「顶栏毛玻璃悬浮底座」容器（ScrollState 版），
 * 内容滚至顶栏后方时实时模糊透出，与首页四大主页面完全统一。
 */
@Composable
internal fun SubPageGlassScroll(
    title: String,
    onBack: () -> Unit,
    scrollState: ScrollState = rememberScrollState(),
    actions: @Composable () -> Unit = {},
    content: @Composable (topInset: Dp) -> Unit
) {
    ScrollingGlassHeader(
        scrollState = scrollState,
        minimumHeight = 60.dp,
        heading = { SubTopBar(title, onBack = onBack, actions = actions) },
        content = content
    )
}

@Composable
private fun ScrollingGlassHeaderShell(
    targetStrength: Float,
    minimumHeight: Dp,
    heading: @Composable () -> Unit,
    content: @Composable (topInset: Dp) -> Unit
) {
    val density = LocalDensity.current
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val canSample = LocalGlassBlur.current && LocalView.current.isHardwareAccelerated
    val backdrop = remember { HazeState() }.takeIf { canSample }
    var measuredHeight by rememberSaveable { mutableIntStateOf(0) }
    val estimatedHeight = statusBarTop + minimumHeight
    val topInset = if (measuredHeight > 0) with(density) { measuredHeight.toDp() } else estimatedHeight
    val progress = animateFloatAsState(
        targetStrength,
        if (rememberMotionEnabled()) spring(dampingRatio = 1f, stiffness = 200f) else snap(),
        label = "headerGlassBlur"
    )
    Box(Modifier.fillMaxSize().clipToBounds()) {
        Box(Modifier.fillMaxSize().then(if (backdrop != null) Modifier.glassBackdrop(backdrop) else Modifier)) {
            val contentTop = topInset + 8.dp
            CompositionLocalProvider(LocalGlassHeaderTopInset provides contentTop) {
                content(contentTop)
            }
        }
        Box(
            Modifier.fillMaxWidth().heightIn(min = estimatedHeight)
                .onSizeChanged { if (it.height > 0) measuredHeight = it.height }
                .pointerInput(Unit) {
                    // Shield links that have scrolled under the glass.
                    awaitPointerEventScope { while (true) awaitPointerEvent() }
                }
        ) {
            HeaderGlassPlate(Modifier.matchParentSize(), backdrop, progress)
            Box(Modifier.fillMaxWidth().padding(top = statusBarTop).heightIn(min = minimumHeight)) {
                CompositionLocalProvider(LocalInsideGlassHeader provides true) {
                    heading()
                }
            }
        }
    }
}

@Composable
private fun HeaderGlassPlate(modifier: Modifier, backdrop: HazeState?, progress: State<Float>) {
    val strength = progress.value.coerceIn(0f, 1f)
    if (strength <= 0.01f) return
    TopBarGlassPlate(
        modifier = modifier.graphicsLayer { alpha = strength },
        backdrop = backdrop,
        strength = strength
    )
}

/**
 * 全 App 统一的轻透薄雾顶部底座材质：
 * 未下滑时不显示；下滑后仅以极轻柔的薄雾羽化渐显，不做厚重液态玻璃底板，底边平滑化开无硬切线。
 */
@Composable
internal fun TopBarGlassPlate(
    modifier: Modifier = Modifier,
    backdrop: HazeState? = LocalHazeState.current,
    strength: Float = 0.45f
) {
    val clamped = strength.coerceIn(0f, 1f)
    if (clamped <= 0.01f) return
    val dark = LocalDarkTheme.current
    val tokens = LocalEaseTokens.current
    val hasCustomWallpaper = LocalCustomWallpaper.current != null
    val sample = backdrop != null && LocalGlassBlur.current && LocalView.current.isHardwareAccelerated
    val baseTint = when {
        hasCustomWallpaper -> if (dark) Color(0xFF141820) else Color.White
        else -> tokens.bgGradient.firstOrNull() ?: if (dark) Color(0xFF141820) else Color.White
    }
    val topAlpha = when {
        sample -> (if (dark) 0.24f else 0.20f) * (0.45f + 0.55f * clamped)
        else -> (if (dark) 0.36f else 0.32f) * (0.45f + 0.55f * clamped)
    }
    val midAlpha = topAlpha * 0.62f
    val softBlur = (1.5f + clamped * 3.5f).roundToInt().dp

    Box(
        modifier = modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to Color.Black,
                        0.72f to Color.Black,
                        1f to Color.Transparent
                    ),
                    blendMode = BlendMode.DstIn
                )
            }
    ) {
        if (sample) {
            Box(
                Modifier
                    .matchParentSize()
                    .hazeChild(
                        state = backdrop,
                        shape = RectangleShape,
                        style = HazeStyle(
                            tint = Color.Transparent,
                            blurRadius = softBlur,
                            noiseFactor = 0f
                        )
                    )
            )
        }
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0f to baseTint.copy(alpha = topAlpha),
                        0.58f to baseTint.copy(alpha = midAlpha),
                        0.88f to baseTint.copy(alpha = topAlpha * 0.20f),
                        1f to Color.Transparent
                    )
                )
        )
    }
}

/**
 * 未滚动页面默认不铺顶部底座，保持清爽通透；仅在明确传入 strength > 0 时按需显示轻透玻璃。
 */
@Composable
internal fun TopBarGlassContainer(
    modifier: Modifier = Modifier,
    strength: Float = 0f,
    content: @Composable () -> Unit
) {
    if (LocalInsideGlassHeader.current || strength <= 0.01f) {
        content()
        return
    }
    val density = LocalDensity.current
    val statusBarTopPx = with(density) {
        WindowInsets.statusBars.asPaddingValues().calculateTopPadding().roundToPx()
    }
    var measuredRootTopPx by remember { mutableIntStateOf(-1) }
    val bleedTopPx = if (measuredRootTopPx >= 0) {
        minOf(statusBarTopPx, measuredRootTopPx)
    } else {
        statusBarTopPx
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                measuredRootTopPx = coords.positionInRoot().y.roundToInt().coerceAtLeast(0)
            }
    ) {
        TopBarGlassPlate(
            modifier = Modifier
                .matchParentSize()
                .layout { measurable, constraints ->
                    val expandedHeight = (constraints.maxHeight + bleedTopPx).coerceAtLeast(0)
                    val placeable = measurable.measure(
                        constraints.copy(minHeight = expandedHeight, maxHeight = expandedHeight)
                    )
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeable.placeRelative(0, -bleedTopPx)
                    }
                },
            backdrop = LocalHazeState.current,
            strength = strength
        )
        content()
    }
}
