package com.healthdiary.app.ui.expenses

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import com.healthdiary.app.ui.components.EaseLazyRow as LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.healthdiary.app.R
import com.healthdiary.app.data.ExpenseCurrency
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.LocalReducedMotion
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

internal val CashDenomination.artRes: Int get() = when (this) {
    CashDenomination.YUAN_100 -> R.drawable.rmb_100
    CashDenomination.YUAN_50 -> R.drawable.rmb_50
    CashDenomination.YUAN_20 -> R.drawable.rmb_20
    CashDenomination.YUAN_10 -> R.drawable.rmb_10
    CashDenomination.YUAN_5 -> R.drawable.rmb_5
    CashDenomination.YUAN_1 -> R.drawable.rmb_1
    CashDenomination.COIN_1 -> R.drawable.rmb_coin_1
    CashDenomination.JIAO_5 -> R.drawable.rmb_coin_5jiao
    CashDenomination.JIAO_1 -> R.drawable.rmb_coin_1jiao
    CashDenomination.FEN_5 -> R.drawable.rmb_coin_5fen
    CashDenomination.FEN_2 -> R.drawable.rmb_coin_2fen
    CashDenomination.FEN_1 -> R.drawable.rmb_coin_1fen
    CashDenomination.USD_100 -> R.drawable.usd_100
    CashDenomination.USD_50 -> R.drawable.usd_50
    CashDenomination.USD_20 -> R.drawable.usd_20
    CashDenomination.USD_10 -> R.drawable.usd_10
    CashDenomination.USD_5 -> R.drawable.usd_5
    CashDenomination.USD_2 -> R.drawable.usd_2
    CashDenomination.USD_1 -> R.drawable.usd_1
    CashDenomination.USD_COIN_1 -> R.drawable.usd_coin_1dollar
    CashDenomination.CENT_50 -> R.drawable.usd_coin_50cent
    CashDenomination.CENT_25 -> R.drawable.usd_coin_25cent
    CashDenomination.CENT_10 -> R.drawable.usd_coin_10cent
    CashDenomination.CENT_5 -> R.drawable.usd_coin_5cent
    CashDenomination.CENT_1 -> R.drawable.usd_coin_1cent
    CashDenomination.EUR_500 -> R.drawable.eur_500
    CashDenomination.EUR_200 -> R.drawable.eur_200
    CashDenomination.EUR_100 -> R.drawable.eur_100
    CashDenomination.EUR_50 -> R.drawable.eur_50
    CashDenomination.EUR_20 -> R.drawable.eur_20
    CashDenomination.EUR_10 -> R.drawable.eur_10
    CashDenomination.EUR_5 -> R.drawable.eur_5
    CashDenomination.EUR_COIN_2 -> R.drawable.eur_coin_2
    CashDenomination.EUR_COIN_1 -> R.drawable.eur_coin_1
    CashDenomination.EUR_COIN_50CENT -> R.drawable.eur_coin_50cent
    CashDenomination.EUR_COIN_20CENT -> R.drawable.eur_coin_20cent
    CashDenomination.EUR_COIN_10CENT -> R.drawable.eur_coin_10cent
    CashDenomination.EUR_COIN_5CENT -> R.drawable.eur_coin_5cent
    CashDenomination.EUR_COIN_2CENT -> R.drawable.eur_coin_2cent
    CashDenomination.EUR_COIN_1CENT -> R.drawable.eur_coin_1cent
    CashDenomination.JPY_10000 -> R.drawable.jpy_10000
    CashDenomination.JPY_5000 -> R.drawable.jpy_5000
    CashDenomination.JPY_2000 -> R.drawable.jpy_2000
    CashDenomination.JPY_1000 -> R.drawable.jpy_1000
    CashDenomination.JPY_COIN_500 -> R.drawable.jpy_coin_500
    CashDenomination.JPY_COIN_100 -> R.drawable.jpy_coin_100
    CashDenomination.JPY_COIN_50 -> R.drawable.jpy_coin_50
    CashDenomination.JPY_COIN_10 -> R.drawable.jpy_coin_10
    CashDenomination.JPY_COIN_5 -> R.drawable.jpy_coin_5
    CashDenomination.JPY_COIN_1 -> R.drawable.jpy_coin_1
}

private val CashDenomination.coinRelativeScale: Float get() = when (this) {
    CashDenomination.COIN_1,
    CashDenomination.USD_COIN_1,
    CashDenomination.CENT_50,
    CashDenomination.EUR_COIN_2,
    CashDenomination.JPY_COIN_500 -> 1.06f

    CashDenomination.JIAO_5,
    CashDenomination.CENT_25,
    CashDenomination.EUR_COIN_1,
    CashDenomination.EUR_COIN_50CENT,
    CashDenomination.JPY_COIN_100 -> 1.00f

    CashDenomination.CENT_5,
    CashDenomination.EUR_COIN_20CENT,
    CashDenomination.JPY_COIN_50,
    CashDenomination.JPY_COIN_10 -> 0.94f

    CashDenomination.JIAO_1,
    CashDenomination.CENT_10,
    CashDenomination.EUR_COIN_10CENT,
    CashDenomination.EUR_COIN_5CENT,
    CashDenomination.JPY_COIN_5 -> 0.90f

    else -> 0.86f
}

private data class CoinWaveSignal(
    val denomination: CashDenomination?,
    val copyIndex: Int?,
    val seq: Int
)

/**
 * 纸币逐张接力波纹信号：
 * - [originIndex] 表示波纹从哪一张纸币向外扩散（点哪张就从哪张起波，点空白处从左到右接力）；
 * - [seq] 每次点击递增，触发每一张纸币各自独立按相位延迟弹出、倾摆、闪光并弹性回落！
 */
private data class NoteRiffleSignal(
    val originIndex: Int,
    val seq: Int
)

/**
 * 顺滑连续「手牌弧扇」纸币 + 下方整齐硬币 + 每张纸币独立可玩交互：
 *
 * 视觉构图：
 * - **纸币连续单弧手牌扇**：告别生硬“左右兔耳 + 中间硬压一张”的割裂感，所有纸币按面值从小到大
 *   沿同一条流畅圆弧从左到右展开，**最大面额（如 100 元）稳居最右前最顶层，图案与数字 100% 完整无遮挡**；
 * - **硬币保持下方整齐一行**：居中排布、独立清晰、2D 正圆抛旋 + 金环涟漪 + 弹性落地。
 *
 * 每张纸币都活起来的交互（账本页 / 记一笔 / 快捷记账弹窗全支持）：
 * 1. **点击任意纸币**：被点的那张立即高高沿自身角度抽出闪光，并触发**所有纸币按距离逐张接力弹跳波浪**（唰唰唰像真点钞一样每张都在动！）；
 * 2. **手指横向滑过纸币扇**：像用拇指拨过一叠真钞/扑克牌，**手指划到哪一张，哪一张立刻单独抽起放大、相邻纸币顺势轻让并带轻微震感**，松手丝滑归位；
 * 3. **点击下方迷你图例**：多张纸币原地扇形大展开最多 5 张，硬币图例触发该面额全部硬币接力叮当抛跳。
 */
@Composable
internal fun ExpenseCashVisual(
    amount: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    height: Dp = if (compact) 204.dp else 218.dp,
    currency: ExpenseCurrency = LocalExpenseCurrency.current,
    editor: Boolean = false,
    showChips: Boolean = true,
    interactive: Boolean = height >= 76.dp
) {
    val groups = remember(amount, currency) { cashBreakdown(amount, currency) }
    val description = if (groups.isEmpty()) {
        if (compact) "这个月还没有支出" else "尚未输入金额"
    } else {
        groups.joinToString("，") {
            "${it.denomination.label}${it.count}${if (it.denomination.coin) "枚" else "张"}"
        }
    }

    val haptic = LocalHapticFeedback.current
    val reduced = LocalReducedMotion.current
    val density = LocalDensity.current
    val tight = height < 120.dp
    val canInteract = interactive && groups.isNotEmpty()
    val primary = MaterialTheme.colorScheme.primary

    var expandedNote by remember(currency) { mutableStateOf<CashDenomination?>(null) }
    var liftedPiece by remember(currency) { mutableStateOf<Pair<CashDenomination, Int>?>(null) }
    var coinWave by remember { mutableStateOf(CoinWaveSignal(null, null, 0)) }
    var noteRiffle by remember { mutableStateOf(NoteRiffleSignal(0, 0)) }
    // 手指横向划过扇面时，实时命中的那一张纸币序号（每划过一张就单独抽起 + 震动反馈！）
    var scrubbedNoteIdx by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(groups) {
        if (expandedNote != null && groups.none { it.denomination == expandedNote }) {
            expandedNote = null
        }
        liftedPiece = null
        scrubbedNoteIdx = null
        coinWave = CoinWaveSignal(null, null, 0)
        noteRiffle = NoteRiffleSignal(0, 0)
    }

    Column(
        modifier.semantics(mergeDescendants = true) { contentDescription = description },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .height(height)
        ) {
            val stageWidth = maxWidth
            val stageHeight = maxHeight

            val placements = remember(groups, stageWidth, stageHeight, editor, tight, expandedNote, liftedPiece) {
                arrangePokerFanCash(
                    groups = groups,
                    width = stageWidth,
                    height = stageHeight,
                    editor = editor,
                    tight = tight,
                    expandedNote = expandedNote,
                    liftedPiece = liftedPiece
                )
            }
            val activeNoteList = remember(placements) {
                placements.entries
                    .filter { !it.key.first.coin }
                    .sortedBy { it.value.seqIndex }
            }

            // 整块舞台手势层：横向滑过 = 拇指逐张拨钞（划到哪张哪张抽出！）；轻点空白 = 全员逐张点钞波浪 + 硬币叮当！
            Box(
                Modifier
                    .fillMaxSize()
                    .then(
                        if (canInteract && !reduced && activeNoteList.isNotEmpty()) {
                            Modifier.pointerInput(activeNoteList) {
                                fun pickNoteIndexAt(xPx: Float): Int? {
                                    if (activeNoteList.isEmpty()) return null
                                    val xDp = with(density) { xPx.toDp() }
                                    return activeNoteList.minByOrNull { (_, p) ->
                                        abs((p.x + p.width / 2f - xDp).value)
                                    }?.value?.seqIndex
                                }
                                detectHorizontalDragGestures(
                                    onDragStart = { offset ->
                                        val hit = pickNoteIndexAt(offset.x)
                                        if (hit != scrubbedNoteIdx) {
                                            scrubbedNoteIdx = hit
                                            if (hit != null) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                        }
                                    },
                                    onDragEnd = { scrubbedNoteIdx = null },
                                    onDragCancel = { scrubbedNoteIdx = null },
                                    onHorizontalDrag = { change, _ ->
                                        change.consume()
                                        val hit = pickNoteIndexAt(change.position.x)
                                        if (hit != scrubbedNoteIdx) {
                                            scrubbedNoteIdx = hit
                                            if (hit != null) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                        }
                                    }
                                )
                            }
                        } else Modifier
                    )
                    .clickable(
                        enabled = canInteract,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (expandedNote != null || liftedPiece != null) {
                            expandedNote = null
                            liftedPiece = null
                        } else if (!reduced) {
                            noteRiffle = NoteRiffleSignal(originIndex = 0, seq = noteRiffle.seq + 1)
                            if (groups.any { it.denomination.coin }) {
                                coinWave = CoinWaveSignal(null, null, coinWave.seq + 1)
                            }
                        }
                    }
            ) {
                if (groups.isEmpty()) {
                    Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier
                                .size(100.dp, 52.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(primary.copy(alpha = .07f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                currency.symbol,
                                style = MaterialTheme.typography.headlineSmall,
                                color = primary.copy(alpha = .35f)
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            if (compact) "这个月还没有支出" else "输入金额，看看它的模样",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                val denominations = remember(currency) { CashDenomination.entries.filter { it.currency == currency } }
                denominations.forEach { denomination ->
                    val maxCopies = if (denomination.coin) 6 else MAX_FAN_COPIES_PER_NOTE
                    repeat(maxCopies) { copy ->
                        val identity = denomination to copy
                        key(identity) {
                            CashPiece(
                                denomination = denomination,
                                copyIndex = copy,
                                placement = placements[identity],
                                canInteract = canInteract,
                                tight = tight,
                                scrubbedNoteIdx = scrubbedNoteIdx,
                                noteRiffle = noteRiffle,
                                coinWave = coinWave,
                                onTap = {
                                    if (!canInteract) return@CashPiece
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (denomination.coin) {
                                        if (expandedNote != null) {
                                            expandedNote = null
                                            liftedPiece = null
                                        }
                                        if (!reduced) {
                                            coinWave = CoinWaveSignal(denomination, copy, coinWave.seq + 1)
                                        }
                                    } else {
                                        val tappedIdx = placements[identity]?.seqIndex ?: 0
                                        if (expandedNote == denomination) {
                                            if (liftedPiece == identity) {
                                                expandedNote = null
                                                liftedPiece = null
                                            } else {
                                                liftedPiece = identity
                                                if (!reduced) {
                                                    noteRiffle = NoteRiffleSignal(tappedIdx, noteRiffle.seq + 1)
                                                }
                                            }
                                        } else {
                                            // 点击任意一张纸币：从这张出发向两侧接力波浪，每张纸币独立抽出弹跳闪光！
                                            liftedPiece = if (liftedPiece == identity) null else identity
                                            if (!reduced) {
                                                noteRiffle = NoteRiffleSignal(tappedIdx, noteRiffle.seq + 1)
                                            }
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        // 迷你真钞/硬币缩略图图例行（点击多张纸币展开手扇，点击硬币全员接力叮当跳）
        if (showChips && groups.isNotEmpty()) {
            val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
            LazyRow(
                Modifier.padding(top = if (tight) 2.dp else 5.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
                contentPadding = PaddingValues(horizontal = 4.dp)
            ) {
                items(groups, key = { it.denomination.name }) { group ->
                    val active = expandedNote == group.denomination
                    val chipBg by animateColorAsState(
                        targetValue = if (active) primary.copy(alpha = 0.13f) else Color.Transparent,
                        animationSpec = tween(150),
                        label = "cashLegendBg"
                    )
                    val chipBorder by animateColorAsState(
                        targetValue = if (active) primary.copy(alpha = 0.42f) else Color.Transparent,
                        animationSpec = tween(150),
                        label = "cashLegendBorder"
                    )
                    val textColor by animateColorAsState(
                        targetValue = if (active) primary else onSurfaceVariant,
                        animationSpec = tween(150),
                        label = "cashLegendText"
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(chipBg)
                            .border(0.75.dp, chipBorder, RoundedCornerShape(8.dp))
                            .clickable(
                                enabled = canInteract,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (group.denomination.coin) {
                                    expandedNote = null
                                    liftedPiece = null
                                    if (!reduced) {
                                        coinWave = CoinWaveSignal(group.denomination, null, coinWave.seq + 1)
                                    }
                                } else if (group.count >= 2L) {
                                    val next = if (active) null else group.denomination
                                    expandedNote = next
                                    liftedPiece = null
                                    if (!reduced) {
                                        noteRiffle = NoteRiffleSignal(0, noteRiffle.seq + 1)
                                    }
                                } else {
                                    expandedNote = null
                                    liftedPiece = null
                                    if (!reduced) {
                                        noteRiffle = NoteRiffleSignal(0, noteRiffle.seq + 1)
                                    }
                                }
                            }
                            .padding(horizontal = 4.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        val isCoin = group.denomination.coin
                        Image(
                            painter = painterResource(group.denomination.artRes),
                            contentDescription = group.denomination.label,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(
                                width = if (isCoin) 14.dp else 23.dp,
                                height = if (isCoin) 14.dp else 13.dp
                            )
                        )
                        Text(
                            "×${group.count}",
                            fontSize = 11.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            color = textColor
                        )
                    }
                }
            }
        }
    }
}

private data class CashPlacement(
    val x: Dp,
    val y: Dp,
    val width: Dp,
    val height: Dp,
    val angle: Float,
    val order: Int,
    val delayMillis: Long,
    val enterOffsetX: Dp = 0.dp,
    val alpha: Float = 1f,
    val scale: Float = 1f,
    val seqIndex: Int = 0
)

/**
 * 连续流畅的「手牌圆弧单扇」纸币排版 + 下方整齐单行硬币：
 * - 所有纸币沿**同一条顺滑圆弧**从小到大（左→右）自然扇展，绝无“左右兔耳 + 中间盖一张”的割裂感；
 * - 最大面额（如 100 元）稳居最右前顶层，图案与数字 100% 完整无遮挡，左侧依次露出小面额丰富色彩；
 * - 整把纸币扇严格水平居中于屏幕，重心稳、线条顺、比例舒展。
 */
private fun arrangePokerFanCash(
    groups: List<CashGroup>,
    width: Dp,
    height: Dp,
    editor: Boolean,
    tight: Boolean,
    expandedNote: CashDenomination?,
    liftedPiece: Pair<CashDenomination, Int>?
): Map<Pair<CashDenomination, Int>, CashPlacement> {
    if (groups.isEmpty()) return emptyMap()
    val (coins, notes) = groups.partition { it.denomination.coin }
    val noteRatio = when (groups.first().denomination.currency) {
        ExpenseCurrency.USD -> .44f
        ExpenseCurrency.JPY -> .48f
        else -> .535f
    }

    val hasCoins = coins.isNotEmpty()
    val hasNotes = notes.isNotEmpty()
    val focusGroup = expandedNote?.let { target -> notes.firstOrNull { it.denomination == target } }

    val coinReserve = when {
        !hasCoins -> 0.dp
        !hasNotes -> height
        tight -> 24.dp
        editor -> 32.dp
        else -> 38.dp
    }
    val noteZoneH = (height - coinReserve).coerceAtLeast(if (hasNotes) 40.dp else 0.dp)
    val plannedFanCards = rememberNoteFanPreview(notes, focusGroup, tight)
    val denseScale = when {
        plannedFanCards >= 12 -> 0.90f
        plannedFanCards >= 9 -> 0.95f
        else -> 1f
    }
    val noteWidth = if (!hasNotes) 0.dp else (minOf(
        width * (if (tight) .47f else .54f),
        if (tight) 134.dp else if (editor) 178.dp else 194.dp,
        (noteZoneH - (if (tight) 8.dp else 22.dp)) / (noteRatio + .10f)
    ) * denseScale).coerceAtLeast(36.dp)
    val noteHeight = noteWidth * noteRatio
    val noteTop = ((noteZoneH - noteHeight) / 2f).coerceAtLeast(if (tight) 4.dp else 10.dp)
    val centerX = (width - noteWidth) / 2f
    val maxHalfX = ((width - noteWidth) * 0.5f - (if (tight) 6.dp else 10.dp)).coerceAtLeast(0.dp)

    return buildMap {
        // ── 1. 纸币：流畅统一的连续手牌扇面（随金额饱满展开，超大额在合理上限封顶） ──
        if (focusGroup != null) {
            val others = notes.filter { it.denomination != focusGroup.denomination }.reversed()
            others.forEachIndexed { idx, group ->
                val side = if (idx % 2 == 0) -1f else 1f
                put(
                    group.denomination to 0,
                    CashPlacement(
                        x = centerX + minOf(maxHalfX, if (tight) 34.dp else 54.dp) * side,
                        y = noteTop - 2.dp,
                        width = noteWidth,
                        height = noteHeight,
                        angle = side * 12f,
                        order = idx,
                        delayMillis = 0L,
                        alpha = 0.20f,
                        scale = 0.85f,
                        seqIndex = -10 - idx
                    )
                )
            }
            val fanCap = if (tight) 9L else MAX_EXPANDED_NOTE_COPIES.toLong()
            val fanCount = minOf(focusGroup.count, fanCap).toInt().coerceAtLeast(1)
            val fanSpread = minOf(
                maxHalfX,
                (when {
                    fanCount <= 2 -> 32.dp
                    fanCount == 3 -> 46.dp
                    fanCount == 4 -> 56.dp
                    fanCount <= 6 -> 68.dp
                    fanCount <= 8 -> 80.dp
                    fanCount <= 10 -> 92.dp
                    else -> 102.dp
                }) * (if (tight) 0.76f else 1f)
            )
            val maxAngle = (when {
                fanCount <= 2 -> 9f
                fanCount == 3 -> 13f
                fanCount == 4 -> 16f
                fanCount <= 6 -> 19f
                fanCount <= 8 -> 22f
                fanCount <= 10 -> 25f
                else -> 27.5f
            }) * (if (tight) 0.80f else 1f)
            val stepDelay = if (fanCount >= 9) 12L else 18L
            repeat(fanCount) { copy ->
                val id = focusGroup.denomination to copy
                val t = if (fanCount <= 1) 0f else (2f * copy / (fanCount - 1) - 1f)
                val angle = t * maxAngle
                val lifted = liftedPiece == id
                val rad = angle * PI / 180.0
                val pull = if (lifted) (if (tight) 11.dp else 18.dp) else 0.dp
                put(
                    id,
                    CashPlacement(
                        x = centerX + fanSpread * t + pull * sin(rad).toFloat(),
                        y = noteTop + (if (tight) 5.dp else 11.dp) * (t * t) - pull * cos(rad).toFloat(),
                        width = noteWidth,
                        height = noteHeight,
                        angle = angle,
                        order = if (lifted) 55 else 20 + copy * 2,
                        delayMillis = copy * stepDelay,
                        alpha = 1f,
                        scale = if (lifted) 1.05f else 1f,
                        seqIndex = copy
                    )
                )
            }
        } else if (hasNotes) {
            val fanCards = planNoteFanCopies(notes, tight)

            val n = fanCards.size
            if (n == 1) {
                val id = fanCards.first()
                val lifted = liftedPiece == id
                put(
                    id,
                    CashPlacement(
                        x = centerX,
                        y = noteTop - (if (lifted) 10.dp else 0.dp),
                        width = noteWidth,
                        height = noteHeight,
                        angle = 0f,
                        order = 16,
                        delayMillis = 0L,
                        scale = if (lifted) 1.04f else 1f,
                        seqIndex = 0
                    )
                )
            } else {
                val halfSpread = minOf(
                    maxHalfX,
                    (when {
                        n <= 2 -> 24.dp
                        n == 3 -> 38.dp
                        n == 4 -> 48.dp
                        n == 5 -> 56.dp
                        n == 6 -> 64.dp
                        n <= 8 -> 76.dp
                        n <= 10 -> 88.dp
                        n <= 12 -> 98.dp
                        else -> 106.dp
                    }) * (if (tight) 0.78f else 1f)
                )
                val maxDeg = (when {
                    n <= 2 -> 7.0f
                    n == 3 -> 10.5f
                    n == 4 -> 13.0f
                    n == 5 -> 15.0f
                    n == 6 -> 17.0f
                    n <= 8 -> 20.0f
                    n <= 10 -> 23.0f
                    n <= 12 -> 26.0f
                    else -> 28.0f
                }) * (if (tight) 0.80f else 1f)
                val archDrop = if (tight) 5.dp else if (n >= 10) 13.dp else 9.dp
                val stepDelay = if (n >= 9) 12L else 20L

                fanCards.forEachIndexed { idx, id ->
                    val t = 2f * idx / (n - 1) - 1f
                    val angle = t * maxDeg
                    val lifted = liftedPiece == id
                    val rad = angle * PI / 180.0
                    val pull = if (lifted) (if (tight) 10.dp else 16.dp) else 0.dp
                    put(
                        id,
                        CashPlacement(
                            x = centerX + halfSpread * t + pull * sin(rad).toFloat(),
                            y = noteTop + archDrop * (t * t) - pull * cos(rad).toFloat(),
                            width = noteWidth,
                            height = noteHeight,
                            angle = angle,
                            order = if (lifted) 50 else 10 + idx * 2,
                            delayMillis = idx * stepDelay,
                            enterOffsetX = -halfSpread * t * 0.42f,
                            scale = if (lifted) 1.05f else 1.00f,
                            seqIndex = idx
                        )
                    )
                }
            }
        }

        // ── 2. 下方整齐硬币排（保留用户认可的简洁居中一行）──
        if (hasCoins) {
            val maxVisibleCoins = if (tight) 5 else 6
            val flatCoins = mutableListOf<Pair<CashDenomination, Int>>()
            val alloc = IntArray(coins.size) { 0 }
            var used = 0
            for (i in coins.indices) {
                if (used < maxVisibleCoins) {
                    alloc[i] = 1
                    used++
                }
            }
            var progressed = true
            val capPer = if (coins.size == 1) maxVisibleCoins else 4
            while (used < maxVisibleCoins && progressed) {
                progressed = false
                for (i in coins.indices) {
                    val want = minOf(coins[i].count, capPer.toLong()).toInt()
                    if (alloc[i] < want && used < maxVisibleCoins) {
                        alloc[i]++
                        used++
                        progressed = true
                    }
                }
            }
            coins.forEachIndexed { idx, group ->
                repeat(alloc[idx]) { c -> flatCoins += group.denomination to c }
            }

            val count = flatCoins.size
            val rowMaxWidth = (width - (if (tight) 18.dp else 28.dp)).coerceAtLeast(40.dp)
            val coinGap = if (tight) 4.dp else if (count >= 5) 6.dp else 9.dp
            val baseDiam = minOf(
                if (tight) 24.dp else if (!hasNotes) 46.dp else 36.dp,
                (rowMaxWidth - coinGap * (count - 1).coerceAtLeast(0)) / count.coerceAtLeast(1)
            ).coerceAtLeast(18.dp)

            val diams = flatCoins.map { baseDiam * it.first.coinRelativeScale }
            val totalRowW = diams.fold(0.dp) { acc, d -> acc + d } + coinGap * (count - 1).coerceAtLeast(0)
            var cursorX = (width - totalRowW) / 2f

            val coinCenterY = if (!hasNotes) {
                height * 0.50f
            } else {
                (height - baseDiam * 0.54f).coerceAtLeast(noteTop + noteHeight * 0.88f)
            }

            flatCoins.forEachIndexed { idx, id ->
                val diam = diams[idx]
                val coinY = (coinCenterY - diam / 2f).coerceIn(2.dp, (height - diam - 2.dp).coerceAtLeast(2.dp))
                put(
                    id,
                    CashPlacement(
                        x = cursorX,
                        y = coinY,
                        width = diam,
                        height = diam,
                        angle = 0f,
                        order = 70 + idx,
                        delayMillis = (if (!hasNotes) 0L else 105L) + idx * 24L,
                        seqIndex = idx
                    )
                )
                cursorX += diam + coinGap
            }
        }
    }
}

private fun rememberNoteFanPreview(
    notes: List<CashGroup>,
    focusGroup: CashGroup?,
    tight: Boolean
): Int = when {
    focusGroup != null -> minOf(focusGroup.count, if (tight) 9L else MAX_EXPANDED_NOTE_COPIES.toLong()).toInt()
    notes.isEmpty() -> 0
    else -> planNoteFanCopies(notes, tight).size
}

@Composable
private fun CashPiece(
    denomination: CashDenomination,
    copyIndex: Int,
    placement: CashPlacement?,
    canInteract: Boolean,
    tight: Boolean,
    scrubbedNoteIdx: Int?,
    noteRiffle: NoteRiffleSignal,
    coinWave: CoinWaveSignal,
    onTap: () -> Unit
) {
    val reduced = LocalReducedMotion.current
    var lastPlacement by remember { mutableStateOf(placement) }
    val visible = remember { MutableTransitionState(false) }
    SideEffect {
        if (placement != null) lastPlacement = placement
        visible.targetState = placement != null
    }
    val target = placement ?: lastPlacement ?: return
    val coin = denomination.coin

    // 手指横向拨钞时：命中的这张纸币单独抽出放大、左右邻居自动轻让！
    val isScrubbed = !coin && scrubbedNoteIdx != null && target.seqIndex == scrubbedNoteIdx
    val scrubNeighborPush = when {
        coin || scrubbedNoteIdx == null || target.seqIndex < 0 -> 0f
        target.seqIndex < scrubbedNoteIdx -> -1f
        target.seqIndex > scrubbedNoteIdx -> 1f
        else -> 0f
    }
    val scrubLift by animateFloatAsState(
        targetValue = if (isScrubbed) 1f else 0f,
        animationSpec = if (reduced) tween(0) else spring(dampingRatio = 0.56f, stiffness = 460f),
        label = "scrubLift"
    )
    val scrubPart by animateFloatAsState(
        targetValue = scrubNeighborPush,
        animationSpec = if (reduced) tween(0) else spring(dampingRatio = 0.68f, stiffness = 360f),
        label = "scrubPart"
    )

    val x by animateDpAsState(target.x, if (reduced) tween(0) else spring(.74f, 320f), label = "cashX")
    val y by animateDpAsState(target.y, if (reduced) tween(0) else spring(.74f, 320f), label = "cashY")
    val width by animateDpAsState(target.width, if (reduced) tween(0) else spring(.80f, 380f), label = "cashWidth")
    val height by animateDpAsState(target.height, if (reduced) tween(0) else spring(.80f, 380f), label = "cashHeight")
    val tilt by animateFloatAsState(target.angle, if (reduced) tween(0) else spring(.74f, 320f), label = "cashTilt")
    val itemAlpha by animateFloatAsState(target.alpha, tween(180), label = "cashAlpha")
    val itemScale by animateFloatAsState(target.scale, if (reduced) tween(0) else spring(.74f, 360f), label = "cashScale")

    AnimatedVisibility(
        visible,
        Modifier
            .zIndex(if (isScrubbed) 62f else target.order.toFloat())
            .offset(x, y)
            .size(width, height),
        enter = EnterTransition.None,
        exit = fadeOut(tween(if (reduced) 0 else 120))
    ) {
        val scope = rememberCoroutineScope()
        val arrival = remember { Animatable(if (reduced) 1f else 0f) }
        // 每张纸币各自独立的波浪弹跳/倾摆物理量（点击时逐张独立接力动起来！）
        val cardPop = remember { Animatable(0f) }
        val cardWiggle = remember { Animatable(0f) }
        val hop = remember { Animatable(0f) }
        val squash = remember { Animatable(0f) }
        val sheen = remember { Animatable(1f) }
        val ring = remember { Animatable(1f) }
        var bounceJob by remember { mutableStateOf<Job?>(null) }

        fun triggerCoinBounce(delayMs: Long) {
            if (!coin || reduced || !canInteract) return
            bounceJob?.cancel()
            bounceJob = scope.launch {
                try {
                    if (delayMs > 0L) delay(delayMs)
                    hop.snapTo(0f)
                    squash.snapTo(0f)
                    ring.snapTo(1f)
                    sheen.snapTo(0f)
                    val sheenJob = launch {
                        sheen.animateTo(1f, tween(280, easing = LinearOutSlowInEasing))
                    }
                    hop.animateTo(1f, tween(350, easing = FastOutSlowInEasing))
                    sheenJob.join()
                    hop.snapTo(0f)
                    val ringJob = launch {
                        ring.snapTo(0f)
                        ring.animateTo(1f, tween(260, easing = LinearOutSlowInEasing))
                    }
                    squash.snapTo(1f)
                    squash.animateTo(0f, spring(dampingRatio = 0.42f, stiffness = 540f))
                    ringJob.join()
                } finally {
                    withContext(NonCancellable) {
                        hop.snapTo(0f)
                        squash.snapTo(0f)
                        ring.snapTo(1f)
                        sheen.snapTo(1f)
                    }
                }
            }
        }

        LaunchedEffect(reduced) {
            if (reduced) {
                arrival.snapTo(1f)
            } else {
                try {
                    delay(target.delayMillis)
                    val motion = if (coin) spring<Float>(dampingRatio = .70f, stiffness = 420f)
                    else tween<Float>(300, easing = FastOutSlowInEasing)
                    arrival.animateTo(1f, motion)
                } finally {
                    withContext(NonCancellable) {
                        arrival.snapTo(1f)
                    }
                }
            }
        }

        // 每张纸币各自独立响应点击波纹：从被点的纸币起波，向左右逐张接力径向弹出 + 扭摆 + 光泽扫过！
        LaunchedEffect(noteRiffle.seq) {
            if (!coin && !reduced && canInteract && noteRiffle.seq > 0 && target.seqIndex >= 0) {
                val dist = abs(target.seqIndex - noteRiffle.originIndex)
                val sideSign = if (target.seqIndex >= noteRiffle.originIndex) 1f else -1f
                val peak = if (dist == 0) 1.15f else (0.88f - dist * 0.08f).coerceAtLeast(0.55f)
                try {
                    delay(dist * 48L)
                    val sheenJob = launch {
                        sheen.snapTo(0f)
                        sheen.animateTo(1f, tween(290, easing = LinearOutSlowInEasing))
                    }
                    val wiggleJob = launch {
                        cardWiggle.animateTo(sideSign * peak, tween(115, easing = FastOutSlowInEasing))
                        cardWiggle.animateTo(-sideSign * peak * 0.45f, tween(130, easing = FastOutSlowInEasing))
                        cardWiggle.animateTo(0f, spring(dampingRatio = 0.48f, stiffness = 360f))
                    }
                    cardPop.animateTo(peak, tween(125, easing = FastOutSlowInEasing))
                    cardPop.animateTo(0f, spring(dampingRatio = 0.46f, stiffness = 320f))
                    wiggleJob.join()
                    sheenJob.join()
                } finally {
                    withContext(NonCancellable) {
                        cardPop.snapTo(0f)
                        cardWiggle.snapTo(0f)
                        sheen.snapTo(1f)
                    }
                }
            }
        }

        // 拨钞选中瞬间也扫一道轻光泽
        LaunchedEffect(isScrubbed) {
            if (isScrubbed && !reduced) {
                try {
                    sheen.snapTo(0f)
                    sheen.animateTo(1f, tween(260, easing = LinearOutSlowInEasing))
                } finally {
                    withContext(NonCancellable) { sheen.snapTo(1f) }
                }
            }
        }

        LaunchedEffect(coinWave.seq) {
            if (coin && !reduced && canInteract && coinWave.seq > 0) {
                val matchDenom = coinWave.denomination == null || coinWave.denomination == denomination
                val matchCopy = coinWave.copyIndex == null || coinWave.copyIndex == copyIndex
                if (matchDenom && matchCopy) {
                    val delayMs = when {
                        coinWave.copyIndex != null -> 0L
                        coinWave.denomination == null -> 60L + target.seqIndex * 46L
                        else -> copyIndex * 52L
                    }
                    triggerCoinBounce(delayMs)
                }
            }
        }

        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (coin && ring.value in 0.01f..0.99f) {
                val rp = ring.value
                Canvas(Modifier.matchParentSize()) {
                    drawCircle(
                        color = Color(0xFFF3B845).copy(alpha = (1f - rp) * 0.62f),
                        radius = size.minDimension * (0.45f + 0.38f * rp),
                        style = Stroke(width = (1.8.dp * (1f - rp * 0.55f)).toPx())
                    )
                }
            }

            Image(
                painter = painterResource(denomination.artRes),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (canInteract) {
                            Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onTap
                            )
                        } else Modifier
                    )
                    .graphicsLayer {
                        val travel = (1f - arrival.value).coerceAtLeast(0f)
                        val hopArc = sin(hop.value * PI).toFloat()
                        val sq = squash.value
                        val pop = cardPop.value
                        val wiggle = cardWiggle.value

                        val rad = tilt * PI / 180.0
                        val radialPopDp = (pop * (if (tight) 11f else 18f)) + (scrubLift * (if (tight) 13f else 22f))
                        val partShiftDp = scrubPart * (if (tight) 5f else 9f)
                        val hopLiftDp = if (tight) 14f else 21f

                        transformOrigin = if (coin) TransformOrigin.Center else TransformOrigin(0.5f, 1.38f)
                        alpha = (arrival.value * 2.2f).coerceIn(0f, 1f) * itemAlpha

                        translationX = travel * target.enterOffsetX.toPx() +
                            (radialPopDp * sin(rad).toFloat() + partShiftDp).dp.toPx()
                        translationY = travel * (if (coin) 12.dp else 10.dp).toPx() -
                            (if (!coin) (radialPopDp * cos(rad).toFloat()).dp.toPx() else 0f) -
                            hopArc * hopLiftDp.dp.toPx() +
                            sq * 1.4.dp.toPx()

                        rotationZ = tilt * (1f - travel * .75f) +
                            (if (coin) hop.value * 360f else wiggle * 5.2f + scrubPart * 4.5f)

                        val base = itemScale *
                            (1f - travel * (if (coin) .10f else .06f)) *
                            (1f + hopArc * .15f + pop * .045f + scrubLift * .07f)
                        scaleX = base * (1f + sq * .13f)
                        scaleY = base * (1f - sq * .11f)
                    }
                    .drawWithContent {
                        drawContent()
                        val s = sheen.value
                        if (s in 0.01f..0.99f) {
                            val band = size.width * 0.44f
                            val startX = -band + (size.width + band * 2f) * s
                            val glintAlpha = (1f - abs(s * 2f - 1f)).coerceIn(0f, 1f) * (if (coin) 0.50f else 0.30f)
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(Color.Transparent, Color.White.copy(alpha = glintAlpha), Color.Transparent),
                                    start = Offset(startX, 0f),
                                    end = Offset(startX + band, size.height)
                                )
                            )
                        }
                    }
            )
        }
    }
}
