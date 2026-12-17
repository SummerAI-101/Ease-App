package com.healthdiary.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * 「烟花式加油」。
 *
 * 圆点到位、或用户点了圆点/弧线时炸开一次：6 个词向**四面八方**（360°）飞散并轻微放大淡出，
 * 同时撒一把彩色小粒子做下坠。里程碑那一发是加强版（中间「达成」+ 8 个词 + 20 颗粒子）。
 *
 * ## 为什么单独一个文件、而且画在覆盖层上
 *
 * 需求要「可以飞出卡片边缘，不被裁切」。而 `SoftCard` 是 `Card`，**它会把内容裁到圆角形状里** ——
 * 画在卡片内部的话，往外飞的那些字一出边就被切掉。所以这一层是卡片的**兄弟节点**：
 * 卡片照旧被裁，烟花不受影响。
 *
 * ## 不吃点击
 *
 * 这一层只有一个 `Canvas`，没有任何 `pointerInput` —— 它画在谁上面都不影响谁被点到。
 * 「点圆点或弧线放一发」的手势挂在弧线自己身上，不在这里。
 */

/** 一发烟花的运行状态 */
internal class LiveBurst(
    val spec: Burst,
    val progress: Animatable<Float, AnimationVector1D> = Animatable(0f)
)

/** 一发烟花的全部参数。生成后不再变（位置、角度、颜色都定死了） */
internal class Burst(
    val origin: Offset,
    val texts: List<Spark>,
    val particles: List<Spark>,
    /** 加强版：里程碑那一发 */
    val big: Boolean
)

/** 一颗粒子，或一段文字。[text] 为空就是粒子 */
internal class Spark(
    val text: String,
    val color: Color,
    val fontSizeSp: Float,
    /** 0° = 正上方，顺时针为正 */
    val angleDeg: Float,
    /** 飞行距离（px） */
    val distance: Float,
    /** 起飞时间错开（0..1，乘在总时长上） */
    val delayFactor: Float,
    /** 占整发时长的比例：粒子 0.8 = 提前消失 */
    val life: Float = 1f,
    /** 粒子的下坠量（px，乘在 t² 上） */
    val fall: Float = 0f
)

/**
 * 加油词库。**要增减词就改这里**，其余地方不用动。
 *
 * 「加油」的权重最高（约 1/3），剩下的词平均分。
 */
internal val CheerWords = listOf(
    "加油", "坚持", "很棒", "冲鸭", "棒棒", "稳住",
    "继续", "真棒", "给力", "自律", "向前", "变瘦"
)

/** 权重最高的那个词。改了 [CheerWords] 记得同步这里 */
private const val CHEER_TOP = "加油"

/** 「加油」被选中的概率 */
private const val CHEER_TOP_P = 0.34f

/** 里程碑正中那个词。**不放进 [CheerWords]**：它会占一个坑，且必须永远在正中 */
private const val MILESTONE_WORD = "达成"

/** 文字与粒子共用的四色 */
internal val BurstColors = listOf(
    Color(0xFF4CAF7A),   // 绿
    Color(0xFF4C6FE0),   // 蓝
    Color(0xFFF2A65A),   // 橙
    Color(0xFFE88DA8)    // 粉
)

/** 一发的总时长。需求要「约 1 秒」 */
internal const val BURST_MS = 1000

/**
 * 生成一发烟花。
 *
 * @param density dp → px 的换算。飞行距离在需求里是 dp 写的，这里换成 px 存
 */
internal fun buildBurst(
    origin: Offset,
    density: Float,
    big: Boolean,
    rand: Random
): Burst {
    fun px(dp: Float) = dp * density

    // 相邻尽量不同色：每一粒都从「上一粒之外的三个」里挑。
    // 这里用局部变量而不是模块级状态 —— 同屏可能有多发在同时生成，共享一个变量会串味
    var prevColor = -1
    fun nextColor(): Color {
        var i = rand.nextInt(BurstColors.size - 1)
        if (prevColor >= 0 && i >= prevColor) i++
        prevColor = i
        return BurstColors[i]
    }

    if (big) {
        // 里程碑：中间「达成」定住，周围 8 个随机词飞得更远，粒子翻倍
        val words = pickWords(8, rand)
        val texts = listOf(
            Spark(MILESTONE_WORD, BurstColors[0], 17f, angleDeg = 0f, distance = 0f, delayFactor = 0f)
        ) + words.mapIndexed { i, w ->
            Spark(
                text = w,
                color = nextColor(),
                fontSizeSp = 13f,
                // 8 个词按 45° 均分，各自抖 ±12°
                angleDeg = i * 45f + (rand.nextFloat() * 24f - 12f),
                distance = px(35f + rand.nextFloat() * 20f),
                delayFactor = rand.nextFloat() * 0.15f
            )
        }
        val particles = List(20) {
            Spark(
                text = "", color = BurstColors[rand.nextInt(BurstColors.size)], fontSizeSp = 0f,
                angleDeg = rand.nextFloat() * 360f,
                distance = px(14f + rand.nextFloat() * 26f),
                delayFactor = rand.nextFloat() * 0.1f,
                life = 0.8f,
                fall = px(8f + rand.nextFloat() * 14f)
            )
        }
        return Burst(origin, texts, particles, big = true)
    }

    // 普通一发：6 个词按 60° 均分、各自抖 ±15°，四面八方
    val words = pickWords(6, rand)
    val texts = words.mapIndexed { i, w ->
        Spark(
            text = w,
            color = nextColor(),
            fontSizeSp = 11f + rand.nextFloat() * 2f,
            angleDeg = i * 60f + (rand.nextFloat() * 30f - 15f),
            distance = px(25f + rand.nextFloat() * 15f),
            delayFactor = rand.nextFloat() * 0.25f
        )
    }
    val particles = List(10 + rand.nextInt(3)) {
        Spark(
            text = "", color = BurstColors[rand.nextInt(BurstColors.size)], fontSizeSp = 0f,
            angleDeg = rand.nextFloat() * 360f,
            distance = px(12f + rand.nextFloat() * 16f),
            delayFactor = rand.nextFloat() * 0.2f,
            life = 0.8f,
            fall = px(5f + rand.nextFloat() * 9f)
        )
    }
    return Burst(origin, texts, particles, big = false)
}

/**
 * 抽 [n] 个**互不重复**的词。
 *
 * 「加油」按 [CHEER_TOP_P] 的概率优先占一个坑，剩下的从其余词里不重复地抽 ——
 * 这样它在整局里的出现频率约 1/3，而单次烟花里绝不会出现两个「加油」。
 */
internal fun pickWords(n: Int, rand: Random): List<String> {
    val out = mutableListOf<String>()
    val rest = CheerWords.filter { it != CHEER_TOP }.shuffled(rand).toMutableList()
    if (rand.nextFloat() < CHEER_TOP_P && n > 0) out += CHEER_TOP
    while (out.size < n && rest.isNotEmpty()) out += rest.removeAt(0)
    return out.shuffled(rand)
}

/**
 * 画所有在飞的花。**不改任何布局尺寸**：它按自己的画布坐标系往外画，
 * 超出边界也不会被这一层裁（裁不裁只看祖先有没有 clip）。
 *
 * @param windowSize 窗口尺寸。[cardOrigin] 是这张卡在窗口里的左上角 ——
 *   两者合起来用来把飞出去的落点**夹回屏幕内**（需求：超出屏幕就限制，而不是丢掉）。
 */
@Composable
internal fun FireworksOverlay(
    bursts: List<LiveBurst>,
    measurer: TextMeasurer,
    windowSize: IntSize,
    cardOrigin: Offset,
    modifier: Modifier = Modifier
) {
    // ⚠️ **不要在这里提前返回**。这个 Canvas 上挂着 `onGloballyPositioned`，
    // 调用方靠它拿「覆盖层在 root 里的位置」来换算烟花起点。一旦没有烟花就整块不 compose，
    // 那个回调永远不触发，起点就按「覆盖层在左上角」算 —— 烟花会画到卡片外面去。
    // 实测过：起点偏出约 2300px，等于从来没放过。
    Canvas(modifier) {
        bursts.forEach { live -> drawBurst(live, measurer, windowSize, cardOrigin) }
    }
}

private fun DrawScope.drawBurst(
    live: LiveBurst,
    measurer: TextMeasurer,
    windowSize: IntSize,
    cardOrigin: Offset
) {
    val t = live.progress.value
    if (t <= 0f || t >= 1f) return
    val spec = live.spec

    /** 把落点夹回屏幕内：先换算到窗口坐标、夹住、再换回来 */
    fun clamp(p: Offset): Offset {
        if (windowSize.width <= 0 || windowSize.height <= 0) return p
        val sx = (cardOrigin.x + p.x).coerceIn(0f, windowSize.width.toFloat())
        val sy = (cardOrigin.y + p.y).coerceIn(0f, windowSize.height.toFloat())
        return Offset(sx - cardOrigin.x, sy - cardOrigin.y)
    }

    spec.particles.forEach { p ->
        val local = ((t - p.delayFactor) / ((1f - p.delayFactor) * p.life)).coerceIn(0f, 1f)
        if (local <= 0f) return@forEach
        val d = p.distance * local
        val a = Math.toRadians(p.angleDeg.toDouble())
        val at = clamp(
            Offset(
                spec.origin.x + (sin(a) * d).toFloat(),
                spec.origin.y - (cos(a) * d).toFloat() + p.fall * local * local
            )
        )
        drawCircle(p.color.copy(alpha = (1f - local) * 0.9f), radius = if (spec.big) 3.0f else 2.2f, center = at)
    }

    spec.texts.forEach { s ->
        val local = ((t - s.delayFactor) / ((1f - s.delayFactor) * s.life)).coerceIn(0f, 1f)
        if (local <= 0f) return@forEach
        val d = s.distance * local
        val a = Math.toRadians(s.angleDeg.toDouble())
        val at = clamp(
            Offset(spec.origin.x + (sin(a) * d).toFloat(), spec.origin.y - (cos(a) * d).toFloat())
        )
        // 边飞边轻微放大：0.8 → 1.1。**不旋转**（需求：保持正向）
        val scale = 0.8f + 0.30f * local
        val layout = measurer.measure(
            text = s.text,
            style = TextStyle(
                fontSize = (s.fontSizeSp * scale).sp,
                fontWeight = FontWeight.SemiBold,
                color = s.color.copy(alpha = (1f - local * local).coerceIn(0f, 1f))
            )
        )
        drawText(layout, topLeft = Offset(at.x - layout.size.width / 2f, at.y - layout.size.height / 2f))
    }
}

/** 一发烟花的动画：匀速扩散 + 渐隐。用 LinearEasing 是因为「扩散感」来自位移本身 */
internal fun burstSpec() = tween<Float>(durationMillis = BURST_MS, easing = LinearEasing)
