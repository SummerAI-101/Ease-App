package com.healthdiary.app.ui.components

import com.healthdiary.app.ui.components.EaseText as Text

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.healthdiary.app.util.Format

/**
 * 全局动效语汇。
 *
 * 分两层：
 * - 数值类（[rememberIntroFloatState] / [RollingNumber]）——默认首帧显示实际值，
 *   可按需启用入场动画，之后的数据变化平滑跟随。
 * - 时间轴类（[rememberEnterProgressState] / [Modifier.enterStagger]）——
 *   一屏里多个元素共用一个 0→1 的进度，各自按 index 取局部窗口。
 */
object Motion {
    /** 数字滚动/扫描的入场时长 */
    const val IntroMs = 320

    /** 同一「身份」内数据刷新时的跟随时长——短一些，别让人等 */
    const val RetargetMs = 160

    /** 群体入场时间轴的总长 */
    const val EnterMs = 280

    /** 每个索引的错开步长 */
    const val StaggerMs = 18

    /**
     * 错开上限。**必须有**：31 根柱子 × 45ms = 1.4s，最后一根要等到用户已经去看别的了。
     * 压在 [EnterMs] 之内，整条时间轴才有「一起出现」的观感。
     */
    const val StaggerCapMs = 90

    val IntroNumber = tween<Float>(IntroMs, easing = FastOutSlowInEasing)
    val Retarget = tween<Float>(RetargetMs, easing = LinearOutSlowInEasing)
    val RetargetMoney = tween<Float>(RetargetMs, easing = LinearOutSlowInEasing)

    /**
     * 共享时间轴**必须线性**。
     * 每项自己加 [easeOutCubic]；整体上再套一次缓动，会把每项的局部窗口二次扭曲，
     * 排在后面的元素曲线会完全变形。
     */
    val EnterClock = tween<Float>(EnterMs, easing = LinearEasing)

    // ---- 卡片/区块的进出场 ----
    val FadeIn = tween<Float>(160, easing = FastOutSlowInEasing)
    val FadeOut = tween<Float>(160, easing = FastOutSlowInEasing)
    val ExpandVert = tween<IntSize>(240, easing = FastOutSlowInEasing)
    val ShrinkVert = tween<IntSize>(180, easing = FastOutSlowInEasing)
}

/** 标准 ease-out，[Modifier.enterStagger] 与自绘动画共用同一个曲线 */
fun easeOutCubic(t: Float): Float {
    val u = 1f - t
    return 1f - u * u * u
}

/** With [animateOnEnter], each new [identity] starts at zero. Updates for the same identity interpolate. */
@Composable
fun rememberIntroFloatState(
    target: Float,
    identity: Any?,
    intro: AnimationSpec<Float> = Motion.IntroNumber,
    retarget: AnimationSpec<Float> = Motion.Retarget,
    animateOnEnter: Boolean = false
): State<Float> {
    val still = motionDisabled()
    val anim = remember(animateOnEnter, identity.takeIf { animateOnEnter }) {
        Animatable(if (animateOnEnter && !still) 0f else target)
    }
    var entering by remember(anim) { mutableStateOf(animateOnEnter && !still) }
    LaunchedEffect(anim, identity, target, still) {
        if (still) {
            anim.snapTo(target)
        } else if (anim.value != target) {
            anim.animateTo(target, if (entering) intro else retarget)
        }
        entering = false
    }
    return if (still) rememberUpdatedState(target) else anim.asState()
}

/** Interpolate values by their record key so a new chart window cannot move values between dates. */
internal class ChartValueFrame<K>(
    private val target: Map<K, Float>,
    private val start: Map<K, Float> = emptyMap(),
    private val fraction: Float = 1f
) {
    val keys: Set<K> get() = target.keys + start.keys

    operator fun get(key: K): Float? {
        val before = start[key]
        val after = target[key]
        if (before == null) return after
        return before + ((after ?: 0f) - before) * fraction
    }
}

@Composable
internal fun <K> rememberChartValues(
    values: Map<K, Float>,
    animateMembership: Boolean = false
): State<ChartValueFrame<K>> {
    val still = motionDisabled()
    val frame = remember { mutableStateOf(ChartValueFrame(values)) }
    LaunchedEffect(values, still, animateMembership) {
        val previous = frame.value
        val keys = if (animateMembership) previous.keys + values.keys else values.keys
        val start = keys.associateWith { previous[it] ?: if (animateMembership) 0f else values.getValue(it) }
        if (!still && start != values) {
            animate(0f, 1f, animationSpec = tween(200, easing = FastOutSlowInEasing)) { fraction, _ ->
                frame.value = ChartValueFrame(values, start, fraction)
            }
        }
        frame.value = ChartValueFrame(values)
    }
    return if (still) rememberUpdatedState(ChartValueFrame(values)) else frame
}

/**
 * 一屏里多个元素共用的入场时间轴（0→1）。
 *
 * 返回值是 [State]，**可以被安全地提到 LazyColumn 父级再往下传**——
 * 传递它本身不读值，只有 `graphicsLayer {}` / `Canvas {}` 里的 deferred read 才会读。
 */
@Composable
fun rememberEnterProgressState(
    identity: Any?,
    durationMs: Int = Motion.EnterMs,
    animateOnEnter: Boolean = false
): State<Float> {
    // 必须线性：每项自己再加缓动，整体再套一层会把各段的局部窗口二次扭曲（同 Motion.EnterClock 的说明）
    val clock = remember(durationMs) { tween<Float>(durationMs, easing = LinearEasing) }
    return rememberIntroFloatState(target = 1f, identity = identity, intro = clock, animateOnEnter = animateOnEnter)
}

/**
 * 按 [index] 错开的入场修饰符。
 *
 * 用 `graphicsLayer` 而不是 `AnimatedVisibility`，这是刻意的：
 * 后者在 LazyColumn 里会把滚出屏幕的行 dispose，滚回来重新组合时**重播**入场，
 * 表现是往上滚每一行都弹一下。这里内容始终组合、始终占位（不改变高度、不扰动滚动），
 * 且滚回来时 [progress] 已经是 1 → 立即完全可见，天然不重播。
 *
 * [minAlpha] 是给「直接压在自定义背景图上的卡片」用的：卡片底色是不透明 surface，
 * alpha 从 0 淡入会透出底下的照片，深色文字压在照片上不可读。
 * 卡片级用 0.65（重位移、轻淡入），卡面之内的列表项才可以给 0。
 */
fun Modifier.enterStagger(
    progress: State<Float>,
    index: Int,
    perMs: Int = Motion.StaggerMs,
    capMs: Int = Motion.StaggerCapMs,
    riseDp: Dp = 0.dp,
    minAlpha: Float = 0f,
    /**
     * 整条时间轴的总长，必须和 [rememberEnterProgressState] 传的时长一致，否则算出来的
     * 局部窗口对不上（会出现「还没轮到就已经动画完了」）。
     *
     * 默认 [Motion.EnterMs] 是首页/计划页那套「一屏卡片慢慢铺开」的节奏；
     * 短列表想要更利落的手感时调小它——注意每一项分到的时长是 `总长 − capMs`，
     * 总长压到 300ms 时每项只剩一百多毫秒，适合「轻快」而不是「铺陈」。
     */
    totalMs: Int = Motion.EnterMs
): Modifier = this.graphicsLayer {
    val delay = (index * perMs).coerceAtMost(capMs).toFloat()
    val span = (totalMs - capMs).toFloat().coerceAtLeast(1f)
    // 在 graphicsLayer 的 lambda 里读 progress.value 是 deferred read，
    // 只失效这一层，不触发父级重组。
    val g = ((progress.value * totalMs - delay) / span).coerceIn(0f, 1f)
    val e = easeOutCubic(g)
    alpha = 1f
    translationY = 0f
}

/**
 * 按压反馈：按下缩到 [pressedScale]，松开弹回。
 *
 * 刻意用 `detectTapGestures` + 手动发 `PressInteraction` 而不是 `Modifier.clickable`：
 * 这些卡片**本身没有点击行为**，挂 `clickable` 会带上水波纹、还会被无障碍读成可点击按钮，
 * 让用户以为点得动。这里只要那一下手感。
 *
 * 关闭系统动画时 [motionDisabled] 会让它直接到位，不会留下"卡在按下去"的状态。
 */
@Composable
fun Modifier.pressScale(
    pressedScale: Float = 0.98f,
    /**
     * 已经挂了 `clickable` 的元素请**把它的 interactionSource 传进来**。
     * 不传的话这里会自己再挂一个 `pointerInput` 去产生按压事件，
     * 和 `clickable` 的手势检测叠在同一节点上会互相抢事件。
     */
    interactionSource: MutableInteractionSource? = null
): Modifier {
    val own = remember { MutableInteractionSource() }
    val interaction = interactionSource ?: own
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
        label = "pressScale"
    )
    val scaled = this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
    if (interactionSource != null) return scaled
    return scaled.pointerInput(Unit) {
        detectTapGestures(
            onPress = { offset ->
                val press = PressInteraction.Press(offset)
                own.emit(press)
                val released = tryAwaitRelease()
                // Release/Cancel 收的是当初那个 Press 对象，不是坐标
                own.emit(
                    if (released) PressInteraction.Release(press)
                    else PressInteraction.Cancel(press)
                )
            }
        )
    }
}

/**
 * 数字滚动。
 *
 * 收目标值 + 格式化函数，而不是收一个目标字符串再反解——三个页面分别用
 * `Format.money`（Double）/ `Format.weight` / `Format.kcal`，字符串反解既有损又浪费。
 *
 * [identity] 故意**不给默认值**：默认成 Unit 会让每个调用点静默变成「每次进入播一次」，
 * 把重播决策藏起来。强制显式传，语义就写在调用处。
 *
 * 符号与颜色请一律用**目标值**判定，只有数字用滚动值：
 * `Format.signedMoney` 在起点输出「¥0.00」还没有负号，中途才变成「−¥」，
 * 拿滚动值取色会让颜色在动画途中突变。
 */
@Composable
fun RollingNumber(
    value: Double,
    identity: Any?,
    formatter: (Double) -> String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    /** 入场延迟：一排数字按 0 / 120 / 240 这样错开滚起来，比一起蹦更有节奏 */
    delayMs: Int = 0,
    compact: Boolean = false,
    animateOnEnter: Boolean = false
) {
    // Float interpolation is decorative; the settled text always uses the exact Double.
    val target = value.toFloat()
    val intro = remember(delayMs) {
        tween<Float>(Motion.IntroMs, delayMillis = delayMs, easing = FastOutSlowInEasing)
    }
    val animated by rememberIntroFloatState(
        target, identity, intro = intro, retarget = Motion.RetargetMoney, animateOnEnter = animateOnEnter
    )

    val shown = if (animated == target) value else animated.toDouble()
    val resolved = if (color == Color.Unspecified) LocalContentColor.current else color

    val numberStyle = if (compact) measuredTextStyle(formatter(value), style, compact = true) else style
    Box(modifier) {
        // 幽灵文本预留宽度。否则数字从 0 滚到 1,168.22 时文本宽度每帧变化，
        // 会让同一 Row 里并列的元素逐帧横移 —— 比动画本身更晃眼。
        Text(
            formatter(value),
            style = numberStyle,
            color = resolved,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.clearAndSetSemantics {}.alpha(0f)
        )
        Text(
            formatter(shown),
            style = numberStyle,
            color = resolved,
            maxLines = 1,
            softWrap = false
        )
    }
}

/** 金额滚动便捷版。`signed = true` 用带符号格式（结余/净额）。 */
@Composable
fun RollingMoney(
    value: Double,
    identity: Any?,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    signed: Boolean = false,
    symbol: String = "¥"
) = RollingNumber(
    value = value,
    identity = identity,
    formatter = { v -> if (signed) Format.signedMoney(v).replace("¥", symbol) else "$symbol${Format.money(v)}" },
    modifier = modifier,
    style = style,
    color = color
)

/**
 * 系统「移除动画」（开发人员选项 / 无障碍）或 Compose Preview 时为 true。
 * Compose **不会**自动尊重这个设置，动画照跑，必须自己查。
 */
@Composable
private fun motionDisabled(): Boolean {
    if (LocalInspectionMode.current || LocalReducedMotion.current) return true
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }
}
