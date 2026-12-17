package com.healthdiary.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.util.Format
import kotlin.math.PI
import kotlin.math.sin

/**
 * 喝水进度杯：每 [stepMl] 一格刻度，水位顶部一条缓慢的波浪。
 *
 * 为什么不继续用 `LinearProgressIndicator`：一条 10dp 的横条只能表达百分比，
 * 用户对「1.2 / 2.0 L」没有体感，也不知道**还差几杯**。换成带格子的杯子之后，
 * 「+250ml」按一下正好亮一格，操作与反馈闭环。
 *
 * ⚠️ 颜色一律在 Canvas **外面**取好再闭包进去：`Canvas` 的绘制 lambda 不是 @Composable，
 * 里面读 `MaterialTheme.colorScheme` 编译不过（V26.2 踩过）。
 */
/**
 * @param levelIdentity 「水位属于谁」——通常是当前日期。**换日期时水位重新从 0 涨上来**，
 *        而同一个日期里加减水量只做平滑跟随（不重播涨水）。不要传每次 Room 推送都新建的对象，
 *        否则每记一笔都会重播一次。
 */
@Composable
fun WaterCup(
    totalMl: Int,
    goalMl: Int,
    modifier: Modifier = Modifier,
    stepMl: Int = 250,
    height: Dp = 190.dp,
    levelIdentity: Any? = Unit,
    liquidColor: Color = Color.Unspecified
) {
    val liquid = liquidColor.takeIf { it != Color.Unspecified } ?: com.healthdiary.app.ui.theme.WaterColor
    val water = animateColorAsState(liquid, tween(300), label="glassLiquidColor")
    val outline = MaterialTheme.colorScheme.outlineVariant
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val surface = MaterialTheme.colorScheme.surface
    val dark = com.healthdiary.app.ui.theme.LocalDarkTheme.current
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val textMeasurer = rememberTextMeasurer()

    // 3.6 秒一个周期、线性循环：水在动，但不抢注意力。做得更快会变成「加载动画」，很吵
    val phase = rememberInfiniteTransition(label = "cup").animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing)
        ),
        label = "wave"
    )

    val targetPercent = if (goalMl > 0) (totalMl.toFloat() / goalMl).coerceIn(0f, 1f) else 0f

    // 水位不再跟着数值瞬跳：
    // - 换日期（identity 变）→ 从 0 平滑涨到当前水位
    // - 同一日期里 +250ml（identity 不变）→ 350ms ease-out 跟上去
    // 状态不加 `by`，在 Canvas 的 draw lambda 里读 `.value`（deferred read，不触发重组）
    val percent = rememberIntroFloatState(
        target = targetPercent,
        identity = levelIdentity,
        intro = tween(620, easing = FastOutSlowInEasing),
        retarget = tween(350, easing = FastOutSlowInEasing)
    )

    Spacer(
        modifier
            .fillMaxWidth()
            .height(height)
            .drawWithCache {
        val cupW = size.width * WaterCupGeometry.widthFraction
        val cupH = size.height
        val taper = cupW * 0.08f
        val radius = cupW * 0.10f
        val rimHeight = 8.dp.toPx()

        // The opening and both walls share exactly the same endpoints.
        val wall = Path().apply {
            moveTo(0f, rimHeight / 2)
            lineTo(taper, cupH - radius)
            quadraticBezierTo(taper, cupH, taper + radius, cupH)
            lineTo(cupW - taper - radius, cupH)
            quadraticBezierTo(cupW - taper, cupH, cupW - taper, cupH - radius)
            lineTo(cupW, rimHeight / 2)
        }
        val cup = Path().apply { addPath(wall); close() }

        // Geometry and text are unchanged while water moves. Cache them outside the frame loop.
        val innerTop = WaterCupGeometry.topInset.dp.toPx()
        val innerBottom = cupH - WaterCupGeometry.bottomInset.dp.toPx()
        val labels = if (goalMl > 0 && stepMl > 0) {
            val steps = goalMl / stepMl
            val labelEvery = if (steps <= 5) 1 else 2
            val labelStyle = TextStyle(fontSize = 10.sp, color = muted)
            (1 until steps).filter { it % labelEvery == 0 }.map { i ->
                val y = innerBottom - (innerBottom-innerTop) * (i*stepMl.toFloat()/goalMl)
                val layout = textMeasurer.measure(AnnotatedString("${Format.num(i*stepMl/1000f,1)}L"), style=labelStyle)
                layout to Offset(cupW+14.dp.toPx(),(y-layout.size.height/2f).coerceIn(0f,cupH-layout.size.height))
            }
        } else emptyList()
        val backWave = Path()
        val frontWave = Path()
        val meniscus = Path()
        val wallStroke = Stroke(width = .85.dp.toPx())
        val glass = Brush.verticalGradient(listOf(surface.copy(alpha=if(dark) .12f else .46f),
            surfaceVariant.copy(alpha=if(dark) .12f else .16f)),endY=cupH)
        val leftReflection = Path().apply {
            moveTo(5.dp.toPx(),15.dp.toPx())
            quadraticBezierTo(7.dp.toPx(),cupH*.55f,taper+5.dp.toPx(),cupH-17.dp.toPx())
        }
        val rightReflection = Path().apply {
            moveTo(cupW-6.dp.toPx(),18.dp.toPx())
            lineTo(cupW-taper-3.dp.toPx(),cupH*.66f)
        }
        val reflectionStroke = Stroke(.9.dp.toPx(),cap=StrokeCap.Round)
        onDrawBehind {
        drawArc(outline.copy(alpha = .30f), 180f, 180f, false,
            Offset.Zero, androidx.compose.ui.geometry.Size(cupW, rimHeight), style = wallStroke)
        drawPath(cup, glass)

        val p = percent.value
        val waterTop = innerBottom - (innerBottom - innerTop) * p

        if (p > 0f) {
            clipPath(cup) {
                val amp = 2.dp.toPx()
                val waveLen = cupW / 1.6f
                val ink = lerp(water.value,Color.White,.10f)

                // 两层波：后层淡、相位错开，水才有厚度而不是一块色
                fun wave(p: Path, phaseOffset: Float, alpha: Float) {
                    p.reset()
                    p.moveTo(0f, waterTop)
                    var x = 0f
                    while (x <= cupW) {
                        p.lineTo(
                            x,
                            waterTop + amp * sin((x / waveLen) * 2f * PI.toFloat() + phase.value + phaseOffset)
                        )
                        x += 4.dp.toPx()
                    }
                    p.lineTo(cupW,waterTop+amp*sin(1.6f*2f*PI.toFloat()+phase.value+phaseOffset))
                    p.lineTo(cupW, cupH)
                    p.lineTo(0f, cupH)
                    p.close()
                    drawPath(p, ink.copy(alpha = alpha))
                }
                wave(backWave, 0f, .22f)
                wave(frontWave, 0.9f, .76f)
                meniscus.reset()
                var x=0f
                while(x<=cupW) {
                    val y=waterTop+amp*sin((x/waveLen)*2f*PI.toFloat()+phase.value+.9f)
                    if(x==0f) meniscus.moveTo(x,y) else meniscus.lineTo(x,y)
                    x+=4.dp.toPx()
                }
                meniscus.lineTo(cupW,waterTop+amp*sin(1.6f*2f*PI.toFloat()+phase.value+.9f))
                val surfaceInk=if(ink.luminance()>.70f) lerp(ink,muted,.30f).copy(alpha=.55f)
                    else Color.White.copy(alpha=.42f)
                drawPath(meniscus,surfaceInk,style=reflectionStroke)
            }
        }

        // 刻度**只留右侧文字，不画横线**。
        // 原来杯身里那几条虚线横线会把水位填充分割成几段，深色水面上尤其像「裂痕」；
        // 水位本身已经表达了高度，刻度数字是辅助读取，放在杯外就够了。
        labels.forEach { (layout, position) -> drawText(layout, topLeft = position) }

        // Thin glass walls, a shallow oval rim and two narrow reflections retain a clear vessel.
        val wallInk=if(!dark && water.value.luminance()>.75f) lerp(outline,muted,.24f).copy(alpha=.55f)
            else outline.copy(alpha=.68f)
        drawPath(wall, wallInk, style = wallStroke)
        drawArc(wallInk, 0f, 180f, false, Offset.Zero,
            androidx.compose.ui.geometry.Size(cupW, rimHeight), style = wallStroke)
        drawPath(leftReflection,Color.White.copy(alpha=if(dark) .32f else .78f),style=reflectionStroke)
        drawPath(rightReflection,Color.White.copy(alpha=if(dark) .19f else .50f),style=reflectionStroke)
        drawArc(outline.copy(alpha=.38f),0f,180f,false,
            Offset(taper+4.dp.toPx(),cupH-8.dp.toPx()),
            androidx.compose.ui.geometry.Size(cupW-2*taper-8.dp.toPx(),5.dp.toPx()),style=wallStroke)
        }
    })
}
