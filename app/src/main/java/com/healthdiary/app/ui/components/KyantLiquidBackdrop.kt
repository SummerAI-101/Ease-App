/*
 * Adapted from Kyant0/AndroidLiquidGlass (https://github.com/Kyant0/AndroidLiquidGlass)
 * Copyright 2025 Kyant
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */

package com.healthdiary.app.ui.components

import android.graphics.BlurMaskFilter
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.os.SystemClock
import androidx.annotation.FloatRange
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.foundation.MutatorMutex
import androidx.compose.foundation.shape.AbsoluteRoundedCornerShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ColorMatrixColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.DefaultCameraDistance
import androidx.compose.ui.graphics.DefaultShadowColor
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asAndroidColorFilter
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.DrawTransform
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.CompositingStrategy as LayerCompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceAtLeast
import androidx.compose.ui.util.fastCoerceAtMost
import androidx.compose.ui.util.fastCoerceIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

// =================================================================================================
// 1. Capabilities & AGSL Shaders (Kyant0/AndroidLiquidGlass SDF + 7-band chromatic dispersion)
//    All uniforms use plain float/float2/float4 (never float[] or layout(color)) for 100% ROM safety.
// =================================================================================================

internal fun isLiquidRenderEffectSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
internal fun isLiquidRuntimeShaderSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

private const val KYANT_ROUNDED_RECT_SDF = """
float radiusAt(float2 centeredCoord, float4 radii) {
    if (centeredCoord.x >= 0.0) {
        if (centeredCoord.y <= 0.0) return radii.y;
        else return radii.z;
    } else {
        if (centeredCoord.y <= 0.0) return radii.x;
        else return radii.w;
    }
}

float sdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    float outside = length(max(cornerCoord, float2(0.0))) - radius;
    float inside = min(max(cornerCoord.x, cornerCoord.y), 0.0);
    return outside + inside;
}

float2 gradSdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    float2 s = float2(coord.x >= 0.0 ? 1.0 : -1.0, coord.y >= 0.0 ? 1.0 : -1.0);
    if (cornerCoord.x >= 0.0 || cornerCoord.y >= 0.0) {
        float2 mc = max(cornerCoord, float2(0.0));
        float len = length(mc);
        float2 dir = len > 0.0001 ? (mc / len) : float2(0.7071, 0.7071);
        return s * dir;
    } else {
        float gradX = step(cornerCoord.y, cornerCoord.x);
        return s * float2(gradX, 1.0 - gradX);
    }
}
"""

private const val KYANT_REFRACTION_SHADER = """
uniform shader content;

uniform float2 size;
uniform float2 offset;
uniform float4 cornerRadii;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float depthEffect;

$KYANT_ROUNDED_RECT_SDF

float circleMap(float x) {
    float cx = clamp(x, 0.0, 1.0);
    return 1.0 - sqrt(max(0.0, 1.0 - cx * cx));
}

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centeredCoord = (coord + offset) - halfSize;
    float radius = radiusAt(centeredCoord, cornerRadii);

    float sd = sdRoundedRect(centeredCoord, halfSize, radius);
    if (-sd >= refractionHeight) {
        return content.eval(coord);
    }
    sd = min(sd, 0.0);

    float d = circleMap(1.0 - -sd / max(refractionHeight, 0.001)) * refractionAmount;
    float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float cLen = length(centeredCoord);
    float2 cNorm = cLen > 0.0001 ? (centeredCoord / cLen) : float2(0.0);
    float2 rawGrad = gradSdRoundedRect(centeredCoord, halfSize, gradRadius) + depthEffect * cNorm;
    float gLen = length(rawGrad);
    float2 grad = gLen > 0.0001 ? (rawGrad / gLen) : float2(0.0);

    float2 refractedCoord = coord + d * grad;
    return content.eval(refractedCoord);
}
"""

private const val KYANT_REFRACTION_DISPERSION_SHADER = """
uniform shader content;

uniform float2 size;
uniform float2 offset;
uniform float4 cornerRadii;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float depthEffect;
uniform float chromaticAberration;

$KYANT_ROUNDED_RECT_SDF

float circleMap(float x) {
    float cx = clamp(x, 0.0, 1.0);
    return 1.0 - sqrt(max(0.0, 1.0 - cx * cx));
}

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centeredCoord = (coord + offset) - halfSize;
    float radius = radiusAt(centeredCoord, cornerRadii);

    float sd = sdRoundedRect(centeredCoord, halfSize, radius);
    if (-sd >= refractionHeight) {
        return content.eval(coord);
    }
    sd = min(sd, 0.0);

    float d = circleMap(1.0 - -sd / max(refractionHeight, 0.001)) * refractionAmount;
    float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float cLen = length(centeredCoord);
    float2 cNorm = cLen > 0.0001 ? (centeredCoord / cLen) : float2(0.0);
    float2 rawGrad = gradSdRoundedRect(centeredCoord, halfSize, gradRadius) + depthEffect * cNorm;
    float gLen = length(rawGrad);
    float2 grad = gLen > 0.0001 ? (rawGrad / gLen) : float2(0.0);

    float2 refractedCoord = coord + d * grad;
    float denom = max(halfSize.x * halfSize.y, 1.0);
    float dispersionIntensity = chromaticAberration * ((centeredCoord.x * centeredCoord.y) / denom);
    float2 dispersedCoord = d * grad * dispersionIntensity;

    half4 color = half4(0.0);

    half4 red = content.eval(refractedCoord + dispersedCoord);
    color.r += red.r / 3.5;
    color.a += red.a / 7.0;

    half4 orange = content.eval(refractedCoord + dispersedCoord * (2.0 / 3.0));
    color.r += orange.r / 3.5;
    color.g += orange.g / 7.0;
    color.a += orange.a / 7.0;

    half4 yellow = content.eval(refractedCoord + dispersedCoord * (1.0 / 3.0));
    color.r += yellow.r / 3.5;
    color.g += yellow.g / 3.5;
    color.a += yellow.a / 7.0;

    half4 green = content.eval(refractedCoord);
    color.g += green.g / 3.5;
    color.a += green.a / 7.0;

    half4 cyan = content.eval(refractedCoord - dispersedCoord * (1.0 / 3.0));
    color.g += cyan.g / 3.5;
    color.b += cyan.b / 3.0;
    color.a += cyan.a / 7.0;

    half4 blue = content.eval(refractedCoord - dispersedCoord * (2.0 / 3.0));
    color.b += blue.b / 3.0;
    color.a += blue.a / 7.0;

    half4 purple = content.eval(refractedCoord - dispersedCoord);
    color.r += purple.r / 7.0;
    color.b += purple.b / 3.0;
    color.a += purple.a / 7.0;

    // Keep premultiplied alpha invariant valid when sampling transparent icon layers
    color.rgb = min(color.rgb, half3(color.a));
    return color;
}
"""

private const val KYANT_DEFAULT_HIGHLIGHT_SHADER = """
uniform float2 size;
uniform float4 cornerRadii;
uniform float4 color;
uniform float angle;
uniform float falloff;

$KYANT_ROUNDED_RECT_SDF

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centeredCoord = coord - halfSize;
    float radius = radiusAt(centeredCoord, cornerRadii);

    float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float2 grad = gradSdRoundedRect(centeredCoord, halfSize, gradRadius);
    float2 normal = float2(cos(angle), sin(angle));
    float d = dot(grad, normal);
    float intensity = pow(max(abs(d), 0.0001), falloff);
    return half4(color * intensity);
}
"""

private const val KYANT_INTERACTIVE_HIGHLIGHT_SHADER = """
uniform float2 size;
uniform float4 color;
uniform float radius;
uniform float2 position;

half4 main(float2 coord) {
    float dist = distance(coord, position);
    float intensity = smoothstep(radius, radius * 0.5, dist);
    return half4(color * intensity);
}
"""

// =================================================================================================
// 2. Backdrop Core (LiquidBackdrop, CapturedLayerBackdrop, CombinedBackdrop, LiveWindowBackdrop)
// =================================================================================================

@Immutable
internal interface LiquidBackdrop {
    val isCoordinatesDependent: Boolean

    fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?
    )
}

@Composable
internal fun rememberCapturedLayerBackdrop(
    graphicsLayer: GraphicsLayer = rememberGraphicsLayer()
): CapturedLayerBackdrop = remember(graphicsLayer) {
    CapturedLayerBackdrop(graphicsLayer)
}

@Stable
internal class CapturedLayerBackdrop(
    val graphicsLayer: GraphicsLayer
) : LiquidBackdrop {
    override val isCoordinatesDependent: Boolean = true
    internal var layerCoordinates: LayoutCoordinates? by mutableStateOf(null)
    internal var originInWindow: Offset by mutableStateOf(Offset.Zero)
    internal var hasRecorded: Boolean by mutableStateOf(false)
    private var inverseLayerScope: KyantInverseLayerScope? = null

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?
    ) {
        if (!hasRecorded) return
        val targetCoords = coordinates ?: return
        if (!targetCoords.isAttached) return
        if (graphicsLayer.size.width <= 0 || graphicsLayer.size.height <= 0) return

        val componentSize = Size(targetCoords.size.width.toFloat(), targetCoords.size.height.toFloat())
        withTransform({
            if (layerBlock != null) {
                with(obtainInverseLayerScope()) { inverseTransform(density, componentSize, layerBlock) }
            }
            val sourceCoords = layerCoordinates
            val offset = if (sourceCoords != null && sourceCoords.isAttached) {
                try {
                    sourceCoords.localPositionOf(targetCoords)
                } catch (_: Exception) {
                    targetCoords.positionInWindow() - originInWindow
                }
            } else {
                targetCoords.positionInWindow() - originInWindow
            }
            translate(-offset.x, -offset.y)
        }) {
            drawLayer(graphicsLayer)
        }
    }

    private fun obtainInverseLayerScope(): KyantInverseLayerScope {
        return inverseLayerScope?.apply { reset() }
            ?: KyantInverseLayerScope().also { inverseLayerScope = it }
    }
}

/**
 * Records a pure Compose subtree (with no nested layer recording inside) into [backdrop],
 * without drawing it visibly on screen (for Layer 2 accent-colored icons).
 */
internal fun Modifier.captureInvisibleLayer(
    backdrop: CapturedLayerBackdrop,
    invalidationTick: () -> Float = { 0f }
): Modifier =
    this
        .onGloballyPositioned { coords ->
            if (coords.isAttached) {
                backdrop.layerCoordinates = coords
                backdrop.originInWindow = coords.positionInWindow()
            }
        }
        .drawWithContent {
            val tick = invalidationTick()
            val w = size.width
            val h = size.height
            if (tick.isFinite() && w >= 1f && h >= 1f) {
                backdrop.graphicsLayer.record {
                    this@drawWithContent.drawContent()
                }
                if (!backdrop.hasRecorded) {
                    backdrop.hasRecorded = true
                }
            }
        }

@Composable
internal fun rememberCombinedLiquidBackdrop(
    backdrop1: LiquidBackdrop,
    backdrop2: LiquidBackdrop
): LiquidBackdrop = remember(backdrop1, backdrop2) {
    Combined2LiquidBackdrops(backdrop1, backdrop2)
}

@Immutable
private class Combined2LiquidBackdrops(
    val backdrop1: LiquidBackdrop,
    val backdrop2: LiquidBackdrop
) : LiquidBackdrop {
    override val isCoordinatesDependent: Boolean =
        backdrop1.isCoordinatesDependent || backdrop2.isCoordinatesDependent

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?
    ) {
        with(backdrop1) { drawBackdrop(density, coordinates, layerBlock) }
        with(backdrop2) { drawBackdrop(density, coordinates, layerBlock) }
    }
}

/**
 * Bridges HealthDiary's captured root background + NavHost page layers into Kyant0's [LiquidBackdrop],
 * applying [KyantInverseLayerScope] so scaled glass components sample exact screen-locked pixels.
 */
@Stable
internal class LiveWindowLiquidBackdrop(
    val rootBgSource: BackdropLayerSource?,
    val pageLayerSource: BackdropLayerSource?,
    val fallbackGradient: List<Color>,
    val canSampleLive: Boolean
) : LiquidBackdrop {
    override val isCoordinatesDependent: Boolean = true
    private var inverseLayerScope: KyantInverseLayerScope? = null

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?
    ) {
        if (fallbackGradient.size >= 2) {
            drawRect(Brush.verticalGradient(fallbackGradient))
        } else if (fallbackGradient.size == 1) {
            drawRect(fallbackGradient[0])
        }

        if (!canSampleLive) return
        val targetCoords = coordinates ?: return
        if (!targetCoords.isAttached) return

        drawSource(rootBgSource, targetCoords, density, layerBlock)
        drawSource(pageLayerSource, targetCoords, density, layerBlock)
    }

    private fun DrawScope.drawSource(
        source: BackdropLayerSource?,
        targetCoords: LayoutCoordinates,
        density: Density,
        layerBlock: (GraphicsLayerScope.() -> Unit)?
    ) {
        if (source == null || !source.hasRecorded) return
        if (source.layer.size.width <= 0 || source.layer.size.height <= 0) return

        val componentSize = Size(targetCoords.size.width.toFloat(), targetCoords.size.height.toFloat())
        withTransform({
            if (layerBlock != null) {
                with(obtainInverseLayerScope()) { inverseTransform(density, componentSize, layerBlock) }
            }
            val srcCoords = source.coordinates
            val offset = if (srcCoords != null && srcCoords.isAttached) {
                try {
                    srcCoords.localPositionOf(targetCoords)
                } catch (_: Exception) {
                    targetCoords.positionInWindow() - source.originInWindow
                }
            } else {
                targetCoords.positionInWindow() - source.originInWindow
            }
            translate(-offset.x, -offset.y)
        }) {
            drawLayer(source.layer)
        }
    }

    private fun obtainInverseLayerScope(): KyantInverseLayerScope {
        return inverseLayerScope?.apply { reset() }
            ?: KyantInverseLayerScope().also { inverseLayerScope = it }
    }
}

// =================================================================================================
// 3. InverseLayerScope (exact Kyant0 port)
// =================================================================================================

private class KyantInverseLayerScope : GraphicsLayerScope {
    override var size: Size = Size.Unspecified
    override var density: Float = 1f
    override var fontScale: Float = 1f

    override var scaleX: Float = 1f
    override var scaleY: Float = 1f
    override var alpha: Float = 1f
    override var translationX: Float = 0f
    override var translationY: Float = 0f
    override var shadowElevation: Float = 0f
    override var ambientShadowColor: Color = DefaultShadowColor
    override var spotShadowColor: Color = DefaultShadowColor
    override var rotationX: Float = 0f
    override var rotationY: Float = 0f
    override var rotationZ: Float = 0f
    override var cameraDistance: Float = DefaultCameraDistance
    override var transformOrigin: TransformOrigin = TransformOrigin.Center
    override var shape: Shape = RectangleShape
    override var clip: Boolean = false
    override var renderEffect: RenderEffect? = null
    override var compositingStrategy: CompositingStrategy = CompositingStrategy.Auto

    private var matrix: Matrix? = null

    fun DrawTransform.inverseTransform(
        density: Density,
        componentSize: Size,
        layerBlock: GraphicsLayerScope.() -> Unit
    ) {
        this@KyantInverseLayerScope.size = componentSize
        this@KyantInverseLayerScope.density = density.density
        this@KyantInverseLayerScope.fontScale = density.fontScale

        layerBlock()

        if (rotationZ == 0f) {
            if (scaleX.isFinite() && scaleY.isFinite() && abs(scaleX) > 0.001f && abs(scaleY) > 0.001f) {
                scale(1f / scaleX, 1f / scaleY, Offset.Zero)
            }
            return
        }

        val m = matrix ?: Matrix().also { matrix = it }
        if (m.values.size < 16) return
        val rz = rotationZ * (PI / 180.0)
        val rsz = sin(rz).toFloat()
        val rcz = cos(rz).toFloat()
        val a00 = rcz * scaleX
        val a01 = rsz * scaleY
        val a10 = -rsz * scaleX
        val a11 = rcz * scaleY
        val det = a00 * a11 - a01 * a10
        if (!det.isFinite() || abs(det) < 0.0001f) return
        val invDet = 1f / det
        m[0, 0] = a11 * invDet
        m[0, 1] = -a01 * invDet
        m[1, 0] = -a10 * invDet
        m[1, 1] = a00 * invDet
        transform(m)
    }

    fun reset() {
        size = Size.Unspecified
        density = 1f
        fontScale = 1f
        scaleX = 1f
        scaleY = 1f
        alpha = 1f
        translationX = 0f
        translationY = 0f
        shadowElevation = 0f
        ambientShadowColor = DefaultShadowColor
        spotShadowColor = DefaultShadowColor
        rotationX = 0f
        rotationY = 0f
        rotationZ = 0f
        cameraDistance = DefaultCameraDistance
        transformOrigin = TransformOrigin.Center
        shape = RectangleShape
        clip = false
        renderEffect = null
        compositingStrategy = CompositingStrategy.Auto
        matrix = null
    }
}

// =================================================================================================
// 4. Effects Scope: vibrancy(), blur(), lens() (API 31+ blur/vibrancy, API 33+ AGSL refraction)
//    Strictly guarded against Size.Unspecified / NaN / ROM shader quirks.
// =================================================================================================

internal interface LiquidBackdropEffectScope : Density {
    val size: Size
    val layoutDirection: LayoutDirection
    val shape: Shape
    var padding: Float
    var renderEffect: RenderEffect?

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun obtainRuntimeShader(key: String, source: String): RuntimeShader?
}

private class RuntimeShaderPool {
    private val map = mutableMapOf<String, RuntimeShader?>()

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun obtain(key: String, source: String): RuntimeShader? {
        if (map.containsKey(key)) return map[key]
        val compiled = runCatching { RuntimeShader(source) }.getOrNull()
        map[key] = compiled
        return compiled
    }

    fun clear() {
        map.clear()
    }
}

private abstract class LiquidBackdropEffectScopeImpl : LiquidBackdropEffectScope {
    override var density: Float = 1f
    override var fontScale: Float = 1f
    override var size: Size = Size.Unspecified
    override var layoutDirection: LayoutDirection = LayoutDirection.Ltr
    override var padding: Float = 0f
    override var renderEffect: RenderEffect? = null

    private val shaderPool = RuntimeShaderPool()

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    override fun obtainRuntimeShader(key: String, source: String): RuntimeShader? =
        shaderPool.obtain(key, source)

    fun hasValidSize(): Boolean =
        size.isSpecified && size.width.isFinite() && size.height.isFinite() && size.width > 1f && size.height > 1f

    fun update(scope: DrawScope): Boolean {
        val changed = scope.density != density ||
            scope.fontScale != fontScale ||
            scope.size != size ||
            scope.layoutDirection != layoutDirection
        if (changed) {
            density = scope.density
            fontScale = scope.fontScale
            size = scope.size
            layoutDirection = scope.layoutDirection
        }
        return changed
    }

    fun apply(effects: LiquidBackdropEffectScope.() -> Unit) {
        padding = 0f
        renderEffect = null
        if (!hasValidSize()) return
        runCatching { effects() }.onFailure {
            padding = 0f
            renderEffect = null
        }
    }

    fun reset() {
        density = 1f
        fontScale = 1f
        size = Size.Unspecified
        layoutDirection = LayoutDirection.Ltr
        padding = 0f
        renderEffect = null
        shaderPool.clear()
    }
}

private val KyantVibrantColorFilter = buildColorControlsFilter(saturation = 1.5f)

private fun buildColorControlsFilter(
    brightness: Float = 0f,
    contrast: Float = 1f,
    saturation: Float = 1f
): ColorFilter {
    val invSat = 1f - saturation
    val r = 0.213f * invSat
    val g = 0.715f * invSat
    val b = 0.072f * invSat
    val c = contrast
    val t = (0.5f - c * 0.5f + brightness) * 255f
    val s = saturation
    val cr = c * r
    val cg = c * g
    val cb = c * b
    val cs = c * s
    val matrix = ColorMatrix(
        floatArrayOf(
            cr + cs, cg, cb, 0f, t,
            cr, cg + cs, cb, 0f, t,
            cr, cg, cb + cs, 0f, t,
            0f, 0f, 0f, 1f, 0f
        )
    )
    return ColorMatrixColorFilter(matrix)
}

internal fun LiquidBackdropEffectScope.vibrancy() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    val prev = renderEffect
    renderEffect = runCatching {
        if (prev != null) {
            android.graphics.RenderEffect.createColorFilterEffect(
                KyantVibrantColorFilter.asAndroidColorFilter(),
                prev.asAndroidRenderEffect()
            ).asComposeRenderEffect()
        } else {
            android.graphics.RenderEffect.createColorFilterEffect(
                KyantVibrantColorFilter.asAndroidColorFilter()
            ).asComposeRenderEffect()
        }
    }.getOrDefault(prev)
}

internal fun LiquidBackdropEffectScope.blur(
    @FloatRange(from = 0.0) radius: Float,
    tileMode: Shader.TileMode = Shader.TileMode.CLAMP
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    if (!radius.isFinite() || radius <= 0.05f) return
    val prev = renderEffect
    if (tileMode != Shader.TileMode.CLAMP || prev != null) {
        if (radius > padding) {
            padding = radius
        }
    }
    renderEffect = runCatching {
        if (prev != null) {
            android.graphics.RenderEffect.createBlurEffect(
                radius,
                radius,
                prev.asAndroidRenderEffect(),
                tileMode
            ).asComposeRenderEffect()
        } else {
            android.graphics.RenderEffect.createBlurEffect(
                radius,
                radius,
                tileMode
            ).asComposeRenderEffect()
        }
    }.getOrDefault(prev)
}

internal fun LiquidBackdropEffectScope.lens(
    @FloatRange(from = 0.0) refractionHeight: Float,
    @FloatRange(from = 0.0) refractionAmount: Float,
    depthEffect: Boolean = false,
    chromaticAberration: Boolean = false,
    dispersionStrength: Float = 1f
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    if (!refractionHeight.isFinite() || !refractionAmount.isFinite()) return
    if (refractionHeight <= 0.05f || refractionAmount <= 0.05f) return
    if (!size.isSpecified || !size.width.isFinite() || !size.height.isFinite()) return
    if (size.width <= 1f || size.height <= 1f) return

    if (padding > 0f) {
        padding = (padding - refractionHeight).fastCoerceAtLeast(0f)
    }

    val useDispersion = chromaticAberration && dispersionStrength > 0.01f
    val shader = if (!useDispersion) {
        obtainRuntimeShader("Refraction", KYANT_REFRACTION_SHADER)
    } else {
        obtainRuntimeShader("RefractionWithDispersion", KYANT_REFRACTION_DISPERSION_SHADER)
    } ?: return

    val radii = resolveCornerRadii(shape, size, layoutDirection, this)
    val prev = renderEffect
    renderEffect = runCatching {
        shader.setFloatUniform("size", size.width, size.height)
        shader.setFloatUniform("offset", -padding, -padding)
        shader.setFloatUniform("cornerRadii", radii[0], radii[1], radii[2], radii[3])
        shader.setFloatUniform("refractionHeight", refractionHeight)
        shader.setFloatUniform("refractionAmount", -refractionAmount)
        shader.setFloatUniform("depthEffect", if (depthEffect) 1f else 0f)
        if (useDispersion) {
            shader.setFloatUniform("chromaticAberration", dispersionStrength)
        }
        val lensAndroid = android.graphics.RenderEffect.createRuntimeShaderEffect(shader, "content")
        if (prev != null) {
            android.graphics.RenderEffect.createChainEffect(
                lensAndroid,
                prev.asAndroidRenderEffect()
            ).asComposeRenderEffect()
        } else {
            lensAndroid.asComposeRenderEffect()
        }
    }.getOrDefault(prev)
}

private fun resolveCornerRadii(
    shape: Shape,
    size: Size,
    layoutDirection: LayoutDirection,
    density: Density
): FloatArray {
    if (!size.isSpecified || !size.width.isFinite() || !size.height.isFinite()) {
        return FloatArray(4) { 0f }
    }
    val maxRadius = (size.minDimension / 2f).coerceAtLeast(0f)
    return when (shape) {
        is AbsoluteRoundedCornerShape -> floatArrayOf(
            shape.topStart.toPx(size, density).fastCoerceIn(0f, maxRadius),
            shape.topEnd.toPx(size, density).fastCoerceIn(0f, maxRadius),
            shape.bottomEnd.toPx(size, density).fastCoerceIn(0f, maxRadius),
            shape.bottomStart.toPx(size, density).fastCoerceIn(0f, maxRadius)
        )
        is CornerBasedShape -> {
            val isLtr = layoutDirection == LayoutDirection.Ltr
            val tl = (if (isLtr) shape.topStart else shape.topEnd).toPx(size, density)
            val tr = (if (isLtr) shape.topEnd else shape.topStart).toPx(size, density)
            val br = (if (isLtr) shape.bottomEnd else shape.bottomStart).toPx(size, density)
            val bl = (if (isLtr) shape.bottomStart else shape.bottomEnd).toPx(size, density)
            floatArrayOf(
                tl.fastCoerceIn(0f, maxRadius),
                tr.fastCoerceIn(0f, maxRadius),
                br.fastCoerceIn(0f, maxRadius),
                bl.fastCoerceIn(0f, maxRadius)
            )
        }
        else -> FloatArray(4) { maxRadius }
    }
}

// =================================================================================================
// 5. Highlight, Shadow & InnerShadow (Kyant0 visuals, cached for 120fps+, fully guarded)
// =================================================================================================

@Immutable
internal data class LiquidHighlight(
    val width: Dp = 0.5.dp,
    val blurRadius: Dp = width / 2f,
    @FloatRange(from = 0.0, to = 1.0) val alpha: Float = 1f,
    val color: Color = Color.White.copy(alpha = 0.5f),
    val blendMode: BlendMode = BlendMode.Plus,
    val angle: Float = 45f,
    val falloff: Float = 1f
) {
    companion object {
        @Stable
        val Default = LiquidHighlight()
    }
}

@Immutable
internal data class LiquidShadow(
    val radius: Dp = 24.dp,
    val offset: DpOffset = DpOffset(0.dp, radius / 6f),
    val color: Color = Color.Black.copy(alpha = 0.1f),
    @FloatRange(from = 0.0, to = 1.0) val alpha: Float = 1f,
    val blendMode: BlendMode = DrawScope.DefaultBlendMode
) {
    companion object {
        @Stable
        val Default = LiquidShadow()
    }
}

@Immutable
internal data class LiquidInnerShadow(
    val radius: Dp = 24.dp,
    val offset: DpOffset = DpOffset(0.dp, radius),
    val color: Color = Color.Black.copy(alpha = 0.15f),
    @FloatRange(from = 0.0, to = 1.0) val alpha: Float = 1f,
    val blendMode: BlendMode = DrawScope.DefaultBlendMode
)

private class ShapeHolder(val shapeBlock: () -> Shape) {
    val shape: Shape get() = shapeBlock()
}

private fun Canvas.clipOutlineCompat(outline: Outline, pathBuffer: Path?) {
    when (outline) {
        is Outline.Rectangle -> clipRect(outline.rect)
        is Outline.Rounded -> {
            val p = (pathBuffer ?: Path()).apply {
                rewind()
                addRoundRect(outline.roundRect)
            }
            clipPath(p)
        }
        is Outline.Generic -> clipPath(outline.path)
    }
}

private fun Paint.setBlurRadiusSafe(radius: Float) {
    asFrameworkPaint().maskFilter =
        if (radius.isFinite() && radius > 0.05f) BlurMaskFilter(radius, BlurMaskFilter.Blur.NORMAL)
        else null
}

private val ClearMaskPaint = Paint().apply {
    blendMode = BlendMode.Clear
}

private class HighlightElement(
    val shapeHolder: ShapeHolder,
    val highlight: () -> LiquidHighlight?
) : ModifierNodeElement<HighlightNode>() {
    override fun create(): HighlightNode = HighlightNode(shapeHolder, highlight)
    override fun update(node: HighlightNode) {
        node.shapeHolder = shapeHolder
        node.highlight = highlight
        node.invalidateDraw()
    }
    override fun InspectorInfo.inspectableProperties() { name = "liquidHighlight" }
    override fun equals(other: Any?): Boolean =
        this === other || (other is HighlightElement && shapeHolder == other.shapeHolder && highlight == other.highlight)
    override fun hashCode(): Int = 31 * shapeHolder.hashCode() + highlight.hashCode()
}

private class HighlightNode(
    var shapeHolder: ShapeHolder,
    var highlight: () -> LiquidHighlight?
) : DrawModifierNode, Modifier.Node() {

    private var highlightLayer: GraphicsLayer? = null
    private val paint = Paint().apply { style = PaintingStyle.Stroke }
    private var clipPath: Path? = null
    private val shaderPool = RuntimeShaderPool()
    private var cachedSize: Size = Size.Unspecified
    private var cachedKey: Int = 0

    override fun ContentDrawScope.draw() {
        drawContent()
        val hl = highlight()
        if (hl == null || hl.width.value <= 0f || hl.alpha <= 0.001f) return
        val layer = highlightLayer ?: return
        if (!size.width.isFinite() || !size.height.isFinite() || size.width <= 1f || size.height <= 1f) return

        val key = 31 * (31 * (31 * hl.color.hashCode() + hl.width.hashCode()) + hl.angle.hashCode()) + hl.falloff.hashCode()
        if (cachedSize != size || cachedKey != key) {
            cachedSize = size
            cachedKey = key
            val safeSize = IntSize(ceil(size.width).toInt() + 2, ceil(size.height).toInt() + 2)
            val shape = shapeHolder.shape
            val outline = shape.createOutline(size, layoutDirection, this)
            val path = if (outline is Outline.Rounded) {
                clipPath ?: Path().also { clipPath = it }
            } else null

            paint.color = hl.color
            paint.strokeWidth = ceil(hl.width.toPx().fastCoerceAtMost(size.minDimension / 2f)) * 2f
            paint.setBlurRadiusSafe(hl.blurRadius.toPx())
            paint.asFrameworkPaint().shader = null

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val shader = shaderPool.obtain("DefaultHighlight", KYANT_DEFAULT_HIGHLIGHT_SHADER)
                if (shader != null) {
                    val radii = resolveCornerRadii(shape, size, layoutDirection, this@draw)
                    runCatching {
                        val a = hl.color.alpha
                        shader.setFloatUniform("size", size.width, size.height)
                        shader.setFloatUniform("cornerRadii", radii[0], radii[1], radii[2], radii[3])
                        shader.setFloatUniform("color", hl.color.red * a, hl.color.green * a, hl.color.blue * a, a)
                        shader.setFloatUniform("angle", hl.angle * (PI / 180.0).toFloat())
                        shader.setFloatUniform("falloff", hl.falloff)
                        paint.asFrameworkPaint().shader = shader
                    }
                }
            }

            runCatching {
                layer.record(safeSize) {
                    translate(1f, 1f) {
                        val canvas = drawContext.canvas
                        canvas.save()
                        canvas.clipOutlineCompat(outline, path)
                        canvas.drawOutline(outline, paint)
                        canvas.restore()
                    }
                }
            }
        }

        layer.alpha = hl.alpha
        layer.blendMode = hl.blendMode
        runCatching {
            translate(-1f, -1f) {
                drawLayer(layer)
            }
        }
    }

    override fun onAttach() {
        highlightLayer = requireGraphicsContext().createGraphicsLayer()
    }

    override fun onDetach() {
        highlightLayer?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
        highlightLayer = null
        clipPath = null
        cachedSize = Size.Unspecified
        cachedKey = 0
        shaderPool.clear()
    }
}

private class ShadowElement(
    val shapeHolder: ShapeHolder,
    val shadow: () -> LiquidShadow?
) : ModifierNodeElement<ShadowNode>() {
    override fun create(): ShadowNode = ShadowNode(shapeHolder, shadow)
    override fun update(node: ShadowNode) {
        node.shapeHolder = shapeHolder
        node.shadow = shadow
        node.invalidateDraw()
    }
    override fun InspectorInfo.inspectableProperties() { name = "liquidShadow" }
    override fun equals(other: Any?): Boolean =
        this === other || (other is ShadowElement && shapeHolder == other.shapeHolder && shadow == other.shadow)
    override fun hashCode(): Int = 31 * shapeHolder.hashCode() + shadow.hashCode()
}

private class ShadowNode(
    var shapeHolder: ShapeHolder,
    var shadow: () -> LiquidShadow?
) : DrawModifierNode, Modifier.Node() {

    private var shadowLayer: GraphicsLayer? = null
    private val paint = Paint()
    private var cachedSize: Size = Size.Unspecified
    private var cachedRadius: Float = Float.NaN
    private var cachedColor: Color = Color.Unspecified

    override fun ContentDrawScope.draw() {
        val sh = shadow()
        val layer = shadowLayer
        if (sh != null && sh.alpha > 0.001f && layer != null &&
            size.width.isFinite() && size.height.isFinite() && size.width > 1f && size.height > 1f
        ) {
            val radius = sh.radius.toPx()
            if (radius.isFinite() && radius > 0.05f) {
                val offsetX = sh.offset.x.toPx()
                val offsetY = sh.offset.y.toPx()
                if (cachedSize != size || cachedRadius != radius || cachedColor != sh.color) {
                    cachedSize = size
                    cachedRadius = radius
                    cachedColor = sh.color
                    val shadowSize = IntSize(
                        ceil(size.width + radius * 4f + abs(offsetX)).toInt().coerceAtLeast(1),
                        ceil(size.height + radius * 4f + abs(offsetY)).toInt().coerceAtLeast(1)
                    )
                    val outline = shapeHolder.shape.createOutline(size, layoutDirection, this)
                    paint.color = sh.color
                    paint.setBlurRadiusSafe(radius)
                    runCatching {
                        layer.record(shadowSize) {
                            translate(radius * 2f + offsetX, radius * 2f + offsetY) {
                                val canvas = drawContext.canvas
                                canvas.drawOutline(outline, paint)
                                canvas.translate(-offsetX, -offsetY)
                                canvas.drawOutline(outline, ClearMaskPaint)
                                canvas.translate(offsetX, offsetY)
                            }
                        }
                    }
                }
                layer.alpha = sh.alpha
                layer.blendMode = sh.blendMode
                runCatching {
                    translate(-radius * 2f, -radius * 2f) {
                        drawLayer(layer)
                    }
                }
            }
        }
        drawContent()
    }

    override fun onAttach() {
        shadowLayer = requireGraphicsContext().createGraphicsLayer().apply {
            compositingStrategy = LayerCompositingStrategy.Offscreen
        }
    }

    override fun onDetach() {
        shadowLayer?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
        shadowLayer = null
        cachedSize = Size.Unspecified
        cachedRadius = Float.NaN
        cachedColor = Color.Unspecified
    }
}

private class InnerShadowElement(
    val shapeHolder: ShapeHolder,
    val shadow: () -> LiquidInnerShadow?
) : ModifierNodeElement<InnerShadowNode>() {
    override fun create(): InnerShadowNode = InnerShadowNode(shapeHolder, shadow)
    override fun update(node: InnerShadowNode) {
        node.shapeHolder = shapeHolder
        node.shadow = shadow
        node.invalidateDraw()
    }
    override fun InspectorInfo.inspectableProperties() { name = "liquidInnerShadow" }
    override fun equals(other: Any?): Boolean =
        this === other || (other is InnerShadowElement && shapeHolder == other.shapeHolder && shadow == other.shadow)
    override fun hashCode(): Int = 31 * shapeHolder.hashCode() + shadow.hashCode()
}

private class InnerShadowNode(
    var shapeHolder: ShapeHolder,
    var shadow: () -> LiquidInnerShadow?
) : DrawModifierNode, Modifier.Node() {

    private var shadowLayer: GraphicsLayer? = null
    private val paint = Paint()
    private var clipPath: Path? = null
    private var prevRadius = Float.NaN

    override fun ContentDrawScope.draw() {
        drawContent()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val sh = shadow() ?: return
        if (sh.alpha <= 0.001f) return
        val layer = shadowLayer ?: return
        if (!size.width.isFinite() || !size.height.isFinite() || size.width <= 1f || size.height <= 1f) return

        val radius = sh.radius.toPx()
        if (!radius.isFinite() || radius <= 0.05f) return
        val offsetX = sh.offset.x.toPx()
        val offsetY = sh.offset.y.toPx()
        val outline = shapeHolder.shape.createOutline(size, layoutDirection, this)
        val path = if (outline is Outline.Rounded) {
            clipPath ?: Path().also { clipPath = it }
        } else null

        paint.color = sh.color
        layer.alpha = sh.alpha
        layer.blendMode = sh.blendMode
        if (prevRadius != radius) {
            layer.renderEffect = runCatching {
                android.graphics.RenderEffect.createBlurEffect(
                    radius,
                    radius,
                    Shader.TileMode.DECAL
                ).asComposeRenderEffect()
            }.getOrNull()
            prevRadius = radius
        }
        val recW = ceil(size.width).toInt().coerceAtLeast(1)
        val recH = ceil(size.height).toInt().coerceAtLeast(1)
        runCatching {
            layer.record(IntSize(recW, recH)) {
                val canvas = drawContext.canvas
                canvas.save()
                canvas.clipOutlineCompat(outline, path)
                canvas.drawOutline(outline, paint)
                canvas.translate(offsetX, offsetY)
                canvas.drawOutline(outline, ClearMaskPaint)
                canvas.translate(-offsetX, -offsetY)
                canvas.restore()
            }
            val canvas = drawContext.canvas
            canvas.save()
            canvas.clipOutlineCompat(outline, path)
            drawLayer(layer)
            canvas.restore()
        }
    }

    override fun onAttach() {
        shadowLayer = requireGraphicsContext().createGraphicsLayer().apply {
            compositingStrategy = LayerCompositingStrategy.Offscreen
        }
    }

    override fun onDetach() {
        shadowLayer?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
        shadowLayer = null
        clipPath = null
        prevRadius = Float.NaN
    }
}

// =================================================================================================
// 6. drawLiquidBackdrop Modifier (Kyant0 DrawBackdropModifier architecture, zero-crash hardened)
// =================================================================================================

private val DefaultLiquidHighlight: () -> LiquidHighlight? = { LiquidHighlight.Default }
private val DefaultLiquidShadow: () -> LiquidShadow? = { LiquidShadow.Default }

internal fun Modifier.drawLiquidBackdrop(
    backdrop: LiquidBackdrop,
    shape: () -> Shape,
    effects: LiquidBackdropEffectScope.() -> Unit,
    highlight: (() -> LiquidHighlight?)? = DefaultLiquidHighlight,
    shadow: (() -> LiquidShadow?)? = DefaultLiquidShadow,
    innerShadow: (() -> LiquidInnerShadow?)? = null,
    layerBlock: (GraphicsLayerScope.() -> Unit)? = null,
    dynamicEffects: Boolean = false,
    drawBackdropCondition: () -> Boolean = { true },
    captureSurfaceTo: CapturedLayerBackdrop? = null,
    onDrawUnderBackdrop: (DrawScope.() -> Unit)? = null,
    onDrawSurface: (DrawScope.() -> Unit)? = null
): Modifier {
    val shapeHolder = ShapeHolder(shape)
    return this
        .then(if (layerBlock != null) Modifier.graphicsLayer(layerBlock) else Modifier)
        .then(if (innerShadow != null) InnerShadowElement(shapeHolder, innerShadow) else Modifier)
        .then(if (shadow != null) ShadowElement(shapeHolder, shadow) else Modifier)
        .then(if (highlight != null) HighlightElement(shapeHolder, highlight) else Modifier)
        .then(
            DrawLiquidBackdropElement(
                backdrop = backdrop,
                shapeHolder = shapeHolder,
                effects = effects,
                layerBlock = layerBlock,
                dynamicEffects = dynamicEffects,
                drawBackdropCondition = drawBackdropCondition,
                captureSurfaceTo = captureSurfaceTo,
                onDrawUnderBackdrop = onDrawUnderBackdrop,
                onDrawSurface = onDrawSurface
            )
        )
}

private class DrawLiquidBackdropElement(
    val backdrop: LiquidBackdrop,
    val shapeHolder: ShapeHolder,
    val effects: LiquidBackdropEffectScope.() -> Unit,
    val layerBlock: (GraphicsLayerScope.() -> Unit)?,
    val dynamicEffects: Boolean,
    val drawBackdropCondition: () -> Boolean,
    val captureSurfaceTo: CapturedLayerBackdrop?,
    val onDrawUnderBackdrop: (DrawScope.() -> Unit)?,
    val onDrawSurface: (DrawScope.() -> Unit)?
) : ModifierNodeElement<DrawLiquidBackdropNode>() {

    override fun create(): DrawLiquidBackdropNode = DrawLiquidBackdropNode(
        backdrop = backdrop,
        shapeHolder = shapeHolder,
        effects = effects,
        layerBlock = layerBlock,
        dynamicEffects = dynamicEffects,
        drawBackdropCondition = drawBackdropCondition,
        captureSurfaceTo = captureSurfaceTo,
        onDrawUnderBackdrop = onDrawUnderBackdrop,
        onDrawSurface = onDrawSurface
    )

    override fun update(node: DrawLiquidBackdropNode) {
        node.backdrop = backdrop
        node.shapeHolder = shapeHolder
        node.effects = effects
        node.layerBlock = layerBlock
        node.dynamicEffects = dynamicEffects
        node.drawBackdropCondition = drawBackdropCondition
        node.captureSurfaceTo = captureSurfaceTo
        node.onDrawUnderBackdrop = onDrawUnderBackdrop
        node.onDrawSurface = onDrawSurface
        node.markEffectsDirty()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "drawLiquidBackdrop"
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is DrawLiquidBackdropElement) return false
        return backdrop == other.backdrop &&
            shapeHolder == other.shapeHolder &&
            effects == other.effects &&
            layerBlock == other.layerBlock &&
            dynamicEffects == other.dynamicEffects &&
            drawBackdropCondition == other.drawBackdropCondition &&
            captureSurfaceTo == other.captureSurfaceTo &&
            onDrawUnderBackdrop == other.onDrawUnderBackdrop &&
            onDrawSurface == other.onDrawSurface
    }

    override fun hashCode(): Int {
        var r = backdrop.hashCode()
        r = 31 * r + shapeHolder.hashCode()
        r = 31 * r + effects.hashCode()
        r = 31 * r + (layerBlock?.hashCode() ?: 0)
        r = 31 * r + dynamicEffects.hashCode()
        r = 31 * r + drawBackdropCondition.hashCode()
        r = 31 * r + (captureSurfaceTo?.hashCode() ?: 0)
        r = 31 * r + (onDrawUnderBackdrop?.hashCode() ?: 0)
        r = 31 * r + (onDrawSurface?.hashCode() ?: 0)
        return r
    }
}

private class DrawLiquidBackdropNode(
    var backdrop: LiquidBackdrop,
    var shapeHolder: ShapeHolder,
    var effects: LiquidBackdropEffectScope.() -> Unit,
    var layerBlock: (GraphicsLayerScope.() -> Unit)?,
    var dynamicEffects: Boolean,
    var drawBackdropCondition: () -> Boolean,
    var captureSurfaceTo: CapturedLayerBackdrop?,
    var onDrawUnderBackdrop: (DrawScope.() -> Unit)?,
    var onDrawSurface: (DrawScope.() -> Unit)?
) : LayoutModifierNode, DrawModifierNode, GlobalPositionAwareModifierNode, Modifier.Node() {

    private var captureClipPath: Path? = null

    private val effectScope = object : LiquidBackdropEffectScopeImpl() {
        override val shape: Shape get() = shapeHolder.shape
    }

    private var graphicsLayer: GraphicsLayer? = null
    private var effectsDirty: Boolean = true

    private val layoutLayerBlock: GraphicsLayerScope.() -> Unit = {
        clip = true
        shape = shapeHolder.shape
        compositingStrategy = CompositingStrategy.Offscreen
    }

    private var layoutCoordinates: LayoutCoordinates? by mutableStateOf(null, neverEqualPolicy())
    private var padding: Float = 0f

    private val recordBackdropBlock: DrawScope.() -> Unit = {
        val canvas = drawContext.canvas
        val pad = padding
        if (pad != 0f) {
            canvas.translate(pad, pad)
        }
        with(backdrop) {
            drawBackdrop(
                density = effectScope,
                coordinates = layoutCoordinates,
                layerBlock = layerBlock
            )
        }
        if (pad != 0f) {
            canvas.translate(-pad, -pad)
        }
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints
    ): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(IntOffset.Zero, layerBlock = layoutLayerBlock)
        }
    }

    override fun ContentDrawScope.draw() {
        onDrawUnderBackdrop?.invoke(this)

        val shouldDrawBackdrop = drawBackdropCondition()
        val layer = graphicsLayer
        var backdropRecorded = false
        if (shouldDrawBackdrop) {
            val sizeChanged = effectScope.update(this)
            if (sizeChanged || effectsDirty || dynamicEffects) {
                updateEffects()
                effectsDirty = false
            }

            if (layer != null && size.width.isFinite() && size.height.isFinite() &&
                size.width > 0.5f && size.height > 0.5f
            ) {
                val pad = padding
                val recW = (size.width.toInt() + pad.toInt() * 2).coerceAtLeast(1)
                val recH = (size.height.toInt() + pad.toInt() * 2).coerceAtLeast(1)
                runCatching {
                    layer.record(IntSize(recW, recH), block = recordBackdropBlock)
                    layer.topLeft = if (pad != 0f) IntOffset(-pad.toInt(), -pad.toInt()) else IntOffset.Zero
                    backdropRecorded = true
                }
            }
        }

        // Sequential capture of the already-blurred + tinted glass surface (zero nested record)
        val cap = captureSurfaceTo
        if (cap != null && size.width.isFinite() && size.height.isFinite() &&
            size.width >= 1f && size.height >= 1f
        ) {
            val capSize = IntSize(ceil(size.width).toInt().coerceAtLeast(1), ceil(size.height).toInt().coerceAtLeast(1))
            val outline = shapeHolder.shape.createOutline(size, layoutDirection, this)
            val clipBuf = captureClipPath ?: Path().also { captureClipPath = it }
            val captured = runCatching {
                cap.graphicsLayer.record(capSize) {
                    val canvas = drawContext.canvas
                    canvas.save()
                    canvas.clipOutlineCompat(outline, clipBuf)
                    if (backdropRecorded && layer != null) {
                        drawLayer(layer)
                    }
                    onDrawSurface?.invoke(this)
                    canvas.restore()
                }
                if (!cap.hasRecorded) cap.hasRecorded = true
                drawLayer(cap.graphicsLayer)
            }.isSuccess
            if (!captured) {
                if (backdropRecorded && layer != null) runCatching { drawLayer(layer) }
                onDrawSurface?.invoke(this)
            }
        } else {
            if (backdropRecorded && layer != null) runCatching { drawLayer(layer) }
            onDrawSurface?.invoke(this)
        }
        drawContent()
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        if (coordinates.isAttached) {
            layoutCoordinates = if (backdrop.isCoordinatesDependent || captureSurfaceTo != null) coordinates else null
            captureSurfaceTo?.let { cap ->
                cap.layerCoordinates = coordinates
                cap.originInWindow = coordinates.positionInWindow()
            }
        }
    }

    fun markEffectsDirty() {
        effectsDirty = true
        if (isAttached) {
            invalidateDraw()
        }
    }

    private fun updateEffects() {
        if (!isLiquidRenderEffectSupported()) return
        if (!effectScope.hasValidSize()) {
            graphicsLayer?.renderEffect = null
            padding = 0f
            return
        }
        effectScope.apply(effects)
        graphicsLayer?.renderEffect = effectScope.renderEffect
        padding = effectScope.padding
    }

    override fun onAttach() {
        graphicsLayer = requireGraphicsContext().createGraphicsLayer()
        effectsDirty = true
    }

    override fun onDetach() {
        graphicsLayer?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
        graphicsLayer = null
        captureClipPath = null
        effectScope.reset()
        layoutCoordinates = null
        padding = 0f
        effectsDirty = true
    }
}

// =================================================================================================
// 7. Kyant0 DampedDragAnimation & InteractiveHighlight
// =================================================================================================

internal class KyantDampedDragAnimation(
    private val animationScope: CoroutineScope,
    val initialValue: Float,
    val valueRange: ClosedRange<Float>,
    val visibilityThreshold: Float,
    val initialScale: Float,
    val pressedScale: Float,
    private val motionEnabledProvider: () -> Boolean = { true }
) {
    private val valueAnimationSpec = spring(1f, 1000f, visibilityThreshold)
    private val velocityAnimationSpec = spring(0.5f, 300f, visibilityThreshold * 10f)
    private val pressProgressAnimationSpec = spring(1f, 1000f, 0.001f)
    private val scaleXAnimationSpec = spring(0.6f, 250f, 0.001f)
    private val scaleYAnimationSpec = spring(0.7f, 250f, 0.001f)

    private val valueAnimation = Animatable(initialValue, visibilityThreshold)
    private val velocityAnimation = Animatable(0f, 5f)
    private val pressProgressAnimation = Animatable(0f, 0.001f)
    private val scaleXAnimation = Animatable(initialScale, 0.001f)
    private val scaleYAnimation = Animatable(initialScale, 0.001f)

    private val mutatorMutex = MutatorMutex()
    private val velocityTracker = VelocityTracker()

    val value: Float get() = valueAnimation.value
    val targetValue: Float get() = valueAnimation.targetValue
    val pressProgress: Float get() = pressProgressAnimation.value
    val scaleX: Float get() = scaleXAnimation.value
    val scaleY: Float get() = scaleYAnimation.value
    val velocity: Float get() = velocityAnimation.value

    fun press() {
        velocityTracker.resetTracking()
        val animated = motionEnabledProvider()
        animationScope.launch {
            if (animated) {
                launch { pressProgressAnimation.animateTo(1f, pressProgressAnimationSpec) }
                launch { scaleXAnimation.animateTo(pressedScale, scaleXAnimationSpec) }
                launch { scaleYAnimation.animateTo(pressedScale, scaleYAnimationSpec) }
            } else {
                launch { pressProgressAnimation.snapTo(1f) }
                launch { scaleXAnimation.snapTo(pressedScale) }
                launch { scaleYAnimation.snapTo(pressedScale) }
            }
        }
    }

    fun release() {
        val animated = motionEnabledProvider()
        animationScope.launch {
            if (animated) {
                awaitFrame()
                if (value != targetValue) {
                    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1f)
                    val threshold = span * 0.025f
                    snapshotFlow { valueAnimation.value }
                        .filter { abs(it - valueAnimation.targetValue) < threshold }
                        .first()
                }
                launch { pressProgressAnimation.animateTo(0f, pressProgressAnimationSpec) }
                launch { scaleXAnimation.animateTo(initialScale, scaleXAnimationSpec) }
                launch { scaleYAnimation.animateTo(initialScale, scaleYAnimationSpec) }
                launch { velocityAnimation.animateTo(0f, velocityAnimationSpec) }
            } else {
                launch { pressProgressAnimation.snapTo(0f) }
                launch { scaleXAnimation.snapTo(initialScale) }
                launch { scaleYAnimation.snapTo(initialScale) }
                launch { velocityAnimation.snapTo(0f) }
            }
        }
    }

    fun updateValue(newValue: Float) {
        val target = newValue.coerceIn(valueRange)
        val animated = motionEnabledProvider()
        animationScope.launch {
            if (animated) {
                launch { valueAnimation.animateTo(target, valueAnimationSpec) { updateVelocity() } }
            } else {
                launch { valueAnimation.snapTo(target) }
            }
        }
    }

    fun animateToValue(newValue: Float) {
        val target = newValue.coerceIn(valueRange)
        val animated = motionEnabledProvider()
        animationScope.launch {
            mutatorMutex.mutate {
                if (!animated) {
                    valueAnimation.snapTo(target)
                    velocityAnimation.snapTo(0f)
                    pressProgressAnimation.snapTo(0f)
                    scaleXAnimation.snapTo(initialScale)
                    scaleYAnimation.snapTo(initialScale)
                    return@mutate
                }
                press()
                launch { valueAnimation.animateTo(target, valueAnimationSpec) }
                if (velocity != 0f) {
                    launch { velocityAnimation.animateTo(0f, velocityAnimationSpec) }
                }
                release()
            }
        }
    }

    fun snapToValue(newValue: Float) {
        val target = newValue.coerceIn(valueRange)
        animationScope.launch {
            valueAnimation.snapTo(target)
            velocityAnimation.snapTo(0f)
        }
    }

    private fun updateVelocity() {
        velocityTracker.addPosition(SystemClock.uptimeMillis(), Offset(value, 0f))
        val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1f)
        val targetVel = velocityTracker.calculateVelocity().x / span
        animationScope.launch { velocityAnimation.animateTo(targetVel, velocityAnimationSpec) }
    }
}

internal class KyantInteractiveHighlight(
    private val animationScope: CoroutineScope,
    val position: (size: Size, offset: Offset) -> Offset = { _, offset -> offset }
) {
    private val pressProgressAnimationSpec = spring(0.5f, 300f, 0.001f)
    private val positionAnimationSpec = spring(0.5f, 300f, Offset.VisibilityThreshold)

    private val pressProgressAnimation = Animatable(0f, 0.001f)
    private val positionAnimation = Animatable(Offset.Zero, Offset.VectorConverter, Offset.VisibilityThreshold)
    private var startPosition = Offset.Zero

    private val shader = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        runCatching { RuntimeShader(KYANT_INTERACTIVE_HIGHLIGHT_SHADER) }.getOrNull()
    } else null

    val modifier: Modifier = Modifier.drawWithContent {
        val progress = pressProgressAnimation.value
        if (progress > 0.001f) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null &&
                size.width > 1f && size.height > 1f
            ) {
                drawRect(Color.White.copy(alpha = 0.025f * progress), blendMode = BlendMode.Plus)
                val pos = position(size, positionAnimation.value)
                val applied = runCatching {
                    shader.setFloatUniform("size", size.width, size.height)
                    shader.setFloatUniform("color", 1f, 1f, 1f, 0.06f * progress)
                    shader.setFloatUniform("radius", size.minDimension * 1.5f)
                    shader.setFloatUniform(
                        "position",
                        pos.x.fastCoerceIn(0f, size.width),
                        pos.y.fastCoerceIn(0f, size.height)
                    )
                    drawRect(ShaderBrush(shader), blendMode = BlendMode.Plus)
                }.isSuccess
                if (!applied) {
                    drawRect(Color.White.copy(alpha = 0.05f * progress), blendMode = BlendMode.Plus)
                }
            } else {
                drawRect(Color.White.copy(alpha = 0.07f * progress), blendMode = BlendMode.Plus)
            }
        }
        drawContent()
    }

    fun onPressStart(downPosition: Offset) {
        startPosition = downPosition
        animationScope.launch {
            launch { pressProgressAnimation.animateTo(1f, pressProgressAnimationSpec) }
            launch { positionAnimation.snapTo(startPosition) }
        }
    }

    fun onMove(pos: Offset) {
        animationScope.launch { positionAnimation.snapTo(pos) }
    }

    fun onRelease() {
        animationScope.launch {
            launch { pressProgressAnimation.animateTo(0f, pressProgressAnimationSpec) }
            launch { positionAnimation.animateTo(startPosition, positionAnimationSpec) }
        }
    }
}
