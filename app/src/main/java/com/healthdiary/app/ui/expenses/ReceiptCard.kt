package com.healthdiary.app.ui.expenses

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.R
import com.healthdiary.app.data.fonts.BundledFonts
import com.healthdiary.app.util.Format
import kotlin.random.Random

/**
 * 小票的固定配色。
 *
 * ⚠️ **刻意不跟主题走**（项目其他地方都要求走 `MaterialTheme.colorScheme`，这里是例外）。
 * 理由有两条，都很硬：
 * 1. 这张图会被导出、被单独保存转发。跟主题走的话，同一个范围在深色模式下会导出一张黑纸；
 * 2. 「米白纸张」是小票这个形态本身的语义，不是 App 的配色选择。
 */
private val Paper = Color(0xFFFBF7EE)
private val Ink = Color(0xFF2B2B2B)
private val InkMuted = Color(0xFF8A8378)
private val InkFaint = Color(0xFFB3AC9F)
private val DashLine = Color(0xFFD8D2C4)
private val PaperShadow = Color(0x1A000000)
private val LedgerTint = Color(0xFFF0E3F3)
private val TicketReverseInk = Color(0xFFFFF6E0)

enum class ReceiptLayout(val label: String, val paper: Color, val accent: Color, val rule: Color) {
    CLASSIC("经典小票", Paper, Ink, DashLine),
    LEDGER("口袋账单", Color(0xFFFCF7F4), Color(0xFF684477), Color(0xFFD8C5DC)),
    TICKET("复古票根", Color(0xFFF6F2E5), Color(0xFF254C41), Color(0xFF9AAA97))
}

/**
 * 明细正文样式。[lineHeight] 定死是为了让「N 行 = N × LineH」成立（见 [ReceiptMetrics.LineH]）。
 *
 * ⚠️ **`ReceiptSheet` 量行数时必须用同一个样式**，否则量出来的行数对不上实际渲染。
 */
// Android's monospace family falls back to the system CJK sans face for Chinese glyphs.
val ReceiptBodyStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 16.sp)
private val SmallStyle = ReceiptBodyStyle.copy(fontSize = 11.sp, lineHeight = 13.sp)

/**
 * 小票的布局常量。
 *
 * ⚠️ **导出时的总高估算读的就是这里**。列宽全部定死（金额列、时间列、标签列），
 * 于是「一段文字在多少宽度里折行」是可算的 —— 这是 [LineCounter] 能给出准确行数的前提。
 * 改布局必须回来改这几个数，否则「超过 8000px 降缩放」那套判断会失准。
 */
object ReceiptMetrics {
    val CardWidth: Dp = 360.dp
    val PadH: Dp = 22.dp
    val PadV: Dp = 18.dp
    /** 锯齿高度，纸面上下各让出这么多 */
    val ToothH: Dp = 5.dp

    /** 内容区宽 */
    val ContentW: Dp = CardWidth - PadH * 2

    /** 单行行的固定高（日期行 / 无消费行 / 分类行 / 月汇总行） */
    val RowH: Dp = 21.dp
    /** 一笔明细**每折一行**的高度（见 [ReceiptBodyStyle] 的 lineHeight） */
    val LineH: Dp = 16.dp
    /** 明细的缩进（相对日期行） */
    val IndentW: Dp = 10.dp
    /** 「时间」列宽 */
    val TimeW: Dp = 36.dp
    /** 金额列宽（右对齐）。固定宽 → 折行宽度可预测 */
    val AmountW: Dp = 76.dp
    val GapS: Dp = 8.dp
    val GapXs: Dp = 3.dp

    /** 一笔明细里「分类 · 备注」的可用宽度 */
    val NoteW: Dp = ContentW - IndentW - TimeW - AmountW - GapS
    /** 统计区「值」的可用宽度（标签固定 [ExtraLabelW]） */
    val ExtraLabelW: Dp = 84.dp
    val ExtraValueW: Dp = ContentW - ExtraLabelW - GapS

    val DividerH: Dp = 17.dp
    val TitleH: Dp = 30.dp
    val RangeH: Dp = 24.dp
    val SectionH: Dp = 20.dp
    val TotalH: Dp = 46.dp
    val BarcodeH: Dp = 34.dp
    val FootnoteH: Dp = 22.dp
    val LedgerHeaderH: Dp = 90.dp
    val TicketHeaderH: Dp = 80.dp
    val TicketStubH: Dp = 76.dp
}

/**
 * 量一段文字在给定宽度（dp）下会占几行。
 *
 * 生产环境用 `TextMeasurer` 实现（见 `ReceiptSheet`）；单测给常量实现。
 *
 * ⚠️ 按 **dp** 量而不是 px：小票导出时会把密度强制成 2f，但字号也是 sp（跟着密度一起放大），
 * 所以「宽度(dp) ÷ 字号」这个比值与密度无关 —— 在真实密度下量出来的行数，
 * 和 2 倍密度下渲染出来的行数**一定一致**。这样估算就不必先知道密度（否则循环依赖）。
 */
fun interface LineCounter {
    fun lines(text: String, widthDp: Float): Int
}

/** 不换行的默认实现。估算退化成「每笔一行」，仍然可用（只是长备注会被低估） */
val SingleLineCounter = LineCounter { _, _ -> 1 }

/**
 * 一笔明细分到的行数（至少 1 行：没备注也占一行）。
 *
 * 量的是「分类 · 备注」整段 —— 分类本身也可能很长。**宽度一律 [ReceiptMetrics.NoteW]**：
 * 日视图和周/月视图的明细行用同一个缩进（[ReceiptMetrics.IndentW]），
 * 否则两边的折行宽度不同，估算就会在其中一边失准。
 */
private fun lineRows(line: ReceiptLine, counter: LineCounter): Int {
    val text = buildString {
        append(line.category)
        if (line.note.isNotBlank()) append(" · ").append(line.note)
    }
    return counter.lines(text, ReceiptMetrics.NoteW.value).coerceAtLeast(1)
}

/** 统计区一行分到的行数 */
private fun extraRows(extra: ReceiptExtra, counter: LineCounter): Int =
    counter.lines(extra.value, ReceiptMetrics.ExtraValueW.value).coerceAtLeast(1)

/** 全票的「笔」总数 —— 截断预算的起点 */
fun receiptTotalLines(data: ReceiptData): Int = when (data.range) {
    ReceiptRange.DAY -> data.dayLines.size
    ReceiptRange.WEEK, ReceiptRange.MONTH ->
        data.timeline.filterIsInstance<ReceiptBlock.Day>().sumOf { it.lines.size }
    ReceiptRange.YEAR -> 0
}

/**
 * 按「笔」的预算切分时间轴。
 *
 * 返回「要画的块」和「被丢掉的笔数」。预算用完就整块停，**不再补后面的「无消费」行** ——
 * 后面本来就没有内容，再画一行「10.3–10.4 无消费」只会让人以为后面还有东西。
 */
fun truncateTimeline(timeline: List<ReceiptBlock>, budget: Int): Pair<List<ReceiptBlock>, Int> {
    if (budget < 0) return timeline to 0
    val out = mutableListOf<ReceiptBlock>()
    var used = 0
    for (b in timeline) {
        if (used >= budget) break
        if (b !is ReceiptBlock.Day) {
            out += b
            continue
        }
        val room = budget - used
        if (b.lines.size <= room) {
            out += b
            used += b.lines.size
        } else {
            out += b.copy(lines = b.lines.take(room))
            used += room
        }
    }
    val dropped = receiptTotalLinesIn(timeline) - used
    return out to dropped.coerceAtLeast(0)
}

internal fun receiptTotalLinesIn(timeline: List<ReceiptBlock>): Int =
    timeline.filterIsInstance<ReceiptBlock.Day>().sumOf { it.lines.size }

/**
 * 估算小票总高（dp）。
 *
 * 给导出用：先按它选缩放比例，再渲染。列宽、行高、折行行数都是确定的，所以这个数**等于实测**
 * （前提是 [ReceiptMetrics] 与下面的布局保持一致，且生产环境传的是真在量的 [LineCounter]）。
 */
fun estimateReceiptHeightDp(
    data: ReceiptData,
    expanded: Boolean,
    detailLimit: Int,
    counter: LineCounter = SingleLineCounter,
    layout: ReceiptLayout = ReceiptLayout.CLASSIC
): Float {
    val M = ReceiptMetrics
    var h = M.ToothH.value * 2 + M.PadV.value * 2
    h += when (layout) {
        ReceiptLayout.CLASSIC -> (M.TitleH + M.RangeH + M.DividerH * 2).value
        ReceiptLayout.LEDGER -> (M.LedgerHeaderH + M.TotalH + M.DividerH).value
        ReceiptLayout.TICKET -> (M.TicketHeaderH + M.DividerH).value
    }

    when (data.range) {
        ReceiptRange.DAY -> {
            val (shown, dropped) = data.dayLines.take(detailLimit) to
                (data.dayLines.size - detailLimit).coerceAtLeast(0)
            h += shown.sumOf { lineRows(it, counter).toDouble() }.toFloat() * M.LineH.value
            if (dropped > 0) h += M.RowH.value
        }

        ReceiptRange.WEEK, ReceiptRange.MONTH -> {
            val (blocks, dropped) = truncateTimeline(data.timeline, detailLimit)
            blocks.forEach { b ->
                h += M.RowH.value
                if (expanded && b is ReceiptBlock.Day) {
                    h += b.lines.sumOf { lineRows(it, counter).toDouble() }.toFloat() * M.LineH.value
                }
            }
            if (dropped > 0) h += M.RowH.value
        }

        ReceiptRange.YEAR -> h += M.RowH.value * data.months.size
    }

    if (data.categories.isNotEmpty()) {
        h += M.DividerH.value + M.SectionH.value + M.RowH.value * data.categories.size
    }
    if (data.extras.isNotEmpty()) {
        h += M.DividerH.value + M.SectionH.value
        h += data.extras.sumOf { extraRows(it, counter).toDouble() }.toFloat() * M.LineH.value
    }

    if (data.showIncomeSummary) h += SmallStyle.lineHeight.value
    h += when (layout) {
        ReceiptLayout.CLASSIC -> (M.DividerH + M.TotalH + M.GapS + M.BarcodeH + M.FootnoteH).value
        ReceiptLayout.LEDGER -> M.GapS.value
        ReceiptLayout.TICKET -> (M.DividerH + M.TicketStubH).value
    }
    return h
}

/**
 * 消费小票。
 *
 * ## 为什么用 Compose 画而不是手绘 Canvas
 *
 * 面板里的**实时预览和导出用的是同一份代码**，逐像素一致 —— 不可能出现「预览和成图对不上」。
 * 项目里另外两处海报（`WeeklyPoster` / `ReportPoster`）是手绘 `android.graphics.Canvas`，
 * 等于把同一张图写两遍。
 *
 * ## 备注换行 vs 高度估算
 *
 * 备注**允许换行、不截断**（需求要求）。这让「固定行高」这条估算前提失效了，
 * 所以行数由 [LineCounter] 量出来（生产环境是 `TextMeasurer`，dp 口径、与密度无关）。
 * 单行行的行高仍然定死 —— 只有会换行的那些行才按行数乘。
 */
@Composable
fun ReceiptCard(
    data: ReceiptData,
    expanded: Boolean,
    detailLimit: Int,
    counter: LineCounter,
    modifier: Modifier = Modifier,
    layout: ReceiptLayout = ReceiptLayout.CLASSIC
) {
    val M = ReceiptMetrics
    Box(
        modifier
            .width(M.CardWidth)
            .drawBehind { drawPaper(layout) }
            .padding(horizontal = M.PadH)
            .padding(vertical = M.PadV + M.ToothH)
    ) {
        Column(Modifier.fillMaxWidth()) {
            when (layout) {
                ReceiptLayout.CLASSIC -> ReceiptHeader(data)
                ReceiptLayout.LEDGER -> {
                    LedgerHeader(data, layout)
                    LedgerTotal(data, layout)
                    ReceiptDivider(layout)
                }
                ReceiptLayout.TICKET -> {
                    TicketHeader(data, layout)
                    ReceiptDivider(layout)
                }
            }

            // ---- 明细区 ----
            when (data.range) {
                ReceiptRange.DAY -> {
                    data.dayLines.take(detailLimit).forEach { LineRow(it) }
                    TruncatedNote(data.dayLines.size, detailLimit)
                }

                ReceiptRange.WEEK, ReceiptRange.MONTH -> {
                    val (blocks, dropped) = truncateTimeline(data.timeline, detailLimit)
                    blocks.forEach { b ->
                        when (b) {
                            is ReceiptBlock.Day -> {
                                DayHeaderRow(b)
                                if (expanded) b.lines.forEach { LineRow(it) }
                            }
                            is ReceiptBlock.Blank -> BlankRow(b.label)
                        }
                    }
                    if (dropped > 0) {
                        NoteRow("…还有 $dropped 笔")
                    }
                }

                ReceiptRange.YEAR -> data.months.forEach { MonthRow(it) }
            }

            // ---- 分类小计（含占比）----
            if (data.categories.isNotEmpty()) {
                ReceiptDivider(layout)
                SectionLabel("分类小计", layout)
                data.categories.forEach { CategoryRow(it) }
            }

            // ---- 统计区 ----
            if (data.extras.isNotEmpty()) {
                ReceiptDivider(layout)
                SectionLabel("统计", layout)
                data.extras.forEach { ExtraRow(it) }
            }

            // ---- 合计 ----
            if (layout == ReceiptLayout.CLASSIC) {
                ReceiptDivider(layout)
                ReceiptTotal(data)
            }
            // 支出小票保留原收入附注，收入小票只显示主合计。
            if (data.showIncomeSummary) {
                Row(Modifier.fillMaxWidth()) {
                    Text("收入合计", style = SmallStyle, color = InkMuted, modifier = Modifier.weight(1f))
                    Text("${data.currency.symbol}${Format.money(data.incomeTotal)}", style = SmallStyle, color = InkMuted)
                }
            }

            when (layout) {
                ReceiptLayout.CLASSIC -> ReceiptFooter(data)
                ReceiptLayout.LEDGER -> Spacer(Modifier.height(M.GapS))
                ReceiptLayout.TICKET -> {
                    ReceiptDivider(layout)
                    TicketStub(data, layout)
                }
            }
        }
    }
}

@Composable
private fun ReceiptHeader(data: ReceiptData) {
    Row(Modifier.fillMaxWidth().height(ReceiptMetrics.TitleH), verticalAlignment = Alignment.CenterVertically) {
        Text("Ease", style = SmallStyle.copy(fontSize = 17.sp), fontWeight = FontWeight.SemiBold, color = Ink)
        Spacer(Modifier.weight(1f))
        Text(if (data.kind == ReceiptKind.INCOME) "收入小票" else "消费小票", style = SmallStyle, color = InkMuted)
    }
    ReceiptDivider(ReceiptLayout.CLASSIC)
    Box(
        Modifier.fillMaxWidth().height(ReceiptMetrics.RangeH),
        contentAlignment = Alignment.Center
    ) {
        Text(data.title, style = SmallStyle.copy(fontSize = 14.sp), fontWeight = FontWeight.SemiBold,
            color = Ink)
    }
    ReceiptDivider(ReceiptLayout.CLASSIC)
}

@Composable
private fun ReceiptTotal(data: ReceiptData) {
    val currencyAmount = "${data.currency.symbol}${Format.money(data.totalAmount)}"
    Column(Modifier.fillMaxWidth().height(ReceiptMetrics.TotalH), verticalArrangement = Arrangement.Center) {
        Row(Modifier.fillMaxWidth()) {
            Text("合计", style = SmallStyle, color = InkMuted, modifier = Modifier.weight(1f))
            Text("${data.totalCount} 笔", style = SmallStyle, color = InkMuted)
        }
        Spacer(Modifier.height(ReceiptMetrics.GapXs))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Text(if (data.kind == ReceiptKind.INCOME) "收入合计" else "合计金额", style = SmallStyle, color = InkMuted, modifier = Modifier.weight(1f))
            Text(currencyAmount, style = SmallStyle.copy(fontSize = 22.sp), fontWeight = FontWeight.SemiBold, color = Ink)
        }
    }
}

@Composable
private fun LedgerHeader(data: ReceiptData, layout: ReceiptLayout) {
    Row(
        Modifier.fillMaxWidth().height(ReceiptMetrics.LedgerHeaderH).padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                "零钱邮局",
                style = TextStyle(fontFamily = BundledFonts.milk, fontSize = 27.sp, lineHeight = 32.sp),
                color = layout.accent
            )
            Text(data.title, style = SmallStyle.copy(fontSize = 13.sp, lineHeight = 16.sp),
                fontWeight = FontWeight.SemiBold, color = Ink)
            Text(data.currency.label, style = SmallStyle, color = layout.accent)
        }
        Image(
            painterResource(R.drawable.receipt_postal_stamp), null,
            Modifier.width(96.dp).height(78.dp), contentScale = ContentScale.Fit
        )
    }
}

@Composable
private fun LedgerTotal(data: ReceiptData, layout: ReceiptLayout) {
    Row(
        Modifier.fillMaxWidth().height(ReceiptMetrics.TotalH)
            .background(LedgerTint, RoundedCornerShape(9.dp)).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(data.kind.totalLabel, style = SmallStyle, fontWeight = FontWeight.SemiBold, color = layout.accent)
            Text("${data.totalCount} 笔", style = SmallStyle, color = layout.accent)
        }
        Text(
            "${data.currency.symbol}${Format.money(data.totalAmount)}",
            style = SmallStyle.copy(fontSize = 23.sp, lineHeight = 28.sp),
            fontWeight = FontWeight.SemiBold, maxLines = 1, color = layout.accent
        )
    }
}

@Composable
private fun TicketHeader(data: ReceiptData, layout: ReceiptLayout) {
    Column(
        Modifier.fillMaxWidth().height(ReceiptMetrics.TicketHeaderH)
            .background(layout.accent, RoundedCornerShape(8.dp)).padding(5.dp)
            .border(1.dp, TicketReverseInk.copy(alpha = .45f), RoundedCornerShape(5.dp))
            .padding(horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)
    ) {
        Text(
            if (data.kind == ReceiptKind.INCOME) "收入票根" else "消费票根",
            style = TextStyle(fontFamily = FontFamily.Serif, fontSize = 25.sp, lineHeight = 29.sp),
            fontWeight = FontWeight.SemiBold, color = TicketReverseInk
        )
        Text("${data.title}  ·  ${data.currency.label}", style = SmallStyle.copy(lineHeight = 15.sp),
            color = TicketReverseInk)
    }
}

@Composable
private fun TicketStub(data: ReceiptData, layout: ReceiptLayout) {
    Row(
        Modifier.fillMaxWidth().height(ReceiptMetrics.TicketStubH),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("${data.kind.totalLabel} · ${data.totalCount} 笔", style = SmallStyle, color = layout.accent)
            Text(
                "${data.currency.symbol}${Format.money(data.totalAmount)}",
                style = SmallStyle.copy(fontSize = 22.sp, lineHeight = 27.sp),
                fontWeight = FontWeight.SemiBold, maxLines = 1, color = layout.accent
            )
        }
        Image(
            painterResource(R.drawable.receipt_archive_tram), null,
            Modifier.width(98.dp).height(63.dp), contentScale = ContentScale.Fit
        )
    }
}

@Composable
private fun ReceiptFooter(data: ReceiptData) {
    Spacer(Modifier.height(ReceiptMetrics.GapS))
    Barcode(seed = data.filenameTag.hashCode(), ink = Ink)
    Box(Modifier.fillMaxWidth().height(ReceiptMetrics.FootnoteH), contentAlignment = Alignment.Center) {
        Text(if (data.kind == ReceiptKind.INCOME) "收入已入账" else "谢谢惠顾", style = SmallStyle, color = InkMuted)
    }
}

// ---------------------------------------------------------------------------
// 行
// ---------------------------------------------------------------------------

/** 日期行：`9月28日 周一 · 3笔 · 31.80` */
@Composable
private fun DayHeaderRow(block: ReceiptBlock.Day) {
    Row(Modifier.fillMaxWidth().height(ReceiptMetrics.RowH), verticalAlignment = Alignment.CenterVertically) {
        Text(block.label, style = SmallStyle, color = Ink)
        Spacer(Modifier.weight(1f))
        Text("${block.count} 笔", style = SmallStyle, color = InkMuted)
        Spacer(Modifier.width(ReceiptMetrics.GapS))
        Text(Format.money(block.amount), style = SmallStyle, color = Ink)
    }
}

/** 无消费的连续日子，合并成一行灰字 */
@Composable
private fun BlankRow(label: String) {
    Box(Modifier.fillMaxWidth().height(ReceiptMetrics.RowH), contentAlignment = Alignment.CenterStart) {
        Text(label, style = SmallStyle, color = InkFaint)
    }
}

/** 一笔：`12:30  分类 · 备注`（可换行）+ 右对齐金额 */
@Composable
private fun LineRow(line: ReceiptLine) {
    Row(
        Modifier.fillMaxWidth().padding(start = ReceiptMetrics.IndentW),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            line.time,
            style = SmallStyle,
            color = InkMuted,
            maxLines = 1,
            modifier = Modifier.width(ReceiptMetrics.TimeW).padding(top = 1.dp)
        )
        Text(
            buildString {
                append(line.category)
                if (line.note.isNotBlank()) append(" · ").append(line.note)
            },
            style = ReceiptBodyStyle,
            color = Ink,
            // 备注不截断：换行到底。行数由 counter 预测，两者必须一致（见 ReceiptCard 注释）
            softWrap = true,
            maxLines = Int.MAX_VALUE,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(ReceiptMetrics.GapS))
        Text(
            Format.money(line.amount),
            style = SmallStyle,
            color = Ink,
            maxLines = 1,
            modifier = Modifier.width(ReceiptMetrics.AmountW).padding(top = 1.dp),
            textAlign = TextAlign.End
        )
    }
}

/** 月汇总行（年视图） */
@Composable
private fun MonthRow(row: ReceiptSummaryRow) {
    Row(Modifier.fillMaxWidth().height(ReceiptMetrics.RowH), verticalAlignment = Alignment.CenterVertically) {
        Text(row.label, style = SmallStyle, color = Ink, modifier = Modifier.weight(1f))
        Text(if (row.count == 0) "—" else "${row.count} 笔", style = SmallStyle, color = InkMuted)
        Spacer(Modifier.width(ReceiptMetrics.GapS))
        Text(
            Format.money(row.amount),
            style = SmallStyle,
            color = if (row.count == 0) InkMuted else Ink,
            modifier = Modifier.width(ReceiptMetrics.AmountW),
            textAlign = TextAlign.End
        )
    }
}

/** `分类名 … 3笔 ¥31.80 68%` */
@Composable
private fun CategoryRow(row: ReceiptCategoryRow) {
    Row(Modifier.fillMaxWidth().height(ReceiptMetrics.RowH), verticalAlignment = Alignment.CenterVertically) {
        Text(
            row.name,
            style = SmallStyle,
            color = Ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text("${row.count} 笔", style = SmallStyle, color = InkMuted)
        Spacer(Modifier.width(ReceiptMetrics.GapS))
        Text(
            Format.money(row.amount),
            style = SmallStyle,
            color = Ink,
            modifier = Modifier.width(ReceiptMetrics.AmountW),
            textAlign = TextAlign.End
        )
        Text(
            "${row.percent}%",
            style = SmallStyle,
            color = InkMuted,
            modifier = Modifier.width(38.dp),
            textAlign = TextAlign.End
        )
    }
}

/**
 * 统计区一行：`日均消费` + 值（值可换行）。
 *
 * 不设固定高：`ReceiptBodyStyle.lineHeight` 定死是 16sp（= [ReceiptMetrics.LineH]），
 * 所以这一段的高度正好是「行数 × LineH」，与 [extraRows] 的估算相等。
 */
@Composable
private fun ExtraRow(extra: ReceiptExtra) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Text(
            extra.label,
            style = SmallStyle,
            color = InkMuted,
            maxLines = 1,
            modifier = Modifier.width(ReceiptMetrics.ExtraLabelW)
        )
        Text(extra.value, style = ReceiptBodyStyle, color = Ink, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun SectionLabel(text: String, layout: ReceiptLayout) {
    val accent = when (layout) {
        ReceiptLayout.CLASSIC -> Modifier
        ReceiptLayout.LEDGER -> Modifier.background(LedgerTint, RoundedCornerShape(4.dp)).padding(horizontal = 6.dp)
        ReceiptLayout.TICKET -> Modifier.drawBehind {
            drawRect(layout.accent, Offset(0f, 4.dp.toPx()), Size(2.dp.toPx(), size.height - 8.dp.toPx()))
        }.padding(start = 7.dp)
    }
    Box(Modifier.fillMaxWidth().height(ReceiptMetrics.SectionH).then(accent),
        contentAlignment = Alignment.CenterStart) {
        Text(text, style = SmallStyle, fontWeight = FontWeight.SemiBold,
            color = if (layout == ReceiptLayout.CLASSIC) InkMuted else layout.accent)
    }
}

/** 明细被截断时的交代行。**合计数字仍是全的**，只是不逐条列了 */
@Composable
private fun TruncatedNote(total: Int, limit: Int) {
    if (total <= limit) return
    NoteRow("…还有 ${total - limit} 笔")
}

@Composable
private fun NoteRow(text: String) {
    Box(Modifier.fillMaxWidth().height(ReceiptMetrics.RowH), contentAlignment = Alignment.CenterStart) {
        Text(text, style = SmallStyle, color = InkFaint)
    }
}

// ---------------------------------------------------------------------------
// 装饰
// ---------------------------------------------------------------------------

/** 虚线分隔。项目里没有现成的水平虚线（`Modifier.dashedBorder` 只管边框），所以自绘 */
@Composable
private fun ReceiptDivider(layout: ReceiptLayout) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(ReceiptMetrics.DividerH)
            .drawBehind {
                val y = size.height / 2f
                drawLine(
                    color = layout.rule,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = when (layout) {
                        ReceiptLayout.CLASSIC -> PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f)
                        ReceiptLayout.LEDGER -> null
                        ReceiptLayout.TICKET -> PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 2.dp.toPx()), 0f)
                    }
                )
            }
    )
}

/**
 * 装饰条形码。
 *
 * ⚠️ **必须由 [seed] 决定**（不能用随机源）：预览和导出是两次独立的绘制，
 * 随机的话两边的条码会长得不一样。
 */
@Composable
private fun Barcode(seed: Int, ink: Color) {
    Canvas(Modifier.fillMaxWidth().height(ReceiptMetrics.BarcodeH)) {
        val rnd = Random(seed)
        var x = 0f
        while (x < size.width) {
            val w = size.width / 220f * (1 + rnd.nextInt(3))
            drawRect(
                color = ink.copy(alpha = 0.85f),
                topLeft = Offset(x, size.height * 0.18f),
                size = Size(w, size.height * 0.64f)
            )
            x += w + size.width / 260f * (1 + rnd.nextInt(3))
        }
    }
}

/**
 * 纸面：上下锯齿撕边的米白纸 + 一层很轻的投影。
 *
 * 锯齿**不是画上去的白三角，而是把纸裁出来的缺口** —— 所以缺口外是透明的：
 * 面板里透出弹层底色，导出的 PNG 里是透明像素。同一份代码在两个场景都成立。
 */
private fun DrawScope.drawPaper(layout: ReceiptLayout) {
    if (layout == ReceiptLayout.LEDGER) {
        val radius = CornerRadius(8.dp.toPx())
        drawRoundRect(PaperShadow, Offset(0f, 2.dp.toPx()), size, radius)
        drawRoundRect(layout.paper, cornerRadius = radius)
        val spacing = 15.dp.toPx()
        val inset = ReceiptMetrics.PadH.toPx()
        val colors = listOf(layout.rule, Color(0xFFD7B590))
        repeat(((size.width - inset * 2) / spacing).toInt().coerceAtLeast(0)) { index ->
            val x = inset + spacing * index
            drawLine(
                colors[index % colors.size],
                Offset(x, 12.dp.toPx()),
                Offset(x + 8.dp.toPx(), 7.dp.toPx()),
                strokeWidth = 2.dp.toPx()
            )
        }
        return
    }
    if (layout == ReceiptLayout.TICKET) {
        drawTicketPaper(layout.paper)
        return
    }
    val toothW = 9.dp.toPx()
    val toothH = ReceiptMetrics.ToothH.toPx()
    val w = size.width
    val h = size.height

    fun paperPath(dy: Float): Path = Path().apply {
        moveTo(0f, toothH + dy)
        var x = 0f
        while (x < w) {
            lineTo(x + toothW / 2f, dy)
            lineTo(minOf(x + toothW, w), toothH + dy)
            x += toothW
        }
        lineTo(w, h - toothH + dy)
        x = w
        while (x > 0f) {
            lineTo(maxOf(x - toothW / 2f, 0f), h + dy)
            lineTo(maxOf(x - toothW, 0f), h - toothH + dy)
            x -= toothW
        }
        close()
    }

    drawPath(paperPath(2.dp.toPx()), PaperShadow)
    drawPath(paperPath(0f), layout.paper)
}

private fun DrawScope.drawTicketPaper(paper: Color) {
    val width = size.width
    val height = size.height
    val corner = 7.dp.toPx()
    val notch = 9.dp.toPx()
    val stubCut = height - (ReceiptMetrics.PadV + ReceiptMetrics.ToothH +
        ReceiptMetrics.TicketStubH + ReceiptMetrics.DividerH / 2).toPx()

    fun outline(offset: Float) = Path().apply {
        moveTo(corner, offset)
        lineTo(width - corner, offset)
        quadraticTo(width, offset, width, corner + offset)
        lineTo(width, stubCut - notch + offset)
        quadraticTo(width - notch * 2, stubCut + offset, width, stubCut + notch + offset)
        lineTo(width, height - corner + offset)
        quadraticTo(width, height + offset, width - corner, height + offset)
        lineTo(corner, height + offset)
        quadraticTo(0f, height + offset, 0f, height - corner + offset)
        lineTo(0f, stubCut + notch + offset)
        quadraticTo(notch * 2, stubCut + offset, 0f, stubCut - notch + offset)
        lineTo(0f, corner + offset)
        quadraticTo(0f, offset, corner, offset)
        close()
    }

    drawPath(outline(2.dp.toPx()), PaperShadow)
    drawPath(outline(0f), paper)
}
