package com.healthdiary.app.ui.assessment

import com.healthdiary.app.data.nutrition.RecordedNutrition
import com.healthdiary.app.data.nutrition.focus

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.HealthRepository
import com.healthdiary.app.data.ai.AiHttpException
import com.healthdiary.app.data.ai.AiRetry
import com.healthdiary.app.data.ai.AnalysisPrompts
import com.healthdiary.app.data.ai.OpenAiClient
import com.healthdiary.app.data.entity.AiAnalysisEntity
import com.healthdiary.app.data.entity.ExerciseRecordEntity
import com.healthdiary.app.ui.expenses.ExpensesViewModel
import com.healthdiary.app.util.Calculations
import com.healthdiary.app.util.DayEnergy
import com.healthdiary.app.util.DailyAdvice
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.isWorkout
import com.healthdiary.app.util.Format
import com.healthdiary.app.util.MealType
import com.healthdiary.app.util.recommend.FoodCandidatePool
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** 运动记录卡里的一行 */
data class ExerciseItem(
    val date: String,
    val name: String,
    val minutes: Float,
    val kcal: Float,
    val steps: Int
)

/**
 * 喂给 AI 起人格标签的**已算好**事实。
 *
 * 见 [AnalysisPrompts] 顶部的铁律：聚合数字一律在 Kotlin 侧算完再喂，绝不让模型自己算。
 */
data class PersonaFacts(
    val days: Int,
    val foodDays: Int,
    val exerciseDays: Int,
    val weightDays: Int,
    val sleepDays: Int,
    val mealHabit: String,
    val topExercise: String,
    val intakeAvg: Float,
    val targetIntake: Float,
    val gapAvg: Float,
    val exerciseTotal: Float,
    val weightStart: Float?,
    val weightEnd: Float?,
    val weightChange: Float?,
    val exerciseNames: List<String> = emptyList(),
    val foodNames: List<String> = emptyList(),
    val traits: List<PersonaTrait> = emptyList()
)

/**
 * 周报 / 月报：近 7 天或近 30 天的四张卡（人格标签 · 体重 · 热量 · 运动）。
 *
 * 纯展示，不参与任何计算逻辑，也不写回任何记录。
 */
data class WeeklyReport(
    val from: String,
    val to: String,
    val days: Int,
    /** 体重折线（升序，只含有记录的那些天） */
    val weightPoints: List<Pair<String, Float>>,
    val weightStart: Float?,
    val weightEnd: Float?,
    val weightChange: Float?,
    /** 每日摄入（升序，**没记录的那天补 0**，柱状图靠天数撑宽度） */
    val dailyKcal: List<Pair<String, Float>>,
    val targetIntake: Float,
    val intakeAvg: Float,
    val gapAvg: Float,
    val overTargetDays: Int,
    /** 运动记录（日期倒序） */
    val exerciseItems: List<ExerciseItem>,
    val exerciseTotal: Float,
    val exerciseDays: Int,
    val exerciseAvgMinutes: Float,
    // ---- 下面这些只喂「总结建议」卡：本地规则兜底 + AI 分析的输入 ----
    val proteinAvg: Float,
    val planDone: Int,
    val sleepAvgMinutes: Float,
    val sleepQualityAvg: Float,
    val expenseTotal: Double,
    val incomeTotal: Double,
    val netTotal: Double,
    // ---- 三块客观统计（只汇总，不评价。见 ui/assessment/ObjectiveStats.kt）----
    /** 按餐次分的记录条数，四个餐次都在（含 0 条） */
    val mealShares: List<MealShare>,
    /** 吃得最多、但不在计划候选池里的食物 TOP5 */
    val frequentOutsidePlan: List<FrequentFood>,
    /** 有「零食 / 饮品」分类记录的日期，供体重折线打点 */
    val treatDays: Set<String>,
    /** 本地规则版建议：既是 AI 生成中的占位，也是失败的兜底 */
    val summary: List<String>,
    val persona: PersonaFacts,
    val hasAnyData: Boolean,
    val waterTotalMl: Int = 0,
    val carbAvg: Float = 0f,
    val fatAvg: Float = 0f
)

/** 只关心「变了没有」；用泛型 `<T>` 而不是 `Flow<*>`，星投影下 `map` 的类型参数推不出来 */
private fun <T> Flow<T>.asTick(): Flow<Unit> = map { }

class WeeklyReportViewModel(
    private val repo: HealthRepository,
    private val container: AppContainer
) : ViewModel() {

    /** 相对周期：一律从今天往回数，不跟自然周 / 自然月走 */
    object Window {
        const val NEAR_7 = "near7"
        const val NEAR_30 = "near30"

        fun from(win: String, today: String): String =
            DateUtils.addDays(today, if (win == NEAR_30) -29 else -6)

        /** 本地规则版建议原本写死「本周」，窗口改成相对周期后得跟着变 */
        fun label(win: String): String = if (win == NEAR_30) "近 30 天" else "近 7 天"
    }

    private val _window = MutableStateFlow(Window.NEAR_7)
    val window: StateFlow<String> = _window.asStateFlow()

    val report: StateFlow<WeeklyReport?> =
        _window
            .flatMapLatest { win ->
                val to = DateUtils.today()
                val from = Window.from(win, to)
                // 以前是一次性读库，本页新增记录不会刷新。挂上数据变更信号，相关表变了就重算。
                dataChanges(from, to).conflate().mapLatest { withContext(Dispatchers.IO) { safeLoad(win) } }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** 只关心「变了没有」——Room 的 Flow 订阅时会立刻发初值，所以订阅即出数据 */
    private fun dataChanges(from: String, to: String): Flow<Unit> = merge(
        repo.foodRecordDao.observeByRange(from, to).asTick(),
        repo.exerciseDao.observeByRange(from, to).asTick(),
        repo.bodyDao.observeAll().asTick(),
        repo.heightDao.observeAll().asTick(),
        repo.sleepDao.observeAll().asTick(),
        repo.waterDao.observeTotalsByRange(from, to).asTick(),
        repo.expenseDao.observeByRange(from, to, ExpensesViewModel.INCOME_NO).asTick(),
        repo.expenseDao.observeByRange(from, to, ExpensesViewModel.INCOME_YES).asTick(),
        repo.exercisePlanDao.observeAllDone().asTick(),
        repo.profileDao.observe().asTick(),
        repo.stoolDao.observeDayCounts(from, to).asTick(),
        repo.intimacyDao.observeDayCounts(from, to).asTick(),
        repo.studyDao.observeByRange(from, to).asTick(),
        repo.noteDao.observeDatesInRange(from, to).asTick(),
        container.settingsStore.lockIntimacy.asTick(),
            container.settingsStore.planDeficitKcal.asTick()
    )

    fun setWindow(w: String) {
        if (_window.value != w) _window.value = w
    }

    // ---- 人格标签：整段区间只生成一次，成功后落 ai_analysis 缓存 ----

    private val _persona = MutableStateFlow<String?>(null)
    val persona: StateFlow<String?> = _persona.asStateFlow()

    /** 标签下面那行说明；没有标签时它就是状态/失败原因 */
    private val _personaNote = MutableStateFlow<String?>(null)
    val personaNote: StateFlow<String?> = _personaNote.asStateFlow()

    private val _personaBusy = MutableStateFlow(false)
    val personaBusy: StateFlow<Boolean> = _personaBusy.asStateFlow()

    /**
     * 已经发起过请求的区间键。
     * 作用是把「生成一次」钉死：报表本身会随任何数据变更重发，没有这个防抖，
     * 每记一笔饮食就会再打一次 AI。
     */
    private var personaRequested: String? = null

    // ⚠️ 总结建议的三个状态**必须声明在 init 之前**。
    // init 里的 `report.collect` 会在构造期就同步跑完第一轮（Main.immediate + StateFlow 订阅即发初值），
    // 那时如果这几个字段还没初始化，`_aiText.value = null` 就是 NPE —— 直接整页闪退，而且只在进页面时崩。
    private val _aiBusy = MutableStateFlow(false)
    val aiBusy: StateFlow<Boolean> = _aiBusy.asStateFlow()

    private val _aiText = MutableStateFlow<String?>(null)
    val aiText: StateFlow<String?> = _aiText.asStateFlow()

    private val _aiNote = MutableStateFlow<String?>(null)
    val aiNote: StateFlow<String?> = _aiNote.asStateFlow()

    init {
        viewModelScope.launch {
            report.collect { r ->
                _aiText.value = null
                _aiNote.value = null
                if (r != null && r.hasAnyData) {
                    // ⚠️ 2026-10-14：总结建议**改成进页面就自动生成**。
                    //
                    // 以前这里是「只读缓存」——没进过就别想看到东西，用户得先点一下按钮、
                    // 再等一次网络往返。周报这种「打开就是要看结论」的页面，
                    // 把等待挂在一次点击上没有任何道理：数据早就在本地算好了。
                    //
                    // 现在：缓存命中直接显示；没命中就在**后台协程**里生成（不挡首屏，
                    // 统计数字和图表照常立刻可见），生成完自动填进去。
                    ensureSummary(r)
                    ensurePersona(r)
                } else {
                    clearPersona()
                    summaryRequested = null
                    _aiText.value = null
                    _aiNote.value = null
                }
            }
        }
    }

    private fun clearPersona() {
        _persona.value = null
        _personaNote.value = null
        _personaBusy.value = false
        personaRequested = null
    }

    private fun ensurePersona(r: WeeklyReport) {
        val evidence = com.healthdiary.app.data.ai.PersonaEvidence(r.persona.foodDays, r.persona.exerciseDays,
            r.persona.weightDays, r.persona.sleepDays, r.persona.exerciseNames, r.persona.foodNames)
        val key = AnalysisPrompts.personaKey(r.from, r.to, fingerprint(r) + evidence.hashCode())
        if (personaRequested == key) return
        personaRequested = key
        _persona.value = null
        _personaNote.value = null

        viewModelScope.launch {
            if (!container.canGenerateMemberReports()) return@launch
            // 1) 先读缓存：同区间的聚合结果稳定，不设 TTL
            val cached = runCatching { repo.aiAnalysisDao.getByKey(key)?.text }.getOrNull()
                ?.let { AnalysisPrompts.readStored(it) }
            if (personaRequested != key) return@launch
            if (cached != null) {
                applyPersona(com.healthdiary.app.data.ai.PersonaGrounding.grounded(cached.split('\n'), evidence))
                return@launch
            }

            // 2) 没缓存就生成一次。失败**不自动重试**（重进本页会再试一次），
            //    否则一个一直失败的模型会被每记一笔饮食就调一次。
            val cfg = container.aiClientConfigOnce()
            if (personaRequested != key) return@launch
            if (!cfg.isConfigured) {
                applyPersona(com.healthdiary.app.data.ai.PersonaGrounding.fallback(evidence))
                return@launch
            }

            _personaBusy.value = true
            val f = r.persona
            val prompt = AnalysisPrompts.personaPrompt(
                from = r.from, to = r.to, days = f.days,
                foodDays = f.foodDays, exerciseDays = f.exerciseDays,
                weightDays = f.weightDays, sleepDays = f.sleepDays,
                mealHabit = f.mealHabit, topExercise = f.exerciseNames.ifEmpty { listOf(f.topExercise) }.joinToString("、"),
                intakeAvg = Format.kcal(f.intakeAvg),
                targetIntake = if (f.targetIntake > 0f) Format.kcal(f.targetIntake) else "未设置",
                gapAvg = Format.kcal(f.gapAvg),
                exerciseTotal = Format.kcal(f.exerciseTotal),
                weightLine = AnalysisPrompts.weightLine(
                    f.weightStart, f.weightEnd, f.weightChange,
                    samples = f.weightDays, days = f.days
                )
            )
            val client = OpenAiClient(cfg.apiKey, cfg.baseUrl, cfg.model)
            val res = AiRetry.withRetry {
                client.completeText(prompt, OpenAiClient.DEFAULT_TEXT_TOKENS)
            }
            if (personaRequested != key) return@launch
            _personaBusy.value = false

            res.fold(
                onSuccess = { raw ->
                    val lines = com.healthdiary.app.data.ai.PersonaGrounding.grounded(AnalysisPrompts.parsePersona(raw), evidence)
                    if (lines.isEmpty()) {
                        _personaNote.value = "AI 这次没给出标签 · 重进本页可再试"
                    } else {
                        applyPersona(lines)
                        // 存库带版本行、显示不带——混用会让卡上多出一行 "a2"
                        runCatching {
                            // 先清掉**同一区间**其它指纹留下的旧行：数据一变键就变，
                            // 不清的话每改一笔记录都会在表里留一份再也读不到的孤儿
                            repo.aiAnalysisDao.deleteByPrefix("persona:${r.from}_${r.to}:")
                            repo.aiAnalysisDao.insert(
                                AiAnalysisEntity(key, AnalysisPrompts.storedText(lines), DateUtils.nowMillis())
                            )
                        }
                    }
                },
                onFailure = { e ->
                    Log.e("EaseWeekly", "人格标签生成失败", e)
                    // 说清是哪类失败：429 是免费额度排队，别让用户以为「没反应」
                    applyPersona(com.healthdiary.app.data.ai.PersonaGrounding.fallback(evidence))
                }
            )
        }
    }

    private fun applyPersona(lines: List<String>) {
        _persona.value = lines.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() }
        _personaNote.value = lines.drop(1).joinToString(" ").trim().takeIf { it.isNotEmpty() }
    }

    // ---- 总结建议（按钮触发）。本地规则版 summary 作为加载中占位与失败兜底 ----
    // 三个状态字段声明在 init 之前（原因见那里），这里只有行为

    /** 「重新分析」每点一次换一个聚焦方向——只求模型「换个角度」是没用的，必须换输入 */
    private var focusIndex = 0

    /**
     * 已经为哪个缓存键发起过生成。**防的是「同一份报告并发生成两次」**——
     * 报告流在记一笔饮食、改一次体重时都会重新发射，没有这个守卫就会连发好几条请求。
     */
    private var summaryRequested: String? = null

    /**
     * 报告数据的**粗粒度指纹**：只取真正会进提示词的那几个数，并且各自按一个
     * 「变化了才值得重算」的步长取整。
     *
     * 步长不是拍脑袋：摄入 / 缺口 / 运动按 100 kcal，体重按 0.5 kg，睡眠按 30 分钟，
     * 花费按 50 元。低于这些的变化不足以改变一段总结的结论，重算只是白烧一次额度。
     */
    private fun fingerprint(r: WeeklyReport): String {
        fun q(v: Float, step: Float): Int = kotlin.math.round(v / step).toInt()
        return listOf(
            r.days, r.exerciseDays, r.planDone, r.weightPoints.size, r.overTargetDays,
            q(r.intakeAvg, 100f), q(r.gapAvg, 100f), q(r.exerciseTotal, 100f),
            q(r.proteinAvg, 5f), q(r.carbAvg, 5f), q(r.fatAvg, 5f),
            q(r.weightChange ?: 0f, 0.5f), q(r.sleepAvgMinutes, 30f),
            q(r.expenseTotal.toFloat(), 50f), q(r.netTotal.toFloat(), 50f)
        ).joinToString("_")
    }

    /** 进页面时的自动路径：有缓存就用，没有才生成。同一个键只发一次 */
    private fun ensureSummary(r: WeeklyReport) {
        val key = AnalysisPrompts.weeklyKey(r.from, r.to, fingerprint(r) + if (com.healthdiary.app.util.AppCopy.isEnglish()) ":en" else "")
        // ⚠️ 守卫**同步**置上，不能挪进协程里：报告流在记一笔饮食、改一次体重时都会
        // 重新发射，两次发射可能都在「读缓存」那一步还没回来时进来 ——
        // 那样两边都会认为「没生成过」，于是并发发两条一模一样的请求。
        if (summaryRequested == key) return
        summaryRequested = key
        viewModelScope.launch {
            val cached = runCatching { repo.aiAnalysisDao.getByKey(key)?.text }.getOrNull()
                ?.let { AnalysisPrompts.readStored(it) }
            if (cached != null) {
                if (_aiText.value == null) _aiText.value = cached
                return@launch
            }
            generateSummary(r, key)
        }
    }

    /** 手动「重新分析」：**绕过缓存**再生成一次，并换一个聚焦方向 */
    fun analyze() {
        val r = report.value ?: return
        if (!r.hasAnyData) return
        val key = AnalysisPrompts.weeklyKey(r.from, r.to, fingerprint(r) + if (com.healthdiary.app.util.AppCopy.isEnglish()) ":en" else "")
        summaryRequested = key
        generateSummary(r, key)
    }

    /**
     * 真正去要一次总结。
     *
     * ⚠️ **失败不自动重试**：这个函数由「进页面」和「点重新分析」两条路进来，
     * 都不是循环；模型一直失败也不会被反复调用。失败只写一句 [WeeklyReportViewModel._aiNote]，
     * 统计数字和图表完全不受影响（它们本来就来自本地计算）。
     */
    private fun generateSummary(r: WeeklyReport, key: String) {
        if (_aiBusy.value) return
        _aiBusy.value = true
        _aiNote.value = null
        viewModelScope.launch {
            if (!container.canGenerateMemberReports()) {
                _aiBusy.value = false
                _aiNote.value = "暂时无法解读报表"
                return@launch
            }
            val cfg = container.aiClientConfigOnce()
            if (!cfg.isConfigured) {
                _aiBusy.value = false
                _aiNote.value = "AI 未配置 · 去 设置 → AI 服务 填写 Key"
                return@launch
            }
            val profile = runCatching { repo.profileDao.get() }.getOrNull()
            val extraContext = buildString {
                appendLine("记录覆盖：饮食 ${r.persona.foodDays}/${r.days} 天、运动 ${r.exerciseDays} 天（共 ${r.exerciseItems.size} 次，平均每次 ${Format.num(r.exerciseAvgMinutes, 0)} 分钟）、体重 ${r.persona.weightDays} 天、睡眠 ${r.persona.sleepDays} 天")
                appendLine("三大营养素日均（按时段折算）：蛋白质 ${Format.grams(r.proteinAvg)} g / 碳水 ${Format.grams(r.carbAvg)} g / 脂肪 ${Format.grams(r.fatAvg)} g；超出目标天数：${r.overTargetDays} 天；饮水合计 ${Format.num(r.waterTotalMl / 1000f, 1)} L（日均 ${Format.num(r.waterTotalMl / 1000f / r.days.coerceAtLeast(1), 2)} L）")
                appendLine("餐次习惯：${r.persona.mealHabit}；主要运动：${r.persona.exerciseNames.take(5).joinToString("、").ifBlank { "暂无" }}")
                if (r.frequentOutsidePlan.isNotEmpty()) {
                    appendLine("高频常吃（计划外）：" + r.frequentOutsidePlan.take(5).joinToString("、") { "${it.name}(${it.count}次)" })
                }
                if (profile != null && profile.targetWeightKg > 0f && r.weightEnd != null) {
                    val diff = r.weightEnd - profile.targetWeightKg
                    appendLine("距离目标体重（${Format.weight(profile.targetWeightKg)} kg）：当前 ${Format.weight(r.weightEnd)} kg（差值 %+.1f kg）".format(diff))
                }
                if (r.dailyKcal.size >= 4) {
                    val mid = r.dailyKcal.size / 2
                    val firstAvg = r.dailyKcal.take(mid).map { it.second }.filter { it > 0f }.average().takeIf { !it.isNaN() }
                    val secondAvg = r.dailyKcal.drop(mid).map { it.second }.filter { it > 0f }.average().takeIf { !it.isNaN() }
                    if (firstAvg != null && secondAvg != null) {
                        appendLine("前后半段走势（仅统计有记录日）：前半段日均 ${Format.kcal(firstAvg.toFloat())} kcal → 后半段日均 ${Format.kcal(secondAvg.toFloat())} kcal")
                    }
                }
            }.trimEnd()
            val prompt = AnalysisPrompts.weeklyPrompt(
                from = r.from, to = r.to, days = r.days,
                weightLine = AnalysisPrompts.weightLine(
                    r.weightStart, r.weightEnd, r.weightChange,
                    samples = r.weightPoints.size,
                    days = r.days
                ),
                gapAvg = Format.kcal(r.gapAvg),
                intakeAvg = Format.kcal(r.intakeAvg),
                targetIntake = Format.kcal(r.targetIntake),
                proteinAvg = Format.grams(r.proteinAvg),
                exerciseTotal = Format.kcal(r.exerciseTotal),
                exerciseDays = r.exerciseDays,
                planDone = r.planDone,
                sleepAvg = Format.hm(r.sleepAvgMinutes.toInt()),
                sleepQuality = Format.num(r.sleepQualityAvg, 1),
                expense = Format.money(r.expenseTotal),
                income = Format.money(r.incomeTotal),
                net = Format.signedMoney(r.netTotal),
                timeOfDay = AnalysisPrompts.timeOfDay(java.time.LocalTime.now().hour),
                exerciseNote = AnalysisPrompts.exerciseNote(
                    r.exerciseTotal,
                    DailyAdvice.exerciseTargetKcal(r.gapAvg.roundToInt())
                ),
                // 换聚焦方向（确定性），再把上一次的分析也喂回去（辅助）
                focus = AnalysisPrompts.FOCUS_AREAS[
                    focusIndex % AnalysisPrompts.FOCUS_AREAS.size
                ].also { focusIndex++ },
                previous = _aiText.value?.split('\n')?.filter { it.isNotBlank() } ?: emptyList(),
                extraContext = extraContext
            )
            val client = OpenAiClient(cfg.apiKey, cfg.baseUrl, cfg.model)
            val res = AiRetry.withRetry {
                client.completeText(prompt, OpenAiClient.ANALYSIS_TEXT_TOKENS, systemPrompt = com.healthdiary.app.util.AppCopy.proseSystemPrompt())
            }
            _aiBusy.value = false
            res.fold(
                onSuccess = { raw ->
                    val lines = AnalysisPrompts.parse(raw)
                    if (lines.isEmpty()) {
                        _aiNote.value = "AI 这次没给出可用内容 · 稍后再试"
                    } else {
                        // ⚠️ 存库带版本行、显示不带——混用会让卡片上多一行 "a2"
                        _aiText.value = lines.joinToString("\n")
                        runCatching {
                            repo.aiAnalysisDao.insert(
                                AiAnalysisEntity(key, AnalysisPrompts.storedText(lines), DateUtils.nowMillis())
                            )
                        }
                    }
                },
                onFailure = { e ->
                    Log.e("EaseWeekly", "AI 分析失败", e)
                    // 说清是哪类失败：429 是免费额度排队，别让用户以为「点了没反应」
                    _aiNote.value = when {
                        e is AiHttpException && e.code == 429 ->
                            "刷新失败：免费模型排队中（稍后再试或换个模型）"
                        e is AiHttpException -> "刷新失败（HTTP ${e.code}）"
                        else -> "刷新失败：没能连上 AI 服务"
                    }
                }
            )
        }
    }

    /** 入口处捕获一切异常：任何原因都不允许「点开报表闪退」，失败记录日志并回退为空档安全数据 */
    private suspend fun safeLoad(win: String): WeeklyReport = try {
        load(win)
    } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel
    } catch (t: Throwable) {
        Log.e("EaseWeekly", "报表加载失败", t)
        val to = DateUtils.today()
        val from = Window.from(win, to)
        emptyReport(from, to, DateUtils.daysBetween(from, to))
    }

    private fun emptyReport(from: String, to: String, days: Int) = WeeklyReport(
        from = from, to = to, days = days,
        weightPoints = emptyList(), weightStart = null, weightEnd = null, weightChange = null,
        dailyKcal = emptyList(), targetIntake = 0f, intakeAvg = 0f, gapAvg = 0f, overTargetDays = 0,
        exerciseItems = emptyList(), exerciseTotal = 0f, exerciseDays = 0, exerciseAvgMinutes = 0f,
        proteinAvg = 0f, planDone = 0, sleepAvgMinutes = 0f, sleepQualityAvg = 0f,
        expenseTotal = 0.0, incomeTotal = 0.0, netTotal = 0.0,
        mealShares = mealSharesOf(emptyList()),
        frequentOutsidePlan = emptyList(),
        treatDays = emptySet(),
        summary = listOf("本时段暂无记录 · 坚持记录即可获得总结建议"),
        persona = PersonaFacts(
            days = days, foodDays = 0, exerciseDays = 0, weightDays = 0, sleepDays = 0,
            mealHabit = "没有饮食记录", topExercise = "暂无",
            intakeAvg = 0f, targetIntake = 0f, gapAvg = 0f, exerciseTotal = 0f,
            weightStart = null, weightEnd = null, weightChange = null
        ),
        hasAnyData = false
    )

    private suspend fun load(win: String): WeeklyReport {
        val to = DateUtils.today()
        val from = Window.from(win, to)
        val days = DateUtils.daysBetween(from, to)

        val foods = repo.foodRecordDao.byRange(from, to)
        // ⚠️ **只要真锻炼**：这份列表喂给运动消耗、运动次数、运动天数、最常做的运动，
        // 全是「运动」语义。把「日常」混进来，一个人走几天路周报里就成了「运动达人」。
        // 在源头过滤而不是在每个统计处各筛一遍——那些地方迟早会漏掉一个
        val exercises = repo.exerciseDao.byRange(from, to).filter { it.isWorkout }
        val waterTotalMl = repo.waterDao.observeTotalsByRange(from, to).first().sumOf { it.total }
        val bodies = repo.bodyDao.getAllAsc().filter { it.date in from..to }
        val sleeps = repo.sleepDao.byRange(from, to)
        val manualExpenses = repo.expenseDao.byRange(from, to, ExpensesViewModel.INCOME_NO)
        val stoolCounts = repo.stoolDao.observeDayCounts(from, to).first()
        val intimacyCounts = if (container.settingsStore.lockIntimacy.first()) emptyList()
            else repo.intimacyDao.observeDayCounts(from, to).first()
        val studyDays = repo.studyDao.byRange(from, to).map { it.date }.distinct().size
        val noteDays = repo.noteDao.observeDatesInRange(from, to).first().size
        val waterDays = repo.waterDao.observeTotalsByRange(from, to).first().count { it.total > 0 }
        val incomeEntries = repo.expenseDao.byRange(from, to, ExpensesViewModel.INCOME_YES)
        val planDone = repo.exercisePlanDao.getAllDone().count { it.date in from..to }

        val profile = repo.profileDao.get()
        val metrics = repo.currentMetricsOnce()

        // 逐日热量账（统一口径，见 `util/DailyEnergy.kt`）：每一天**只按那一天自己的**
        // 饮食与运动记录算。所以「昨天练的」不会算到今天，删掉一条记录历史也会跟着变，
        // 重启 App 不会重复累加——不存在存下来的汇总值可以跟原始记录打架。
        val energyByDate: Map<String, DayEnergy> =
            if (profile != null && metrics.isComplete) container.energy.byDate(from, to) else emptyMap()
        // 档案不全时全线回 0，与改动前一致（那时 tdee 也是 0）
        val targetIntake: Float = energyByDate.values.map { it.targetIntake }
            .takeIf { it.isNotEmpty() }?.average()?.toFloat() ?: 0f

        val intakeByDate = foods.groupBy { it.date }
            .mapValues { (_, list) -> list.sumOf { it.kcal.toDouble() }.toFloat() }
        val bodyByDate = bodies.groupBy { it.date }.mapValues { (_, list) -> list.last() }

        val dayList = (0 until days).map { DateUtils.addDays(from, it) }
        // 当天的「全天总消耗」：有档案就用统一口径算出来的值
        fun expenditureOf(day: String): Float = energyByDate[day]?.expenditure ?: 0f
        val dailyKcal = dayList.map { it to (intakeByDate[it] ?: 0f) }
        val weightPoints = dayList.mapNotNull { d -> bodyByDate[d]?.let { d to it.weightKg } }

        val weightStart = weightPoints.firstOrNull()?.second
        val weightEnd = weightPoints.lastOrNull()?.second
        val weightChange =
            if (weightStart != null && weightEnd != null && weightPoints.size >= 2) {
                weightEnd - weightStart
            } else null

        val exerciseItems = exercises
            .sortedWith(compareByDescending<ExerciseRecordEntity> { it.date }.thenByDescending { it.id })
            .map { ExerciseItem(it.date, it.exerciseName, it.minutes, it.kcal, it.steps) }
        val exerciseTotal = exercises.sumOf { it.kcal.toDouble() }.toFloat()
        val exerciseDays = exercises.map { it.date }.distinct().size
        // 空列表 average() 是 NaN，会绕过界面上的空态判断：显式回退 0
        val exerciseAvgMinutes = if (exercises.isEmpty()) 0f
        else exercises.map { it.minutes.toDouble() }.average().toFloat()

        val intakeAvg = if (foods.isEmpty()) 0f
        else foods.sumOf { it.kcal.toDouble() }.toFloat() / days
        // 日均缺口 = 逐日「全天总消耗 − 当天摄入」再取平均——和首页/热量详情页逐日对齐。
        // 目标摄入是逐日算的（装了运动的那天消耗更高、能吃的也更多），
        // 上面的 `targetIntake` 只是给柱状图那条虚线用的区间均值。
        val gapAvg = dayList
            .map { Calculations.dailyGap(expenditureOf(it), intakeByDate[it] ?: 0f) }
            .average().toFloat()
        val overTargetDays = dayList.count { day ->
            val target = energyByDate[day]?.targetIntake ?: targetIntake
            target > 0f && (intakeByDate[day] ?: 0f) > target
        }

        val nutrition = RecordedNutrition.total(foods)
        val proteinAvg = nutrition.protein / days
        val sleepAvgMinutes = if (sleeps.isEmpty()) 0f
        else sleeps.map { it.durationMinutes.toDouble() }.average().toFloat()
        val sleepQualityAvg = if (sleeps.isEmpty()) 0f
        else sleeps.map { it.quality.toDouble() }.average().toFloat()
        val expenseTotal = foods.filter { it.price != null }.sumOf { it.price!! } +
            manualExpenses.sumOf { it.amount }
        val incomeTotal = incomeEntries.sumOf { it.amount }

        val hasAnyData = waterTotalMl > 0 || foods.isNotEmpty() || exercises.isNotEmpty() ||
            weightPoints.isNotEmpty() || sleeps.isNotEmpty() ||
            manualExpenses.isNotEmpty() || incomeEntries.isNotEmpty() || stoolCounts.isNotEmpty() ||
            intimacyCounts.isNotEmpty() || studyDays > 0 || noteDays > 0

        val persona = PersonaFacts(
            days = days,
            foodDays = foods.map { it.date }.distinct().size,
            exerciseDays = exerciseDays,
            weightDays = weightPoints.size,
            sleepDays = sleeps.map { it.date }.distinct().size,
            mealHabit = mealHabit(foods.groupingBy { it.mealType }.eachCount(), foods.size),
            topExercise = exercises.groupingBy { it.exerciseName }.eachCount()
                .maxByOrNull { it.value }?.key ?: "暂无",
            intakeAvg = intakeAvg,
            targetIntake = targetIntake,
            gapAvg = gapAvg,
            exerciseTotal = exerciseTotal,
            weightStart = weightStart,
            weightEnd = weightEnd,
            weightChange = weightChange,
            exerciseNames = exercises.map { it.exerciseName }.distinct(),
            foodNames = foods.map { it.foodName }.distinct(),
            traits = personaTraits(foods.map { it.date }.distinct().size, foods.size, exerciseDays, exercises.size,
                weightPoints.size, sleeps.map { it.date }.distinct().size, waterDays, studyDays, noteDays,
                manualExpenses.map { it.date }.distinct().size, stoolCounts.size, stoolCounts.sumOf { it.count },
                intimacyCounts.size, intimacyCounts.sumOf { it.count }, exercises.map { it.exerciseName }).let { base ->
                    val sports = exercises.groupBy { sportPersona(it.exerciseName).first }.map { (kind, entries) ->
                        val title = sportPersona(entries.first().exerciseName).second
                        val covered = entries.map { it.date }.distinct().size
                        PersonaTrait(kind, title, "${covered}天 · ${entries.size}次运动记录", covered, entries.size)
                    }
                    (base.filterNot { it.kind in setOf("exercise", "yoga", "rope", "incline", "cycling") } + sports)
                        .sortedWith(compareByDescending<PersonaTrait> { it.days }.thenByDescending { it.count }.thenBy { it.kind })
                }
        )

        return WeeklyReport(
            from = from, to = to, days = days,
            weightPoints = weightPoints,
            weightStart = weightStart, weightEnd = weightEnd, weightChange = weightChange,
            dailyKcal = dailyKcal,
            targetIntake = targetIntake, intakeAvg = intakeAvg, gapAvg = gapAvg,
            overTargetDays = overTargetDays,
            exerciseItems = exerciseItems,
            exerciseTotal = exerciseTotal, exerciseDays = exerciseDays,
            exerciseAvgMinutes = exerciseAvgMinutes,
            proteinAvg = proteinAvg, planDone = planDone,
            sleepAvgMinutes = sleepAvgMinutes, sleepQualityAvg = sleepQualityAvg,
            expenseTotal = expenseTotal, incomeTotal = incomeTotal, netTotal = expenseTotal - incomeTotal,
            mealShares = mealSharesOf(foods),
            frequentOutsidePlan = frequentOutsidePlan(foods, planFoodNames()),
            treatDays = treatDaysOf(foods),
            summary = DailyAdvice.weeklySummary(
                weightChange = weightChange,
                gapAvg = gapAvg,
                exerciseTotal = exerciseTotal,
                exerciseDays = exerciseDays,
                planDone = planDone,
                sleepAvgMinutes = sleepAvgMinutes,
                sleepQualityAvg = sleepQualityAvg,
                label = Window.label(win)
            ) + listOfNotNull(nutrition.focus().periodAdvice.takeIf { foods.isNotEmpty() }),
            persona = persona,
            hasAnyData = hasAnyData,
            waterTotalMl = waterTotalMl,
            carbAvg = nutrition.carb / days,
            fatAvg = nutrition.fat / days
        )
    }

    /**
     * 「专属减肥计划」当初会推荐到的食物名集合。
     *
     * ## 为什么是「候选池」而不是「今天推荐的那 3 条」
     *
     * 计划页每次只随机给 3 条（`count = 3`），拿它当「可吃清单」的话，
     * 「没进过计划」这个判断会**天天不一样**——同一个食物今天没被抽中、
     * 明天被抽中就换了个说法。候选池是稳定且可复现的：它 = 食物库 / 自建食材 /
     * 食物本 / 常吃 / 自定义食物这几路来源，跟随机无关。
     *
     * `portionHabits` / `priceHistory` 不传：那两个只影响**排序打分**，
     * 不影响一个候选能不能进池子（见 `FoodCandidatePool.build` 的实现——
     * 它只按来源加、按分类过滤）。
     *
     * 建不出来时返回空集，[frequentOutsidePlan] 收到空集会直接返回空列表——
     * 那比拿一个残缺的池子去判「没进过计划」、把一堆正常的食物列出来好。
     */
    private suspend fun planFoodNames(): Set<String> = runCatching {
        val prefs = container.settingsStore.recommendPrefsOnce()
        FoodCandidatePool.build(
            prefs = prefs,
            seedFoods = repo.foodDao.getAll(),
            assetEntries = container.nutritionDb.all(),
            foodBook = repo.foodBookDao.getAll(),
            favorites = repo.favoriteFoodDao.getAll()
        ).mapTo(HashSet()) { it.name }
    }.getOrDefault(emptySet())

    /**
     * 把餐次分布说成一句人话。
     *
     * `food_record` 只存了餐次、**没存几点吃的**，所以这里绝不能说「几点吃饭」——
     * 模型拿到「晚餐最多」很容易顺着编出「你经常宵夜」，那是我没有的数据。
     */
    private fun mealHabit(counts: Map<String, Int>, total: Int): String {
        if (total <= 0) return "没有饮食记录"
        val top = counts.maxByOrNull { it.value } ?: return "没有饮食记录"
        val snack = counts[MealType.SNACK] ?: 0
        val pct = (snack * 100.0 / total).toInt()
        return "${MealType.label(top.key)}记录最多（${top.value} 条），加餐 $snack 条（占 $pct%）"
    }
}
