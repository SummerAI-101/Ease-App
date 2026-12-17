package com.healthdiary.app.ui.expenses

import com.healthdiary.app.data.ExpenseCurrency
import com.healthdiary.app.data.ExpenseExchangeRate
import com.healthdiary.app.data.convertExpenseAmount
import com.healthdiary.app.data.sumExpenseAmounts
import com.healthdiary.app.data.HealthRepository
import com.healthdiary.app.data.entity.ExpenseEntryEntity
import com.healthdiary.app.data.entity.FoodRecordEntity
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format
import kotlin.math.floor

/**
 * 小票的时间范围。
 *
 * 「周」一律是**周一起点的自然周**，跨月照常（9.28–10.4 这种就是合法的一周）。
 */
enum class ReceiptRange(val label: String) {
    DAY("日"),
    WEEK("周"),
    MONTH("月"),
    YEAR("年");

    /**
     * 闭区间起止（两端都含）。
     *
     * ⚠️ 周起点**必须复用 [DateUtils.startOfWeek]** —— 它绑定了 `firstDayOfWeek = MONDAY`。
     * 库里已经因为「两份周口径分叉」栽过一次（见 `lastWeekStart` 的 KDoc），别再写第二份 Calendar 计算。
     */
    fun bounds(anchor: String): Pair<String, String> = when (this) {
        DAY -> anchor to anchor
        WEEK -> DateUtils.startOfWeek(anchor) to DateUtils.endOfWeek(anchor)
        MONTH -> DateUtils.startOfMonth(anchor) to DateUtils.endOfMonth(anchor)
        YEAR -> DateUtils.startOfYear(anchor) to DateUtils.endOfYear(anchor)
    }

    /**
     * 往前 / 往后跳一个区间，返回**新区间的起始日**（已归一）。
     *
     * 月用「+32 天再取月初」，和 `ExpensesViewModel.switchMonth` 是同一个手法；
     * 年同理用「+366 天再取年初」—— 闰年落 1/2、平年落 1/1，归一后都是次年 1/1。
     * 往回一律「−1 天再归一」。
     */
    fun shift(anchor: String, next: Boolean): String {
        val from = bounds(anchor).first
        return when (this) {
            DAY -> DateUtils.addDays(from, if (next) 1 else -1)
            WEEK -> DateUtils.addDays(from, if (next) 7 else -7)
            MONTH -> DateUtils.startOfMonth(DateUtils.addDays(from, if (next) 32 else -1))
            YEAR -> DateUtils.startOfYear(DateUtils.addDays(from, if (next) 366 else -1))
        }
    }

    /** 小票上那一行范围标题：2026年9月29日 / 9.28–10.4 / 2026年9月 / 2026年 */
    fun title(from: String, to: String): String = when (this) {
        DAY -> DateUtils.fullDate(from)
        WEEK -> "${DateUtils.shortDate(from)}–${DateUtils.shortDate(to)}"
        MONTH -> DateUtils.monthLabel(from)
        YEAR -> DateUtils.yearLabel(from)
    }

    /** 文件名里的范围标记：2026-09-29 / 2026-09-28_10-04 / 2026-09 / 2026 */
    fun filenameTag(from: String, to: String): String = when (this) {
        DAY -> from
        WEEK -> "${from}_${to.substring(5)}"
        MONTH -> from.substring(0, 7)
        YEAR -> from.substring(0, 4)
    }
}

/** 一笔消费 */
data class ReceiptLine(
    /** HH:mm。**空串 = 这条记录没有时间**（老数据 / 旧备份导入，`createdAt = 0`）。
     *  不编造成「00:00」—— 见 `DateUtils.hhmm` 的 KDoc */
    val time: String,
    val category: String,
    val note: String,
    val amount: Double
)

/**
 * 时间轴上的一块。
 *
 * 周/月视图**按时间顺序**排列这些块：有账单的那天是一个 [Day]，
 * 连着没账单的几天合并成一个 [Blank]（见 [buildBlocks]）。
 * 这样「一个整周只有一天有账」不会被 6 行「0.00」撑满，也不会把那天淹掉。
 */
sealed interface ReceiptBlock {
    /** 有账单的一天 */
    data class Day(
        val date: String,
        /** 「9月28日 周一」 */
        val label: String,
        val count: Int,
        val amount: Double,
        val lines: List<ReceiptLine>
    ) : ReceiptBlock

    /** 连续无消费的日子，合并成一行灰字：「9.29–10.4 无消费」/「9月30日 无消费」 */
    data class Blank(val label: String) : ReceiptBlock
}

/** 年视图的月度汇总行 */
data class ReceiptSummaryRow(val label: String, val count: Int, val amount: Double)

/** 分类小计。[percent] 是整数百分比，**各条相加正好 100**（最大余数法，见 [withPercent]） */
data class ReceiptCategoryRow(
    val name: String,
    val count: Int,
    val amount: Double,
    val percent: Int
)

/** 统计区的一行（日均消费 / 最高单日 / 最大单笔 …）。[value] 已是成品字符串 */
data class ReceiptExtra(val label: String, val value: String)

enum class ReceiptKind(val label: String, val emptyDay: String, val totalLabel: String) {
    EXPENSE("支出", "无消费", "支出合计"),
    INCOME("收入", "无收入", "收入合计")
}

/** 只统计当前选中的流水。支出包括有价格的饮食，原有的收入附注不计入支出。 */
data class ReceiptData(
    val range: ReceiptRange,
    val from: String,
    val to: String,
    /** 范围标题：2026年9月29日 / 9.28–10.4 / 2026年9月 / 2026年 */
    val title: String,
    /** 文件名里的范围标记：2026-09-29 / 2026-09-28_10-04 / 2026-09 / 2026 */
    val filenameTag: String,
    /** 日视图：当天每一笔，按时间升序 */
    val dayLines: List<ReceiptLine>,
    /** 周/月视图：按天分组的时间轴（含空白日合并行） */
    val timeline: List<ReceiptBlock>,
    /** 年视图：12 个月各一行 */
    val months: List<ReceiptSummaryRow>,
    /** 分类小计，金额降序，占比相加为 100 */
    val categories: List<ReceiptCategoryRow>,
    /** 统计区（周/月/年有，日没有）：日均消费 / 最高单日 / 最大单笔 / … */
    val extras: List<ReceiptExtra>,
    /** 当前类型的笔数 */
    val totalCount: Int,
    /** 当前类型的合计 */
    val totalAmount: Double,
    /** 当前范围内的收入总额 */
    val incomeTotal: Double,
    val currency: ExpenseCurrency = ExpenseCurrency.CNY,
    val kind: ReceiptKind = ReceiptKind.EXPENSE
) {
    val showIncomeSummary: Boolean get() = kind == ReceiptKind.EXPENSE && incomeTotal > 0.0
    val isEmpty: Boolean get() = totalCount == 0

    /** 当前范围内的自然日数，包括没有记录的日子 */
    val totalDays: Int get() = DateUtils.daysBetween(from, to)
}

/**
 * 把某个范围的账单汇总成一张小票的数据。
 *
 * **这是小票唯一做算术的地方**（需求原话：「汇总统一在一个函数里做，UI 只负责画」）。
 *
 * 数据来源是两个 DAO 的 suspend 快照查询（闭区间），**不加表、不加字段、不改索引**，
 * 所以 `AppDatabase.version` 保持 37 不动。饮食侧按 `price IS NOT NULL` 过滤 ——
 * 与 `FoodRecordDao` 那几条聚合 SQL 的口径一致（没记价格的饮食记录不是一笔消费）。
 */
suspend fun buildReceipt(
    range: ReceiptRange,
    anchor: String,
    repo: HealthRepository,
    currency: ExpenseCurrency = ExpenseCurrency.CNY,
    exchangeRate: ExpenseExchangeRate? = null,
    kind: ReceiptKind = ReceiptKind.EXPENSE
): ReceiptData {
    val (from, to) = range.bounds(anchor)

    val incomes = repo.expenseDao.byRange(from, to, ExpensesViewModel.INCOME_YES, null)
    val income = kind == ReceiptKind.INCOME
    val entries = if (income) incomes else repo.expenseDao.byRange(from, to, ExpensesViewModel.INCOME_NO, null)
    val foods = if (income) emptyList() else repo.foodRecordDao.byRange(from, to).filter { it.price != null }

    val allLines: List<Pair<String, ReceiptLine>> = (
        entries.map { it.date to it.toLine().copy(amount = convertExpenseAmount(it.amount,
            ExpenseCurrency.fromCode(it.currency), currency, exchangeRate)) } +
            foods.map { it.date to it.toLine().copy(amount = convertExpenseAmount(it.price ?: 0.0,
                ExpenseCurrency.CNY, currency, exchangeRate)) }
        ).sortedWith(compareBy({ it.second.time.isEmpty() }, { it.second.time }))

    val totalAmount = sumExpenseAmounts(allLines.map { it.second.amount })
    val totalCount = allLines.size

    val categories = withPercent(
        allLines.groupBy { it.second.category }
            .map { (name, rs) -> Triple(name, rs.size, rs.sumOf { it.second.amount }) }
    )

    return ReceiptData(
        range = range,
        from = from,
        to = to,
        title = range.title(from, to),
        filenameTag = (if (income) "收入_" else "") + range.filenameTag(from, to) +
            if (currency == ExpenseCurrency.CNY) "" else "_USD",
        dayLines = if (range == ReceiptRange.DAY) allLines.map { it.second } else emptyList(),
        timeline = if (range == ReceiptRange.WEEK || range == ReceiptRange.MONTH) {
            buildBlocks(from, to, allLines, kind)
        } else emptyList(),
        months = if (range == ReceiptRange.YEAR) buildMonths(from, allLines) else emptyList(),
        categories = categories,
        extras = buildExtras(range, from, to, allLines, categories, totalAmount, currency, kind) +
            if (exchangeRate != null) listOf(ReceiptExtra("参考汇率",
                "1美元 = ${exchangeRate.yuanPerDollar.stripTrailingZeros().toPlainString()}元 · ${exchangeRate.date} · Frankfurter")) else emptyList(),
        totalCount = totalCount,
        totalAmount = totalAmount,
        incomeTotal = if (income) totalAmount else sumExpenseAmounts(incomes.map { convertExpenseAmount(it.amount,
            ExpenseCurrency.fromCode(it.currency), currency, exchangeRate) }),
        currency = currency,
        kind = kind
    )
}

// ---------------------------------------------------------------------------
// 分组
// ---------------------------------------------------------------------------

/** 周和月小票合并连续空白日，按选中的收支类型标注。 */
internal fun buildBlocks(
    from: String,
    to: String,
    allLines: List<Pair<String, ReceiptLine>>,
    kind: ReceiptKind = ReceiptKind.EXPENSE
): List<ReceiptBlock> {
    val byDate = allLines.groupBy { it.first }
    val blocks = mutableListOf<ReceiptBlock>()
    var blankStart: String? = null

    fun flushBlank(endExclusive: String) {
        val start = blankStart ?: return
        val end = DateUtils.addDays(endExclusive, -1)
        blocks += ReceiptBlock.Blank(
            if (start == end) "${DateUtils.display(start)} ${kind.emptyDay}"
            else "${DateUtils.shortDate(start)}–${DateUtils.shortDate(end)} ${kind.emptyDay}"
        )
        blankStart = null
    }

    var d = from
    while (d <= to) {
        val lines = byDate[d]
        if (lines.isNullOrEmpty()) {
            if (blankStart == null) blankStart = d
        } else {
            flushBlank(d)
            blocks += ReceiptBlock.Day(
                date = d,
                label = "${DateUtils.display(d)} ${DateUtils.weekdayName(DateUtils.dayOfWeek(d))}",
                count = lines.size,
                amount = lines.sumOf { it.second.amount },
                lines = lines.map { it.second }
            )
        }
        d = DateUtils.addDays(d, 1)
    }
    // 末尾的空白也要收口
    flushBlank(DateUtils.addDays(to, 1))
    return blocks
}

/** 年视图：12 个月，空的也列（这一屏本身就是「哪几个月花得多」的分布图） */
private fun buildMonths(from: String, allLines: List<Pair<String, ReceiptLine>>): List<ReceiptSummaryRow> {
    val year = from.substring(0, 4)
    val byMonth = allLines.groupBy { it.first.substring(0, 7) }
    return (1..12).map { m ->
        val rs = byMonth["$year-${"%02d".format(m)}"].orEmpty()
        ReceiptSummaryRow("$m 月", rs.size, rs.sumOf { it.second.amount })
    }
}

// ---------------------------------------------------------------------------
// 统计区
// ---------------------------------------------------------------------------

private fun buildExtras(
    range: ReceiptRange,
    from: String,
    to: String,
    allLines: List<Pair<String, ReceiptLine>>,
    categories: List<ReceiptCategoryRow>,
    totalAmount: Double,
    currency: ExpenseCurrency,
    kind: ReceiptKind
): List<ReceiptExtra> {
    // 日视图是"这一天的流水"，日均/最高单日都退化成总额本身，没有信息量
    if (range == ReceiptRange.DAY) return emptyList()

    val days = DateUtils.daysBetween(from, to)
    val byDate = allLines.groupBy { it.first }
    val bestDay = byDate.maxByOrNull { e -> e.value.sumOf { it.second.amount } }
    val bestLine = allLines.maxByOrNull { it.second.amount }

    val out = mutableListOf<ReceiptExtra>()
    out += ReceiptExtra(if (kind == ReceiptKind.INCOME) "日均收入" else "日均消费", "${currency.symbol}${Format.money(totalAmount / days)}")
    bestDay?.let { (date, ls) ->
        out += ReceiptExtra(
            "最高单日",
            "${DateUtils.display(date)} ${currency.symbol}${Format.money(ls.sumOf { it.second.amount })}"
        )
    }
    bestLine?.let { (_, line) ->
        out += ReceiptExtra(
            "最大单笔",
            "${line.category}${if (line.note.isBlank()) "" else " · ${line.note}"} ${currency.symbol}${Format.money(line.amount)}"
        )
    }
    when (range) {
        ReceiptRange.MONTH ->
            // 分母是自然月天数，不是「到今天为止」——这张小票的范围就是整月
            out += ReceiptExtra(if (kind == ReceiptKind.INCOME) "收入天数" else "消费天数", "${byDate.size} / $days 天")
        ReceiptRange.YEAR -> {
            val bestMonth = buildMonths(from, allLines).maxByOrNull { it.amount }
            bestMonth?.takeIf { it.amount > 0 }?.let {
                out += ReceiptExtra("最高月份", "${it.label} ${currency.symbol}${Format.money(it.amount)}")
            }
            out += ReceiptExtra("月均", "${currency.symbol}${Format.money(totalAmount / 12)}")
        }
        else -> Unit
    }
    // categories 参与算过占比，这里再确认一次总账没跑偏（占比为 0 说明没有支出，上面已 return 过）
    check(categories.isEmpty() || categories.sumOf { it.percent } == 100 || totalAmount <= 0.0) {
        "分类占比之和应为 100，实际 ${categories.sumOf { it.percent }}"
    }
    return out
}

// ---------------------------------------------------------------------------
// 占比
// ---------------------------------------------------------------------------

/**
 * 分类小计，按金额降序，**占比用最大余数法取整**。
 *
 * 为什么不能各自 `round(amount / total * 100)`：三个各占 1/3 的分类会分别进位成 33/33/33，
 * 加起来 99 —— 而用户会拿「占比总和为 100%」当验收标准。最大余数法先全部向下取整，
 * 再把差额按小数部分从大到小补回去，保证**和恒等于 100**。
 */
internal fun withPercent(rows: List<Triple<String, Int, Double>>): List<ReceiptCategoryRow> {
    if (rows.isEmpty()) return emptyList()
    val total = rows.sumOf { it.third }
    val sorted = rows.sortedByDescending { it.third }
    if (total <= 0.0) {
        return sorted.map { ReceiptCategoryRow(it.first, it.second, it.third, 0) }
    }

    val exact = sorted.map { it.third / total * 100.0 }
    val base = exact.map { floor(it).toInt() }.toMutableList()
    var remain = 100 - base.sum()
    // 余数大的先补，平手按原顺序（金额降序）——结果稳定，不会每次跑出不同的数
    val order = exact.indices.sortedByDescending { exact[it] - floor(exact[it]) }
    for (i in order) {
        if (remain <= 0) break
        base[i]++
        remain--
    }
    return sorted.mapIndexed { i, r -> ReceiptCategoryRow(r.first, r.second, r.third, base[i]) }
}

// ---------------------------------------------------------------------------
// 实体 → 行
// ---------------------------------------------------------------------------

private fun ExpenseEntryEntity.toLine() = ReceiptLine(
    time = DateUtils.hhmm(createdAt),
    category = category?.takeIf { it.isNotBlank() } ?: "其他",
    note = note.orEmpty(),
    amount = amount
)

private fun FoodRecordEntity.toLine() = ReceiptLine(
    time = DateUtils.hhmm(createdAt),
    category = expenseCategory?.takeIf { it.isNotBlank() } ?: "其他",
    note = foodName,
    amount = price ?: 0.0
)
