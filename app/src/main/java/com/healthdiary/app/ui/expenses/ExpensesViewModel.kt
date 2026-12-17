package com.healthdiary.app.ui.expenses

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.HealthRepository
import com.healthdiary.app.data.ExpenseCurrency
import com.healthdiary.app.data.ExchangeRateState
import com.healthdiary.app.data.convertExpenseAmount
import com.healthdiary.app.data.expenseAmountForSave
import com.healthdiary.app.data.sumExpenseAmounts
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import com.healthdiary.app.data.dao.CategoryExpense
import com.healthdiary.app.data.dao.DailyExpense
import com.healthdiary.app.data.entity.ExpenseCategoryEntity
import com.healthdiary.app.data.entity.ExpenseEntryEntity
import com.healthdiary.app.data.entity.FoodRecordEntity
import com.healthdiary.app.util.DateUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** 消费明细的统一行：饮食关联（来自饮食价格）或 手动记账（可增删改） */
enum class ExpenseRowKind { FOOD, MANUAL }

internal data class ExpenseDateRange(val start: LocalDate, val end: LocalDate) {
    init { require(start <= end) }

    companion object {
        val All = ExpenseDateRange(LocalDate.of(1, 1, 1), LocalDate.of(9999, 12, 31))

        fun month(date: LocalDate): ExpenseDateRange =
            ExpenseDateRange(date.withDayOfMonth(1), date.withDayOfMonth(date.lengthOfMonth()))
    }
}

data class ExpenseRowItem(
    val kind: ExpenseRowKind,
    val date: String,
    val category: String?,
    val amount: Double,
    val foodRecord: FoodRecordEntity? = null,   // kind==FOOD 时携带（点击跳饮食）
    val manual: ExpenseEntryEntity? = null,
    /** 仅 MANUAL 行可能为 true。不新增 ExpenseRowKind 取值，避免波及所有 when(kind) 分支 */
    val isIncome: Boolean = false,
    /** 添加时间（epoch 毫秒）：手动行取 expense_entry.createdAt，饮食行取 food_record.createdAt */
    val createdAt: Long = 0L,
    val amountCurrency: ExpenseCurrency? = null
) {
    /**
     * 展示用分类名。**空串和 null 一律显示「未分类」**。
     *
     * ⚠️ 直接把它拼进文案会出事：`String?` 和字符串相加时，null 会变成字面量 `"null"`，
     * 界面上就会出现「2026-10-14 · null」。老数据里 `expenseCategory` / 分类被清空过的行
     * 都会走到这条路径，所以这个兜底必须在**取词的地方**做，而不是在每个调用点各写一遍。
     */
    val categoryLabel: String
        get() = category?.takeIf { it.isNotBlank() } ?: "未分类"

    /** 展示标题：饮食→菜名；手动→备注（无备注用分类占位） */
    val title: String
        get() = when (kind) {
            ExpenseRowKind.FOOD -> foodRecord?.foodName ?: "饮食记录"
            ExpenseRowKind.MANUAL -> manual?.let {
                com.healthdiary.app.data.payments.paymentEditorNote(it.uid, it.note).takeIf(String::isNotBlank)
            }
                ?: manual?.category ?: if (isIncome) "收入" else "开销"
        }
}

data class ExpensesUiState(
    val monthStart: String,
    val monthEnd: String,
    val daysInMonth: Int,
    val foodTotal: Double,        // 饮食价格合计（恒为支出）
    val manualTotal: Double,      // 手动支出合计
    val incomeTotal: Double,      // 手动收入合计
    val foodCount: Int,
    val manualCount: Int,
    val incomeCount: Int,
    val daily: List<DailyExpense>,               // 支出按日（柱状图）
    val dailyIncome: List<DailyExpense>,         // 收入按日（柱状图）
    val byCategory: List<CategoryExpense>,       // 支出分类（饼图）
    val byIncomeCategory: List<CategoryExpense>, // 收入分类（饼图，切换后）
    val rows: List<ExpenseRowItem>,              // 合并明细（日期倒序）
    val currency: ExpenseCurrency = ExpenseCurrency.CNY,
    val exchangeRate: ExchangeRateState = ExchangeRateState(),
    val conversionUnavailable: Boolean = false
) {
    /**
     * **总支出**，不是净额。
     *
     * 预算判定（`total > budget`）、顶部大号数字口径、海报都指着它，
     * 改成净额会让「已用预算」失真——收入不该能抵消预算，
     * 否则「这个月工资到账了所以可以随便花」就成了它的逻辑。
     * 结余是单独的 [net]。
     */
    val total: Double get() = foodTotal + manualTotal

    /** 本月结余 = 支出 − 收入 */
    val net: Double get() = total - incomeTotal

    val rowCount: Int get() = rows.size
}

/** Convert each original record once, then aggregate the displayed cents so lists and totals agree. */
internal fun expenseStateForRecords(start: String, end: String, days: Int,
    foods: List<FoodRecordEntity>, manual: List<ExpenseEntryEntity>, income: List<ExpenseEntryEntity>,
    currency: ExpenseCurrency, exchange: ExchangeRateState): ExpensesUiState {
    fun canConvert(from: ExpenseCurrency) = from == currency || exchange.rate?.canConvert(from, currency) == true
    val unavailable = !canConvert(ExpenseCurrency.CNY) ||
        (manual + income).any { !canConvert(ExpenseCurrency.fromCode(it.currency)) }
    val base = ExpensesUiState(start, end, days, 0.0, 0.0, 0.0, 0, 0, 0,
        emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), currency, exchange, unavailable)
    fun rowAmount(amount: Double, original: ExpenseCurrency): Double =
        if (unavailable) amount else convertExpenseAmount(amount, original, currency, exchange.rate)
    val manualRows = (manual + income).map { entry ->
        val original = ExpenseCurrency.fromCode(entry.currency)
        ExpenseRowItem(ExpenseRowKind.MANUAL, entry.date, entry.category,
            rowAmount(entry.amount, original), manual = entry, isIncome = entry.isIncomeBool,
            createdAt = entry.createdAt, amountCurrency = if (unavailable) original else currency)
    }
    val foodRows = foods.map { entry ->
        ExpenseRowItem(ExpenseRowKind.FOOD, entry.date, entry.expenseCategory,
            rowAmount(entry.price ?: 0.0, ExpenseCurrency.CNY), foodRecord = entry,
            createdAt = entry.createdAt, amountCurrency = if (unavailable) ExpenseCurrency.CNY else currency)
    }
    val rows = (manualRows + foodRows).sortedByDescending { it.date }
    if (unavailable) return base.copy(rows = rows)
    val expenses = rows.filter { !it.isIncome }
    val incomes = rows.filter { it.isIncome }
    fun daily(items: List<ExpenseRowItem>) = items.groupBy { it.date }.map { (date, rs) ->
        DailyExpense(date, sumExpenseAmounts(rs.map { it.amount }))
    }.sortedBy { it.date }
    fun categories(items: List<ExpenseRowItem>) = items.groupBy { it.category?.takeIf(String::isNotBlank) ?: "其他" }
        .map { (category, rs) -> CategoryExpense(category, sumExpenseAmounts(rs.map { it.amount })) }
        .sortedByDescending { it.total }
    return base.copy(
        foodTotal = sumExpenseAmounts(foodRows.map { it.amount }),
        manualTotal = sumExpenseAmounts(manualRows.filter { !it.isIncome }.map { it.amount }),
        incomeTotal = sumExpenseAmounts(incomes.map { it.amount }),
        foodCount = foods.size, manualCount = manual.size, incomeCount = income.size,
        daily = daily(expenses), dailyIncome = daily(incomes),
        byCategory = categories(expenses), byIncomeCategory = categories(incomes), rows = rows)
}

/** 「每日开销」页：合并饮食价格 + 手动记账，并支持手动条目增/删/改 */
class ExpensesViewModel(private val repo: HealthRepository,
    currency: Flow<ExpenseCurrency> = flowOf(ExpenseCurrency.CNY),
    exchangeRates: Flow<ExchangeRateState> = flowOf(ExchangeRateState())) : ViewModel() {

    /**
     * 统一的写入包装：成功回调 `true`，抛异常回调 `false` + 原因。
     *
     * ⚠️ [CancellationException] 原样抛出 —— 它表示写入被取消（页面关了），
     * 不是「保存失败」；当成失败弹提示既误导用户，也吞掉了协程的取消信号。
     */
    private fun write(
        onResult: ((Boolean, String?) -> Unit)?,
        block: suspend () -> Unit
    ) {
        if (!repo.canEditRecords()) {
            onResult?.invoke(false, "暂时无法编辑 · 请重新打开页面")
            return
        }
        viewModelScope.launch {
            try {
                block()
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                onResult?.invoke(false, t.message ?: "写入失败 · 请重试")
                return@launch
            }
            onResult?.invoke(true, null)
        }
    }

    private val _dateRange = MutableStateFlow(ExpenseDateRange.month(LocalDate.parse(DateUtils.today())))
    internal val dateRange = _dateRange.asStateFlow()
    val monthLabel: StateFlow<String> =
        _dateRange.map { DateUtils.monthLabel(it.start.toString()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DateUtils.monthLabel(DateUtils.today()))

    val state: StateFlow<ExpensesUiState> = _dateRange.flatMapLatest { range ->
        val start = range.start.toString()
        val end = range.end.toString()
        val days = ChronoUnit.DAYS.between(range.start, range.end).toInt() + 1
        combine(repo.foodRecordDao.observeMonthlyExpenseRecords(start, end),
            repo.expenseDao.observeByRange(start, end, INCOME_NO, null),
            repo.expenseDao.observeByRange(start, end, INCOME_YES, null), currency, exchangeRates
        ) { foods, manual, income, selected, exchange ->
            expenseStateForRecords(start, end, days, foods, manual, income, selected, exchange)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyState())

    /**
     * **首帧状态**：`stateIn` 的初始值，此刻 Room 的 flow 还没 emit 过。
     *
     * ⚠️ monthStart/monthEnd/daysInMonth 必须是**真实当月**，不能留空串 ——
     * 消费日历首帧就会拿 monthStart 去算 `DateUtils.dayOfWeek(...)`，
     * 空串会喂出 ParseException 把整页崩掉（2026-09-21 实测）。
     * 金额和列表留空是对的：还没查到数据，显示 0 而不是编造数字。
     */
    private fun emptyState(): ExpensesUiState {
        val start = DateUtils.startOfMonth(DateUtils.today())
        val dim = DateUtils.daysInMonth(start)
        val end = DateUtils.addDays(start, dim - 1)
        return ExpensesUiState(
            monthStart = start, monthEnd = end, daysInMonth = dim,
            foodTotal = 0.0, manualTotal = 0.0, incomeTotal = 0.0,
            foodCount = 0, manualCount = 0, incomeCount = 0,
            daily = emptyList(), dailyIncome = emptyList(),
            byCategory = emptyList(), byIncomeCategory = emptyList(), rows = emptyList()
        )
    }

    // ---- 记账分类（预置 + 自定义） ----

    /** 全部分类（支出与收入都在内，靠 isIncome 分边），随 Room 变化即时推送 */
    val categories: StateFlow<List<ExpenseCategoryEntity>> =
        repo.expenseCategoryDao.observeByUsage()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 新增自定义分类。排序号接在同类末尾。重名拒绝并回告——重名会让饼图把两条合成一条，看着像数据丢了 */
    fun addCategory(
        name: String,
        icon: String,
        color: Long,
        isIncome: Boolean,
        onResult: ((Boolean, String?) -> Unit)? = null
    ) {
        if (!repo.canEditRecords()) return
        val n = name.trim()
        if (n.isEmpty()) {
            onResult?.invoke(false, "请填写分类名称")
            return
        }
        write(onResult) {
            repo.expenseCategoryDao.saveCustom(ExpenseCategoryEntity(
                name = n, icon = icon, color = color,
                isIncome = if (isIncome) INCOME_YES else INCOME_NO
            ))
        }
    }

    fun updateCategory(
        entry: ExpenseCategoryEntity,
        name: String,
        icon: String,
        color: Long,
        onResult: ((Boolean, String?) -> Unit)? = null
    ) {
        if (!repo.canEditRecords()) return
        val n = name.trim()
        if (n.isEmpty()) {
            onResult?.invoke(false, "请填写分类名称")
            return
        }
        write(onResult) { repo.expenseCategoryDao.saveCustom(entry.copy(name = n, icon = icon, color = color)) }
    }

    /**
     * 删除自定义分类。**预置分类一律不允许删**——它们的名字被大量历史记录引用，
     * 删掉会让饼图整个失去区分度（全都回退成灰）。
     */
    fun deleteCategory(
        entry: ExpenseCategoryEntity,
        onResult: ((Boolean, String?) -> Unit)? = null
    ) {
        if (!repo.canEditRecords()) return
        if (entry.isDefault) {
            onResult?.invoke(false, "预置分类不能删除")
            return
        }
        write(onResult) { repo.expenseCategoryDao.delete(entry) }
    }

    /** 有多少条历史记录在用这个分类名（删除前提示影响面用） */
    suspend fun categoryUsage(name: String): Int = repo.expenseDao.countByCategory(name)

    // ---- 月份切换（与既有 左右箭头 + 横滑 一致） ----

    fun switchMonth(next: Boolean) {
        _dateRange.value = ExpenseDateRange.month(_dateRange.value.start.plusMonths(if (next) 1 else -1))
    }

    fun setMonth(month: String) {
        _dateRange.value = ExpenseDateRange.month(LocalDate.parse(DateUtils.startOfMonth(month)))
    }

    internal fun setDateRange(range: ExpenseDateRange) {
        _dateRange.value = range
    }

    // ---- 手动开销 CRUD ----

    fun add(
        amount: Double,
        date: String,
        category: String,
        note: String?,
        isIncome: Boolean = false,
        currency: ExpenseCurrency = ExpenseCurrency.CNY,
        onResult: ((Boolean, String?) -> Unit)? = null
    ) = write(onResult) {
        repo.expenseDao.insert(
            ExpenseEntryEntity(
                date = date, amount = amount, currency = currency.name,
                category = category.takeIf { it != "其他" },   // 默认值由查询层 COALESCE 归「其他」
                note = note?.takeIf { it.isNotBlank() },
                createdAt = DateUtils.nowMillis(),
                isIncome = if (isIncome) INCOME_YES else INCOME_NO
            )
        )
    }

    fun updateEntry(
        entry: ExpenseEntryEntity,
        amount: Double,
        date: String,
        category: String,
        note: String?,
        isIncome: Boolean,
        currency: ExpenseCurrency = ExpenseCurrency.fromCode(entry.currency),
        onResult: ((Boolean, String?) -> Unit)? = null
    ) = write(onResult) {
        // 走 repo.updateExpense 而不是直接 expenseDao.update：改一笔要盖同步时间戳，
        // 否则改动同步不出去（见 HealthRepository 里那段注释）
        repo.updateExpenseIfUnchanged(entry,
            entry.copy(
                date = date, amount = amount, currency = currency.name,
                category = category.takeIf { it != "其他" },
                note = note?.takeIf { it.isNotBlank() },
                isIncome = if (isIncome) INCOME_YES else INCOME_NO
            )
        )
    }

    fun delete(entry: ExpenseEntryEntity, onResult: ((Boolean, String?) -> Unit)? = null) =
        // 走仓库：删除要留下同步墓碑，否则这笔会从云端复活
        write(onResult) { repo.deleteExpense(entry) }

    fun delete(row: ExpenseRowItem, onResult: (Boolean, String?) -> Unit) {
        val manual = row.manual
        if (manual != null) delete(manual, onResult)
        else write(onResult) { repo.clearFoodExpense(checkNotNull(row.foodRecord)) }
    }

    /**
     * 撤销删除：把**原来那条**按原样插回去。
     *
     * 不能用 [add] 代替——那条路会生成新 id、新 createdAt，撤销后的记录在列表里
     * 会跳到「刚刚」的位置、时间也变了，本质上是「重新记了一笔」而不是「撤销」。
     * 这里带着原 id 插入：删除后该 id 是空的，Room 会原样写回，位置和时间都不变。
     */
    fun restore(entry: ExpenseEntryEntity, onResult: ((Boolean, String?) -> Unit)? = null) =
        // 走仓库：插回来的同时要把墓碑抹掉，否则下次上传会告诉服务端「这笔被删了」，
        // 云端标删 → 再同步回来本地又删一次，用户看到的是「撤销根本没生效」
        write(onResult) { repo.restoreExpense(entry) }

    companion object {
        /** 传给 DAO 的方向参数（必填，避免漏过滤把收入算进开销） */
        const val INCOME_NO = 0
        const val INCOME_YES = 1
    }
}
