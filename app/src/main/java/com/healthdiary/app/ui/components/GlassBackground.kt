package com.healthdiary.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.theme.LocalEaseTokens
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.haze

/** 漂移的步进间隔：足够慢（看不出跳变），又足够省（不再每帧重绘） */
private const val DRIFT_STEP_MS = 500L

/** 漂移单程时长：0→1 走这么久，再走回来 */
private const val DRIFT_CYCLE_MS = 30_000f

/** 一个色斑：相对画布的锚点 + 半径系数 + 颜色 + 漂移相位 */
private data class Blob(
    val ax: Float,
    val ay: Float,
    val r: Float,
    val color: Color,
    /** 漂移相位（0..1）。三个斑错开，否则会一起动、像整块背景在抖 */
    val phase: Float
)

/**
 * 液态玻璃主题的动态渐变背景。
 *
 * 三层低对比度的灰白光斑铺在底色上，各自以 26~34 秒的周期**极缓慢**漂移。
 *
 * 几个刻意的选择：
 * - **幅度很小**（半径的 6% 上下）：这是墙纸不是动画片。幅度一大，余光里就一直有东西在动，
 *   读数字的时候非常干扰。
 * - 周期取 26/30/34 秒且互质：能一直不重复，又不会看出节拍。
 * - 用 `Canvas` + `radialGradient` 手画而**不是**几个 `Box` + `blur()`：
 *   径向渐变的边缘本身就是软的，不需要真的做高斯模糊，
 *   省掉一层全屏 RenderEffect（这一层在低端机上是最贵的一笔）。
 *
 * @param hazeState 非空时把自己登记成 Haze 的模糊源，玻璃卡片才能取到背后的像素
 */
@Composable
fun GlassBackground(
    dark: Boolean,
    hazeState: dev.chrisbanes.haze.HazeState?,
    modifier: Modifier = Modifier
) {
    val base = LocalEaseTokens.current.bgGradient
    val blobs = remember(dark) { if (dark) {
        listOf(
            Blob(0.18f, 0.12f, 0.62f, Color(0xFF454545).copy(alpha = 0.55f), 0.0f),
            Blob(0.85f, 0.30f, 0.55f, Color(0xFF373737).copy(alpha = 0.46f), 0.33f),
            Blob(0.45f, 0.85f, 0.70f, Color(0xFF484848).copy(alpha = 0.38f), 0.66f)
        )
    } else {
        listOf(
            Blob(0.16f, 0.10f, 0.74f, Color(0xFFFFFFFF).copy(alpha = 0.63f), 0.0f),
            Blob(0.93f, 0.38f, 0.68f, Color(0xFFD4D4D4).copy(alpha = 0.54f), 0.33f),
            Blob(0.24f, 0.82f, 0.76f, Color(0xFFFDFDFD).copy(alpha = 0.52f), 0.66f)
        )
    } }

    // ⚠️ **这里原来用的是 `rememberInfiniteTransition` + `tween(30s)`，那是个性能陷阱**：
    // 它让这张全屏 Canvas **每帧失效**——实测「不碰屏幕静置 8 秒」渲染了 497 帧（满帧 60fps），
    // 而每一帧都会让整屏 ~12 张卡片各自的 `hazeChild` 重新取一遍背景像素做高斯模糊。
    // 表现就是：玻璃主题下待机也在满负荷跑 GPU、掉电快，滚动时 50th 百分位从 6ms 涨到 9ms。
    //
    // 但那个漂移是 **30 秒一个来回、幅度只有半径 6%** 的极慢动画——
    // 用 60fps 去采样它，相邻两帧的位移是亚像素级的，**肉眼完全看不出区别**。
    // 所以改成每 [DRIFT_STEP_MS] 毫秒步进一次：观感一样，重绘次数降到约 1/30。
    val phase = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(DRIFT_STEP_MS)
            // Keep the frosted source still during any page's touch/fling; all card blur caches can stay warm.
            if (!com.healthdiary.app.util.AppFramePolicy.interacting()) {
                phase.floatValue = (phase.floatValue + DRIFT_STEP_MS / (2f * DRIFT_CYCLE_MS)) % 1f
            }
        }
    }
    // 三角波：0→1 走 [DRIFT_CYCLE_MS]，再 1→0 走回来，与原来的 RepeatMode.Reverse 等价

    // 登记成 Haze 的模糊源。**这里不需要它自己有模糊风格**（背景不该被模糊），
    // 所以 style 给一个全透明的空壳；真正决定观感的是每张卡片自己的 hazeChild style
    val hazeModifier = if (hazeState != null) {
        Modifier.haze(hazeState, HazeStyle(tint = Color.Transparent, blurRadius = 0.dp, noiseFactor = 0f))
    } else {
        Modifier
    }

    Canvas(modifier.fillMaxSize().then(hazeModifier)) {
        val p = phase.floatValue
        val t = if (p <= .5f) p * 2f else (1f-p) * 2f
        drawRect(Brush.verticalGradient(base))
        val w = size.width
        val h = size.height
        blobs.forEach { b ->
            // 每个斑沿着一个很小的椭圆慢慢晃：x 用 sin、y 用 cos，天然不会同步
            val a = (t + b.phase) * 2f * Math.PI.toFloat()
            val amp = 0.06f
            val cx = (b.ax + amp * kotlin.math.sin(a)) * w
            val cy = (b.ay + amp * kotlin.math.cos(a)) * h
            val radius = b.r * maxOf(w, h) * 0.62f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(b.color, b.color.copy(alpha = 0f)),
                    center = Offset(cx, cy),
                    radius = radius
                ),
                radius = radius,
                center = Offset(cx, cy)
            )
        }
    }
}
