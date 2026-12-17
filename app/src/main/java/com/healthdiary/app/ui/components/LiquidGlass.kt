package com.healthdiary.app.ui.components

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.theme.LocalDarkTheme
import com.healthdiary.app.ui.theme.LocalGlassBlur
import com.healthdiary.app.ui.theme.LocalHazeState
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.haze
import dev.chrisbanes.haze.hazeChild

internal fun Modifier.glassBackdrop(state: HazeState) = haze(
    state, HazeStyle(tint = Color.Transparent, blurRadius = 0.dp, noiseFactor = 0f)
)

/**
 * 保存底层背景 / 页面的实时 [GraphicsLayer] 及其窗口坐标，
 * 供悬浮液态玻璃底栏采样真实背景像素并做模糊、饱和度提升与 AGSL 折射后处理。
 */
internal class BackdropLayerSource(val layer: GraphicsLayer) {
    var originInWindow by mutableStateOf(Offset.Zero)
    var size by mutableStateOf(Size.Zero)
    var coordinates by mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null)
    var hasRecorded by mutableStateOf(false)
}

internal fun Modifier.recordBackdropLayer(
    source: BackdropLayerSource?,
    enabled: Boolean
): Modifier = if (source == null || !enabled) {
    this
} else {
    this
        .onGloballyPositioned { coords ->
            if (coords.isAttached) {
                source.coordinates = coords
                source.originInWindow = coords.positionInWindow()
                source.size = Size(coords.size.width.toFloat(), coords.size.height.toFloat())
            }
        }
        .drawWithContent {
            val w = size.width
            val h = size.height
            if (w >= 1f && h >= 1f) {
                source.layer.record {
                    this@drawWithContent.drawContent()
                }
                if (!source.hasRecorded) {
                    source.hasRecorded = true
                }
                drawLayer(source.layer)
            } else {
                drawContent()
            }
        }
}

internal val LocalBottomGlassOverlap = staticCompositionLocalOf { 0.dp }
internal val LocalBottomGlassBackdrop = staticCompositionLocalOf<HazeState?> { null }
internal val LocalRootBackdropLayer = staticCompositionLocalOf<BackdropLayerSource?> { null }
internal val LocalBottomGlassLayer = staticCompositionLocalOf<BackdropLayerSource?> { null }

@Composable
internal fun GlassBottomLayout(
    modifier: Modifier = Modifier,
    showBar: Boolean = true,
    floatOverContent: Boolean = false,
    bar: @Composable () -> Unit,
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    val glassBlurEnabled = LocalGlassBlur.current
    val canSample = (showBar || floatOverContent) && glassBlurEnabled && view.isHardwareAccelerated
    val canCaptureLayer = showBar && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && glassBlurEnabled && view.isHardwareAccelerated
    val backdrop = remember { HazeState() }.takeIf { canSample }
    val pageGraphicsLayer = rememberGraphicsLayer()
    val pageLayerSource = remember(pageGraphicsLayer) { BackdropLayerSource(pageGraphicsLayer) }
    val pageBackdrop = if (backdrop != null) Modifier.glassBackdrop(backdrop) else Modifier
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    // Keep main-tab bottom overlap constant across subpage exit transitions so LazyListState
    // is never clamped backward when showBar flips to false while navigating away.
    val overlap = when {
        floatOverContent -> BottomTabHeight + BottomTabVerticalPadding * 2 + navBottom
        !showBar -> 0.dp
        canSample -> BottomTabHeight + BottomTabVerticalPadding
        else -> 0.dp
    }
    // 外层容器关闭裁剪，确保按压/拖拽时膨胀的水滴透镜可自然撑出底栏上下边界
    Layout(modifier = modifier.fillMaxSize(), content = {
        Box(pageBackdrop, propagateMinConstraints = true) {
            Box(Modifier.recordBackdropLayer(pageLayerSource, canCaptureLayer), propagateMinConstraints = true) {
                CompositionLocalProvider(LocalBottomGlassOverlap provides overlap) { content() }
            }
        }
        Box(Modifier.graphicsLayer { clip = false }) {
            if (showBar) {
                CompositionLocalProvider(
                    LocalBottomGlassBackdrop provides backdrop,
                    LocalBottomGlassLayer provides pageLayerSource.takeIf { canCaptureLayer }
                ) { bar() }
            }
        }
    }) { children, constraints ->
        val barPlaceable = children[1].measure(constraints.copy(minHeight = 0))
        val barTop = (constraints.maxHeight - barPlaceable.height).coerceAtLeast(0)
        val pageHeight = if (floatOverContent) constraints.maxHeight else
            (barTop + minOf(overlap.roundToPx(), barPlaceable.height)).coerceAtMost(constraints.maxHeight)
        val page = children[0].measure(constraints.copy(minHeight = pageHeight, maxHeight = pageHeight))
        layout(constraints.maxWidth, constraints.maxHeight) {
            page.placeRelative(0, 0)
            barPlaceable.placeRelative(0, barTop)
        }
    }
}

@Composable
internal fun LiquidGlassSurface(
    shape: Shape,
    modifier: Modifier = Modifier,
    backdrop: HazeState? = LocalHazeState.current,
    elevation: Dp = 8.dp,
    fillAlpha: Float = .38f,
    blurRadius: Dp = 5.dp,
    refraction: Dp = 11.dp,
    showRim: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val ink = MaterialTheme.colorScheme.onSurface
    Box(
        modifier.shadow(elevation, shape, clip = false, ambientColor = ink.copy(alpha = .18f),
            spotColor = ink.copy(alpha = .28f)).clip(shape),
        propagateMinConstraints = true
    ) {
        LiquidGlassMaterial(shape, backdrop, fillAlpha, blurRadius, refraction, showRim)
        content()
    }
}

/**
 * 全 App 统一的液态玻璃弹出菜单（圆角 22dp + 光学高光边框 + 半透磨砂材质）。
 * 用于币种切换、运动计时更多操作、餐次/模板/导出/学习等所有浮层菜单。
 */
@Composable
fun EaseGlassDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        shape = shape,
        containerColor = Color.Transparent,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        LiquidGlassSurface(
            shape = shape,
            modifier = modifier,
            elevation = 10.dp,
            fillAlpha = .62f,
            blurRadius = 12.dp,
            refraction = 9.dp,
            showRim = true
        ) {
            Column(Modifier.padding(vertical = 4.dp), content = content)
        }
    }
}

/** Keep the optical layer behind the controls, so it bends the scene and leaves the labels sharp. */
@Composable
private fun BoxScope.LiquidGlassMaterial(
    shape: Shape,
    backdrop: HazeState?,
    fillAlpha: Float,
    blurRadius: Dp,
    refraction: Dp,
    showRim: Boolean
) {
    val dark = LocalDarkTheme.current
    val tint = if (dark) Color(0xFF242424) else Color.White
    val sample = backdrop != null && LocalGlassBlur.current && LocalView.current.isHardwareAccelerated
    val lens = sample && refraction > 0.dp && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val density = LocalDensity.current
    var bounds by remember { mutableStateOf(IntSize.Zero) }
    val effect = remember(lens, bounds, density, refraction) {
        if (lens && bounds.width > 0 && bounds.height > 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            with(density) { glassLens(bounds, 24.dp.toPx(), 14.dp.toPx(), refraction.toPx()) }
        } else null
    }
    if (sample) {
        Box(Modifier.matchParentSize()
            .then(if (lens) Modifier.onSizeChanged { bounds = it } else Modifier)
            .graphicsLayer { renderEffect = effect }
            .hazeChild(backdrop, shape, HazeStyle(tint = Color.Transparent, blurRadius = blurRadius, noiseFactor = 0f)))
    }
    val fillBrush = if (showRim) {
        val opacity = when {
            !sample -> if (dark) .86f else (fillAlpha + .27f).coerceAtMost(.94f)
            dark -> fillAlpha.coerceAtLeast(.62f)
            else -> fillAlpha
        }
        Brush.verticalGradient(
            0f to tint.copy(alpha = (opacity + .23f).coerceAtMost(1f)),
            .28f to tint.copy(alpha = opacity),
            .76f to tint.copy(alpha = opacity * .75f),
            1f to tint.copy(alpha = (opacity + .12f).coerceAtMost(1f))
        )
    } else {
        // 轻透底座模式：保持克制淡雾质感，不叠加厚重白边或深色兜底
        val opacity = when {
            !sample -> if (dark) (fillAlpha + .18f).coerceAtMost(.52f) else (fillAlpha + .14f).coerceAtMost(.48f)
            dark -> fillAlpha.coerceAtLeast(.18f)
            else -> fillAlpha
        }
        Brush.verticalGradient(
            0f to tint.copy(alpha = (opacity + .05f).coerceAtMost(.60f)),
            .52f to tint.copy(alpha = opacity),
            1f to tint.copy(alpha = (opacity * .82f).coerceAtLeast(0f))
        )
    }
    Box(Modifier.matchParentSize().background(fillBrush, shape)
        .then(if (showRim) Modifier.liquidGlassRim(shape, dark) else Modifier))
}

internal fun Modifier.liquidGlassRim(shape: Shape, dark: Boolean): Modifier {
    val shadow = Color(0xFF353535).copy(alpha = if (dark) .30f else .16f)
    val white = Color.White
    val upper = white.copy(alpha = if (dark) .57f else .98f)
    val lower = Color.White.copy(alpha = if (dark) .46f else .87f)
    return border(2.6.dp, Brush.linearGradient(
        0f to upper.copy(alpha = if (dark) .30f else .58f),
        .28f to Color.Transparent,
        .62f to Color.Transparent,
        1f to lower.copy(alpha = if (dark) .28f else .42f)
    ), shape).border(.85.dp, Brush.linearGradient(
        0f to upper, .34f to shadow, .64f to shadow, 1f to lower
    ), shape)
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun glassLens(size: IntSize, radius: Float, bevel: Float, bend: Float) =
    android.graphics.RenderEffect.createRuntimeShaderEffect(
        RuntimeShader(
            """
            uniform shader backdrop;
            uniform float2 extent;
            uniform float radius;
            uniform float bevel;
            uniform float bend;
            half4 main(float2 position) {
                float2 center = extent * 0.5;
                float r = min(radius, min(center.x, center.y));
                float2 delta = position - center;
                float2 q = abs(delta) - center + r;
                float2 corner = max(q, float2(0.0));
                float d = length(corner) + min(max(q.x, q.y), 0.0) - r;
                float rim = 1.0 - smoothstep(0.0, bevel, -d);
                if (rim <= 0.0) return backdrop.eval(position);
                float2 axis = q.x > q.y ? float2(1.0, 0.0) : float2(0.0, 1.0);
                float2 normal = (length(corner) > 0.01 ? normalize(corner) : axis) * sign(delta);
                float2 sampleAt = position - normal * bend * rim * rim;
                float2 maximum = extent - float2(1.0);
                return backdrop.eval(clamp(sampleAt, float2(0.0), maximum));
            }
            """
                .trimIndent()
        ).apply {
            setFloatUniform("extent", size.width.toFloat(), size.height.toFloat())
            setFloatUniform("radius", radius)
            setFloatUniform("bevel", bevel)
            setFloatUniform("bend", bend)
        },
        "backdrop"
    ).asComposeRenderEffect()
