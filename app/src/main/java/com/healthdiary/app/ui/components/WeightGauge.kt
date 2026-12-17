package com.healthdiary.app.ui.components

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.healthdiary.app.data.entity.BodyRecordEntity
import com.healthdiary.app.data.entity.bodyRecordOrder
import com.healthdiary.app.ui.theme.ArcGreenDark
import com.healthdiary.app.ui.theme.ArcInnerGlow
import com.healthdiary.app.ui.theme.ArcGreenLight
import com.healthdiary.app.ui.theme.ArcTrack
import com.healthdiary.app.ui.theme.ArcTrackDark
import com.healthdiary.app.ui.theme.LocalDarkTheme
import com.healthdiary.app.ui.theme.WeightCardFrom
import com.healthdiary.app.ui.theme.WeightCardFromDark
import com.healthdiary.app.ui.theme.WeightCardTo
import com.healthdiary.app.ui.theme.WeightCardToDark
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import com.healthdiary.app.ui.components.CardTone

// ---------------------------------------------------------------------------
// 可调参数
// ---------------------------------------------------------------------------

/**
 * 半圆的**直径**。需求要正圆，宽高都由它推出来，**绝不按卡片宽度横向拉伸**。
 * 屏幕太窄时整条弧等比缩小（见 `GaugeRow`），而不是压扁。
 */
private val ARC_DIAMETER = 150.dp

/** 弧线线宽 */
private val ARC_STROKE = 12.dp

/** 圆点直径 */
private val DOT_SIZE = 18.dp

/** 呼吸光晕最大扩散倍数 */
private const val HALO_MAX_SCALE = 1.5f

/** 呼吸光晕周期（ms） */
private const val HALO_PERIOD_MS = 2000

/** 圆点从左端走到当前位置的时长（ms） */
private const val REVEAL_MS = 1000

/**
 * 里程碑步长（kg）。**改这个数就能改「每减多少放一次大烟花」。**
 */
const val MILESTONE_STEP_KG = 5f

/** 烟花自动触发间隔（ms） */
private const val FIREWORK_INTERVAL_MS = 12_000L

/** 同屏最多几发烟花同时在飞 */
private const val MAX_BURSTS = 3

/** 两侧文字列的最小宽度。低于它数字会挤到省略号，此时宁可把圆画小一点 */
private val SIDE_MIN_WIDTH = 70.dp

/** 半圆两侧为「圆点探出弧端」留的余量 */
private val CANVAS_SIDE_PAD = 16.dp

/**
 * 「减重进度」——首页与体重变化页共用的阶段成果卡。
 *
 * ## 结构
 *
 * ```
 * ● 减重进度                      还差 23.0 kg
 *  127.0     ╭──半圆──╮     100.0
 *   初始      │ 4.0 kg │      目标
 *             ╰ 已减去 ╯
 * 近 7 天 -0.8 kg          预计达成 12月3日
 * ```
 *
 * ## 半圆是**正圆的上半部分**
 *
 * 直径固定 [ARC_DIAMETER]，画布高度 = 半径 + 线宽/2 + 圆点半径 + 光晕余量
 * （由 `GaugeRow` 按这个公式算）。**不按卡片宽度拉伸** —— 撑满宽度画出来的是「扁弧」，
 * 像仪表盘贴纸，不是展示成果的弧。
 *
 * ## 数据
 *
 * 全部按传入值算，**不碰任何表、不改任何既有算法**。多要一份 [weightRecords] 只是为了算
 * 「近 7 天」和「预计达成」这两行字。
 *
 * @param celebrateKey 最近一条体重记录**比上一条低**时的记录签名（`date#id`），否则 null
 * @param milestoneShown 已经放过的最大里程碑（kg，整数）。冷启动靠它**不补放**历史里程碑
 */
@Composable
fun WeightGaugeCard(
    initialWeight: Float,
    currentWeight: Float,
    targetWeight: Float,
    celebrateKey: String?,
    weightRecords: List<BodyRecordEntity> = emptyList(),
    milestoneShown: Int = 0,
    onMilestoneReached: (Int) -> Unit = {},
    title: String = "减重进度",
    onClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dark = LocalDarkTheme.current

    val hasData = initialWeight > 0f && targetWeight > 0f
    val progress = weightProgress(initialWeight, currentWeight, targetWeight)
    val lost = initialWeight - currentWeight
    val remaining = currentWeight - targetWeight

    // 系统「移除动画」：关掉烟花、光晕和入场滚动，直接显示最终状态
    val motionOn = remember {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        }.getOrDefault(1f) > 0f
    }

    // ---- 三道闸：滚出屏幕 / 进后台 / 关了动画，任一成立就全停 ----
    val cfg = LocalConfiguration.current
    val windowSize = remember(cfg) {
        IntSize(
            with(density) { cfg.screenWidthDp.dp.toPx() }.toInt(),
            with(density) { cfg.screenHeightDp.dp.toPx() }.toInt()
        )
    }
    var onScreen by remember { mutableStateOf(true) }
    var cardOrigin by remember { mutableStateOf(Offset.Zero) }
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumed by remember { mutableStateOf(true) }
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) resumed = true
            if (e == Lifecycle.Event.ON_PAUSE) resumed = false
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        resumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }
    val live = motionOn && resumed && onScreen

    // ---- 入场：圆点从左端走到当前位置（约 1 秒，减速）----
    val reveal = remember { Animatable(if (motionOn) 0f else 1f) }
    LaunchedEffect(hasData, motionOn) {
        if (!hasData) return@LaunchedEffect
        if (!motionOn) { reveal.snapTo(1f); return@LaunchedEffect }
        reveal.snapTo(0f)
        reveal.animateTo(1f, tween(durationMillis = REVEAL_MS, easing = FastOutSlowInEasing))
    }

    // ---- 炸开瞬间圆点弹一下 ----
    val pop = remember { Animatable(0f) }
    suspend fun bounce() {
        if (!motionOn) return
        pop.snapTo(0f)
        pop.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
    }

    // ---- 呼吸光晕 ----
    val halo = if (live) {
        rememberInfiniteTransition(label = "halo").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(HALO_PERIOD_MS, easing = LinearEasing), RepeatMode.Restart),
            label = "haloPhase"
        ).value
    } else 1f    // 关动画时取 1 = 光晕收到最小且全透明，等于没有

    // ---- 烟花 ----
    val bursts = remember { mutableStateListOf<LiveBurst>() }
    var gauge by remember { mutableStateOf(GaugeGeom()) }
    var overlayInRoot by remember { mutableStateOf(Offset.Zero) }
    fun fire(big: Boolean) {
        if (!live || !hasData) return
        if (bursts.size >= MAX_BURSTS) return
        // 起点用**圆点此刻的实时位置**：还在入场行走时就点，落点要跟着走到的位置，
        // 不能用最终进度的位置（那一瞬间圆点根本不在那儿）
        val t = (progress * reveal.value).coerceIn(0f, 1f)
        val origin = gauge.dotInOverlay(t, overlayInRoot)
        val b = LiveBurst(
            buildBurst(origin, density.density, big, Random(System.nanoTime()))
        )
        bursts += b
        scope.launch {
            launch { bounce() }
            b.progress.animateTo(1f, burstSpec())
            bursts.remove(b)
        }
    }

    // 入场结束后放第一发，之后每 12 秒一发
    LaunchedEffect(live, hasData, reveal.value) {
        if (!live || !hasData || reveal.value < 1f) return@LaunchedEffect
        fire(big = false)
        while (true) {
            delay(FIREWORK_INTERVAL_MS)
            fire(big = false)
        }
    }

    // ---- 里程碑：跨过新的 5kg 放加强版，每个只放一次 ----
    val milestone = if (hasData) ((lost / MILESTONE_STEP_KG).toInt() * MILESTONE_STEP_KG.toInt()) else 0
    LaunchedEffect(milestone, milestoneShown, live) {
        if (!live || !hasData) return@LaunchedEffect
        if (milestone >= MILESTONE_STEP_KG.toInt() && milestone > milestoneShown) {
            fire(big = true)
            onMilestoneReached(milestone)
        }
    }

    // 记到一条更低的体重时也放一发
    var celebrated by remember { mutableStateOf(celebrateKey) }
    LaunchedEffect(celebrateKey) {
        if (celebrateKey != null && celebrateKey != celebrated) {
            celebrated = celebrateKey
            fire(big = false)
        }
    }

    val cardInteraction = remember { MutableInteractionSource() }
    val green = ArcGreenDark
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val overlayMeasurer = rememberTextMeasurer()

    // 卡片 + 烟花覆盖层是**兄弟**：卡片照旧被自己的圆角裁切，烟花不受影响。
    // ⚠️ `onGloballyPositioned` 必须挂在根 Box 上：它同时供「卡片还在不在屏幕内」那道闸
    // 和烟花的「落点夹回屏幕」用，漏挂的话两件事一起失效
    Box(
        Modifier.onGloballyPositioned { coords ->
            val r = coords.boundsInWindow()
            cardOrigin = r.topLeft
            onScreen = r.bottom > 0f && r.top < windowSize.height
        }
    ) {
        SoftCard(tone = CardTone.Blue, 
            onClick = onClick,
            interactionSource = if (onClick != null) cardInteraction else null,
            modifier = if (onClick != null) {
                Modifier.pressScale(interactionSource = cardInteraction)
            } else Modifier
        ) {
            // ---- ① 头部 ----
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.weight(1f))
                Text(
                    when {
                        !hasData -> "待完善档案"
                        remaining <= 0f -> "已达成目标"
                        else -> "还差 ${Format.weight(remaining)} kg"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = onSurfaceVariant
                )
            }

            Spacer(Modifier.height(10.dp))

            // ---- ② 左：初始 ┊ 中：半圆 ┊ 右：目标（同一行）----
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                // 窄屏时把圆画小（仍然正圆），两边保住 SIDE_MIN_WIDTH 不被挤坏
                val fit = maxWidth - SIDE_MIN_WIDTH * 2 - CANVAS_SIDE_PAD * 2
                val diameter = minOf(ARC_DIAMETER, if (fit > 60.dp) fit else 60.dp)
                GaugeRow(
                    initial = initialWeight,
                    target = targetWeight,
                    hasData = hasData,
                    diameter = diameter,
                    effectiveProgress = if (hasData) progress * reveal.value else 0f,
                    halo = halo,
                    pop = pop.value,
                    dark = dark,
                    geom = gauge,
                    onGeom = { gauge = it },
                    onPos = { gauge = gauge.copy(inRoot = it) },
                    onTapGauge = { if (live && hasData) fire(big = false) }
                )
            }

            Spacer(Modifier.height(6.dp))

            // ---- ③ 底部一行两项 ----
            val change7 = remember(weightRecords) { weightChange7d(weightRecords, DateUtils.today()) }
            val eta = remember(weightRecords, targetWeight, currentWeight) {
                estimateEta(weightRecords, targetWeight, currentWeight, DateUtils.today())
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                Text(
                    "近 7 天 " + when {
                        change7 == null -> "--"
                        // 符号直接来自数据的正负：负数（在降）带 −，正数（在涨）带 +
                        change7 < -0.05f -> "${Format.weight(change7)} kg"
                        change7 > 0.05f -> "+${Format.weight(change7)} kg"
                        else -> "持平"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        change7 == null -> onSurfaceVariant
                        change7 < -0.05f -> green
                        change7 > 0.05f -> Color(0xFFE08A2E)
                        else -> onSurfaceVariant
                    }
                )
                Spacer(Modifier.weight(1f))
                Text(
                    when (eta) {
                        is EtaState.Ok -> "预计达成 ${eta.text}"
                        EtaState.Accumulating -> "数据积累中"
                        EtaState.NotFalling -> "近期体重上升 · 暂无法预计"
                        EtaState.Reached -> "已达成目标"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = onSurfaceVariant,
                    maxLines = 1
                )
            }
        }

        FireworksOverlay(
            bursts = bursts,
            measurer = overlayMeasurer,
            windowSize = windowSize,
            cardOrigin = cardOrigin,
            modifier = Modifier
                .matchParentSize()
                // 覆盖层在 root 里的位置 —— 换算圆点坐标要用它
                .onGloballyPositioned { overlayInRoot = it.positionInRoot() }
        )
    }
}

// ---------------------------------------------------------------------------
// 仪表盘
// ---------------------------------------------------------------------------

/**
 * 半圆的几何。圆心落在画布**底边中点**，半径由直径推出来。
 *
 * 需求指定「角度 = 180° + 进度 × 180°」：180° 在左端、270° 在正上、360° 在右端。
 */
internal data class GaugeGeom(
    val canvasW: Float = 0f,
    val radius: Float = 0f,
    val centerY: Float = 0f,
    /** 这个圆点 Canvas 在 **root** 里的左上角（px）。换算坐标系要用，见 [dotInOverlay] */
    val inRoot: Offset = Offset.Zero
) {
    /** 圆点在**本 Canvas 内**的位置（px） */
    fun dotAt(progress: Float): Offset {
        val a = Math.toRadians((180f + progress.coerceIn(0f, 1f) * 180f).toDouble())
        return Offset(
            canvasW / 2f + radius * cos(a).toFloat(),
            centerY + radius * sin(a).toFloat()
        )
    }

    /**
     * 圆点在**烟花覆盖层**坐标系里的位置（px）。
     *
     * ⚠️ **这一步是必须的，漏了烟花就会整体偏到左上角。**
     * `dotAt` 返回的是「圆点 Canvas 自己的坐标系」里的点（原点在 Canvas 左上角），
     * 而烟花画在一个 `matchParentSize()` 的覆盖层上 —— 那个层的原点是**整张卡**的左上角。
     * 两者之间差着「卡片内边距 + 弧线左边那一列的宽度」。
     *
     * 统一走 root 坐标换算：`Canvas 在 root 的位置 + 点在 Canvas 内的位置 − 覆盖层在 root 的位置`。
     */
    fun dotInOverlay(progress: Float, overlayInRoot: Offset): Offset =
        inRoot + dotAt(progress) - overlayInRoot
}

@Composable
private fun GaugeRow(
    initial: Float,
    target: Float,
    hasData: Boolean,
    diameter: Dp,
    effectiveProgress: Float,
    halo: Float,
    pop: Float,
    dark: Boolean,
    geom: GaugeGeom,
    onGeom: (GaugeGeom) -> Unit,
    onPos: (Offset) -> Unit,
    onTapGauge: () -> Unit
) {
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val onSurface = MaterialTheme.colorScheme.onSurface
    val density = LocalDensity.current

    // 画布高度 = 半径 + 线宽/2 + 圆点半径 + 光晕余量
    val radius = diameter / 2
    val canvasH = radius + ARC_STROKE / 2 + DOT_SIZE / 2 + 10.dp
    val canvasW = diameter + CANVAS_SIDE_PAD * 2

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        SideWeight("初始", if (hasData) initial else 0f, hasData, onSurface, onSurfaceVariant, Modifier.weight(1f))

        Box(
            Modifier
                // ⚠️ padding 必须排在 width/height **之前**（= 外间距）：整块画布被抬高 14dp，
                // 让两侧数字的**基线**正好落在半圆底边（弧两端的水平线）上。
                // 写在 size 之后就成了内缩，画布本身会被压矮，圆心和半径全跟着错
                .padding(bottom = 14.dp)
                .width(canvasW)
                .height(canvasH)
                // 点圆点或弧线放一发。它会吃掉这一块的点击，所以这里点不会跳详情页
                .pointerInput(hasData) { detectTapGestures(onTap = { onTapGauge() }) }
                .onSizeChanged {
                    // 半径 = 直径/2（不是 canvasW/2）——canvasW 里含两侧给圆点探出的余量
                    onGeom(
                        GaugeGeom(
                            canvasW = it.width.toFloat(),
                            radius = with(density) { radius.toPx() },
                            centerY = it.height.toFloat()
                        )
                    )
                }
                .onGloballyPositioned { pos ->
                    // 位置和尺寸分开上报：onSizeChanged 只在尺寸变时触发，位置会随滚动变
                    onPos(pos.positionInRoot())
                }
        ) {
            // ---- 半球光晕（在弧线**之下**）----
            // ⚠️ 必须包一层 Offscreen：底边那个「渐隐到透明」的遮罩是 DstIn，
            // 它只对**同一个图层内**已经画好的像素生效。不隔离的话会把整张卡的背景也啃掉
            Box(
                Modifier
                    .matchParentSize()
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            ) {
                Canvas(Modifier.fillMaxSize()) { drawInnerGlow(dark) }
                Canvas(Modifier.fillMaxSize()) {
                    // 最下面 25% 渐隐到全透明，消掉「半球底边是一条直线」的硬边
                    val inner = innerRadius(size.width)
                    if (inner > 0f) {
                        val stop = ((size.height - inner * 0.25f) / size.height).coerceIn(0f, 1f)
                        drawRect(
                            brush = Brush.verticalGradient(
                                0f to Color.Black, stop to Color.Black, 1f to Color.Transparent,
                                startY = 0f, endY = size.height
                            ),
                            blendMode = BlendMode.DstIn
                        )
                    }
                }
            }

            Canvas(Modifier.fillMaxSize()) {
                drawSemi(effectiveProgress, halo, pop, dark)
            }
            // 半圆内居中：已减 + 「已减去 (kg)」，落在半圆底边附近，不压弧线
            Column(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    // 「已减」= (初始 − 目标) × 进度；乘上入场进度就是它从 0 滚上来的中间值。
                    // effectiveProgress 已经含了 reveal，所以这里天然和圆点/绿弧同一个节奏。
                    // 关动画时 reveal 直接是 1，不需要第二条分支
                    Text(
                        if (hasData) Format.weight((initial - target) * effectiveProgress) else "--",
                        style = MaterialTheme.typography.headlineSmall
                            .copy(fontSize = 30.sp, fontWeight = FontWeight.SemiBold),
                        color = ArcGreenDark
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        "kg",
                        style = MaterialTheme.typography.labelSmall,
                        color = onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
                Text(
                    "已减去 (kg)",
                    style = MaterialTheme.typography.labelSmall,
                    color = onSurfaceVariant
                )
            }
        }

        SideWeight("目标", if (hasData) target else 0f, hasData, onSurface, onSurfaceVariant, Modifier.weight(1f))
    }
}

/** 弧线两侧的体重：数字（24sp 粗体深灰）+ 下方小字标签 */
@Composable
private fun SideWeight(
    label: String,
    value: Float,
    hasData: Boolean,
    valueColor: Color,
    labelColor: Color,
    modifier: Modifier
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            if (hasData) Format.weight(value) else "--",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = labelColor)
    }
}

/** 弧线内侧的可用半径（扣掉半个线宽，保证光晕**不盖住弧线**） */
private fun innerRadius(canvasW: Float): Float {
    val r = (canvasW - CANVAS_SIDE_PAD.value * 2f) / 2f
    return r - ARC_STROKE.value / 2f
}

/**
 * 半球光晕：从圆心（#CFF0DC，透明度按明暗模式）**径向**渐到边缘透明，只画在弦以上。
 *
 * 底边的渐隐不在这里做 —— 那是 GaugeRow 里单独一层 DstIn 遮罩的活。
 */
private fun DrawScope.drawInnerGlow(dark: Boolean) {
    val pad = CANVAS_SIDE_PAD.toPx()
    val r = (size.width - pad * 2) / 2f - ARC_STROKE.toPx() / 2f
    if (r <= 0f) return
    val cx = size.width / 2f
    val cy = size.height
    val alpha = if (dark) 0.25f else 0.6f
    // 只保留弦以上：不加这个裁剪，圆的下半部分会漏到卡片上
    clipRect(0f, 0f, size.width, cy) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(ArcInnerGlow.copy(alpha = alpha), Color.Transparent),
                center = Offset(cx, cy),
                radius = r
            ),
            radius = r,
            center = Offset(cx, cy)
        )
    }
}

/**
 * 画半圆。中心在画布底边中点，半径 = (宽 − 两侧余量) / 2。
 *
 * ⚠️ 半径是从**宽度**推的，但宽高的关系由调用方保证（canvasW = 直径 + 余量、canvasH 按公式算），
 * 所以画出来一定是正圆的上半部分，不会随卡片宽度变成椭圆。
 */
private fun DrawScope.drawSemi(progress: Float, halo: Float, pop: Float, dark: Boolean) {
    val stroke = ARC_STROKE.toPx()
    val pad = CANVAS_SIDE_PAD.toPx()
    val r = (size.width - pad * 2) / 2f
    val cx = size.width / 2f
    val cy = size.height
    if (r <= 0f) return

    val topLeft = Offset(cx - r, cy - r)
    val ovalSize = Size(r * 2f, r * 2f)
    val trackColor = if (dark) ArcTrackDark else ArcTrack

    // （内侧那层光晕不在这里画：它是独立的一层，要包 Offscreen 做 DstIn 渐隐，见 GaugeRow）

    // 底轨
    drawArc(
        color = trackColor,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = topLeft,
        size = ovalSize,
        style = Stroke(width = stroke, cap = StrokeCap.Round)
    )

    val t = progress.coerceIn(0f, 1f)
    // 已完成部分：浅绿 → 深绿，和底轨拉开
    if (t > 0.001f) {
        drawArc(
            brush = Brush.linearGradient(
                colors = listOf(ArcGreenLight, ArcGreenDark),
                start = Offset(cx - r, cy),
                end = Offset(cx + r, cy)
            ),
            startAngle = 180f,
            sweepAngle = 180f * t,
            useCenter = false,
            topLeft = topLeft,
            size = ovalSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
    }

    // ---- 圆点 ----
    val a = Math.toRadians((180f + t * 180f).toDouble())
    val dot = Offset(cx + r * cos(a).toFloat(), cy + r * sin(a).toFloat())
    val dotR = DOT_SIZE.toPx() / 2f * (1f + 0.30f * pop)

    // 呼吸光晕：最大 1.5 倍、透明度很低。画在文字**之前**，所以压不住任何字
    if (halo < 1f) {
        drawCircle(
            color = ArcGreenDark.copy(alpha = 0.16f * (1f - halo)),
            radius = dotR * (1f + (HALO_MAX_SCALE - 1f) * halo),
            center = dot
        )
    }
    drawCircle(Color.Black.copy(alpha = 0.12f), dotR + 1.5f, dot + Offset(0f, 1.5f))
    drawCircle(Color.White, dotR + 3.dp.toPx(), dot)
    drawCircle(
        Brush.linearGradient(
            colors = listOf(ArcGreenLight, ArcGreenDark),
            start = dot - Offset(dotR, dotR),
            end = dot + Offset(dotR, dotR)
        ),
        dotR,
        dot
    )
}

// ---------------------------------------------------------------------------
// 纯计算（可单测）
// ---------------------------------------------------------------------------

/** 进度 = 已减 ÷ (初始 − 目标)，限制在 0..1。初始不大于目标时返回 0（无意义） */
internal fun weightProgress(initial: Float, current: Float, target: Float): Float =
    if (initial > target) ((initial - current) / (initial - target)).coerceIn(0f, 1f) else 0f

/**
 * 近 7 天的**体重变化**（**负数 = 在降**）。和「7 天前那条记录」比。
 *
 * 7 天前没有记录（刚开始记）时返回 null —— 那时拿最早一条凑数会算出一个
 * 看起来很确定、实际上只反映一两天的假趋势。
 *
 * ⚠️ 符号约定：**变化量 = 最新 − 更早**，所以降是负、涨是正。
 * 这和界面上显示的方向一致（"-0.8 kg" 绿色）。
 */
internal fun weightChange7d(records: List<BodyRecordEntity>, today: String): Float? {
    val past = records.filter { it.date <= today }.sortedWith(bodyRecordOrder)
    if (past.isEmpty()) return null
    val base = past.lastOrNull { it.date <= DateUtils.addDays(today, -7) } ?: return null
    val latest = past.last()
    if (latest.date == base.date) return null
    return latest.weightKg - base.weightKg
}

/**
 * 最近 14 天的**平均每天体重变化**（负数 = 在降）。
 *
 * 窗口内不足两条、或跨度不足 7 天时返回 null。
 */
internal fun avgDailyChange14d(records: List<BodyRecordEntity>, today: String): Float? {
    val cutoff = DateUtils.addDays(today, -14)
    val win = records.filter { it.date in cutoff..today }.sortedWith(bodyRecordOrder)
    if (win.size < 2) return null
    val days = DateUtils.daysBetween(win.first().date, win.last().date)
    if (days < 7) return null
    return (win.last().weightKg - win.first().weightKg) / days
}

/** 「预计达成」的四种结果 */
internal sealed interface EtaState {
    /** 能算出来：值是「12月3日」这种成品文案 */
    data class Ok(val text: String, val days: Int = 0) : EtaState

    /** 记录不足 7 天，还看不出趋势 */
    data object Accumulating : EtaState

    /** 体重在上升或持平 —— **绝不给日期** */
    data object NotFalling : EtaState

    /** 已经到目标了 */
    data object Reached : EtaState
}

/**
 * 预计达成日。
 *
 * 需求把门槛说得很死：**只有「近 7 天在降」且「14 天平均速度也在降」时才给日期**。
 * 只要有一个不是在降，就给「近期体重上升，暂无法预计」——按一个正在反弹的速度外推，
 * 会得到一个越来越远的日期，那不是在预测，是在拿趋势开玩笑。
 */
internal fun estimateEta(
    records: List<BodyRecordEntity>,
    target: Float,
    current: Float,
    today: String
): EtaState {
    if (target <= 0f) return EtaState.Accumulating
    if (current <= target) return EtaState.Reached

    val c7 = weightChange7d(records, today) ?: return EtaState.Accumulating
    val rate = avgDailyChange14d(records, today) ?: return EtaState.Accumulating
    if (c7 >= 0f || rate >= 0f) return EtaState.NotFalling

    // rate 是负数（在降），remain 是还要减的量，两者都取绝对值得天数
    val days = ceil((current - target) / -rate).toInt().coerceIn(0, 3650)
    return EtaState.Ok(DateUtils.display(DateUtils.addDays(today, days)), days)
}
