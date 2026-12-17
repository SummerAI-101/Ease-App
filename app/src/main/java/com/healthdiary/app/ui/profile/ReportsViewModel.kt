package com.healthdiary.app.ui.profile

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.HealthRepository
import com.healthdiary.app.data.ai.AiHttpException
import com.healthdiary.app.data.ai.AiRetry
import com.healthdiary.app.data.ai.AnalysisPrompts
import com.healthdiary.app.data.ai.OpenAiClient
import com.healthdiary.app.data.ai.PersonaEvidence
import com.healthdiary.app.data.ai.PersonaGrounding
import com.healthdiary.app.data.entity.AiAnalysisEntity
import com.healthdiary.app.data.entity.ExerciseRecordEntity
import com.healthdiary.app.data.nutrition.RecordedNutrition
import com.healthdiary.app.data.nutrition.focus
import com.healthdiary.app.ui.assessment.ExerciseItem
import com.healthdiary.app.ui.assessment.FrequentFood
import com.healthdiary.app.ui.assessment.MealShare
import com.healthdiary.app.ui.assessment.PersonaFacts
import com.healthdiary.app.ui.assessment.PersonaTrait
import com.healthdiary.app.ui.assessment.frequentOutsidePlan
import com.healthdiary.app.ui.assessment.mealSharesOf
import com.healthdiary.app.ui.assessment.personaTraits
import com.healthdiary.app.ui.assessment.sportPersona
import com.healthdiary.app.ui.assessment.treatDaysOf
import com.healthdiary.app.ui.components.ReportDayRow
import com.healthdiary.app.ui.expenses.ExpensesViewModel
import com.healthdiary.app.util.Calculations
import com.healthdiary.app.util.DailyAdvice
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.DayEnergy
import com.healthdiary.app.util.Format
import com.healthdiary.app.util.MealType
import com.healthdiary.app.util.isWorkout
import com.healthdiary.app.util.recommend.FoodCandidatePool
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Saved XiaoYi interpretation record for persistent browsing. */
data class AnalysisHistoryItem(
    val cacheKey: String,
    val periodLabel: String,
    val from: String,
    val to: String,
    val text: String,
    val generatedAt: Long,
    val timeLabel: String
)

data class ReportData(
    val from: String,
    val to: String,
    val days: Int,
    val intakeTotal: Float,
    val intakeAvg: Float,
    val exerciseTotal: Float,
    val exerciseAvg: Float,
    val gapAvg: Float,
    val waterTotal: Int,
    val expenseTotal: Double,
    val incomeTotal: Double,
    val netTotal: Double,
    val proteinAvg: Float,
    val carbAvg: Float,
    val fatAvg: Float,
    val weightStart: Float?,
    val weightEnd: Float?,
    val weightChange: Float?,
    val sleepAvgMinutes: Float,
    val sleepQualityAvg: Float,
    val sleepDays: Int,
    val napTotalMinutes: Int,
    val napCount: Int,
    val combinedSleepAvgMinutes: Float,
    val rows: List<ReportDayRow>,
    val hasAnyData: Boolean,
    val workoutCount: Int = 0,
    val hasFoodRecords: Boolean = false,
    // Merged weekly/monthly report fields
    val targetIntake: Float = 0f,
    val onTargetDays: Int = 0,
    val overTargetDays: Int = 0,
    val exerciseItems: List<ExerciseItem> = emptyList(),
    val exerciseDays: Int = 0,
    val exerciseAvgMinutes: Float = 0f,
    val exerciseTotalMinutes: Float = 0f,
    val planDone: Int = 0,
    val mealShares: List<MealShare> = mealSharesOf(emptyList()),
    val frequentOutsidePlan: List<FrequentFood> = emptyList(),
    val treatDays: Set<String> = emptySet(),
    val summary: List<String> = emptyList(),
    val persona: PersonaFacts = PersonaFacts(
        days = 7, foodDays = 0, exerciseDays = 0, weightDays = 0, sleepDays = 0,
        mealHabit = "没有饮食记录", topExercise = "暂无",
        intakeAvg = 0f, targetIntake = 0f, gapAvg = 0f, exerciseTotal = 0f,
        weightStart = null, weightEnd = null, weightChange = null
    ),
    val crossInsights: List<com.healthdiary.app.data.ai.CrossMetricInsight> = emptyList()
)

private fun <T> Flow<T>.asTick(): Flow<Unit> = map { }

class ReportsViewModel(
    private val repo: HealthRepository,
    private val container: AppContainer
) : ViewModel() {

    object Range {
        const val DAY = "day"
        const val WEEK = "week"
        const val MONTH = "month"
        const val THIRTY = "thirty"
    }

    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()
    private val retryToken = MutableStateFlow(0)
    fun retry() { retryToken.value++ }

    private val _range = MutableStateFlow(Range.WEEK)
    val range: StateFlow<String> = _range.asStateFlow()

    private val _date = MutableStateFlow(DateUtils.today())
    val date: StateFlow<String> = _date.asStateFlow()

    /** 周视图细分：true=近 7 天滚动（默认），false=自然周 */
    private val _weekRolling = MutableStateFlow(true)
    val weekRolling: StateFlow<Boolean> = _weekRolling.asStateFlow()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val aggregates: Flow<ReportData> =
        combine(_range, _date, _weekRolling, retryToken) { r, d, roll, _ -> Triple(r, d, roll) }
            .flatMapLatest { (r, d, roll) ->
                val (from, to) = bounds(r, d, roll)
                reportTriggers(from, to).conflate().mapLatest { withContext(Dispatchers.IO) { load(r, d, roll) } }
            }
    private val _report = MutableStateFlow<ReportData?>(null)
    val report = _report.asStateFlow()

    private fun reportTriggers(from: String, to: String): Flow<Unit> = flow {
        emit(Unit)
        dataChanges(from, to).drop(1).collect { emit(Unit) }
    }

    private fun dataChanges(from: String, to: String): Flow<Unit> {
        // Wait for one emission from each observer before the initial aggregate.
        // Later changes still invalidate the selected interval.
        return combine(
            repo.foodRecordDao.observeByRange(from, to).asTick(),
            repo.exerciseDao.observeByRange(from, to).asTick(),
            repo.expenseDao.observeByRange(from, to, ExpensesViewModel.INCOME_NO).asTick(),
            repo.expenseDao.observeByRange(from, to, ExpensesViewModel.INCOME_YES).asTick(),
            repo.waterDao.observeTotalsByRange(from, to).asTick(),
            repo.sleepDao.observeAll().asTick(),
            repo.sleepNapDao.observeAll().asTick(),
            repo.bodyDao.observeAll().asTick(),
            repo.heightDao.observeAll().asTick(),
            repo.exercisePlanDao.observeAllDone().asTick(),
            repo.stoolDao.observeDayCounts(from, to).asTick(),
            repo.intimacyDao.observeDayCounts(from, to).asTick(),
            repo.studyDao.observeByRange(from, to).asTick(),
            repo.noteDao.observeDatesInRange(from, to).asTick(),
            repo.profileDao.observe().asTick(),
            container.settingsStore.lockIntimacy.asTick(),
            container.settingsStore.planDeficitKcal.asTick()
        ) { Unit }
    }

    // ---- 人格标签（区间缓存，不重复调用） ----

    private val _persona = MutableStateFlow<String?>(null)
    val persona: StateFlow<String?> = _persona.asStateFlow()

    private val _personaNote = MutableStateFlow<String?>(null)
    val personaNote: StateFlow<String?> = _personaNote.asStateFlow()

    private val _personaBusy = MutableStateFlow(false)
    val personaBusy: StateFlow<Boolean> = _personaBusy.asStateFlow()

    private var personaRequested: String? = null

    // ---- 小易深度解读 + 持久化历史记录 ----

    private val _aiBusy = MutableStateFlow(false)
    val aiBusy: StateFlow<Boolean> = _aiBusy.asStateFlow()

    private val _aiText = MutableStateFlow<String?>(null)
    val aiText: StateFlow<String?> = _aiText.asStateFlow()

    private val _aiGeneratedAt = MutableStateFlow<Long?>(null)
    val aiGeneratedAt: StateFlow<Long?> = _aiGeneratedAt.asStateFlow()

    private val _aiNote = MutableStateFlow<String?>(null)
    val aiNote: StateFlow<String?> = _aiNote.asStateFlow()

    private val _selectedHistory = MutableStateFlow<AnalysisHistoryItem?>(null)
    val selectedHistory: StateFlow<AnalysisHistoryItem?> = _selectedHistory.asStateFlow()

    private val _analysisHistory = MutableStateFlow<List<AnalysisHistoryItem>>(emptyList())
    val analysisHistory = _analysisHistory.asStateFlow()
    private val historyReady = kotlinx.coroutines.CompletableDeferred<Unit>()
    private var focusIndex = 0

    init {
        viewModelScope.launch {
            try {
                repo.aiAnalysisDao.observeReportAnalyses().collect { entries ->
                    _analysisHistory.value = parseHistoryItems(entries)
                    historyReady.complete(Unit)
                }
            } finally {
                historyReady.complete(Unit)
            }
        }
        viewModelScope.launch {
            var previousKey: String? = null
            aggregates.distinctUntilChanged().collectLatest { r ->
                val key = AnalysisPrompts.reportKey(range.value, r.from, r.to)
                if (r.hasAnyData) {
                    val entity = coroutineScope {
                        val historyJob = async { historyReady.await() }
                        val entityJob = async { runCatching { repo.aiAnalysisDao.getByKey(key) }.getOrNull() }
                        val personaJob = async { preparePersona(r) }
                        historyJob.await()
                        personaJob.await()
                        entityJob.await()
                    }
                    val stored = entity?.text?.let { AnalysisPrompts.readStored(it) }
                    if (stored != null || previousKey != key) {
                        _aiText.value = stored
                        _aiGeneratedAt.value = if (stored == null) null else entity.generatedAt
                    }
                } else {
                    clearPersona()
                    _aiText.value = null
                    _aiGeneratedAt.value = null
                }
                if (previousKey != key) {
                    _aiNote.value = null
                    _selectedHistory.value = null
                }
                previousKey = key
                // Publish the period only after all local card content is ready.
                _report.value = r
            }
        }
    }

    fun selectHistory(item: AnalysisHistoryItem?) {
        _selectedHistory.value = item
    }

    private fun clearPersona() {
        _persona.value = null
        _personaNote.value = null
        _personaBusy.value = false
        personaRequested = null
    }

    private fun personaFingerprint(r: ReportData): String {
        fun q(v: Float, step: Float): Int = kotlin.math.round(v / step).toInt()
        return listOf(
            r.days, r.exerciseDays, r.planDone, r.rows.count { it.weightKg != null },
            r.overTargetDays, q(r.intakeAvg, 100f), q(r.gapAvg, 100f), q(r.exerciseTotal, 100f),
            q(r.weightChange ?: 0f, 0.5f)
        ).joinToString("_")
    }

    private suspend fun preparePersona(r: ReportData) {
        val f = r.persona
        val evidence = PersonaEvidence(f.foodDays, f.exerciseDays, f.weightDays, f.sleepDays, f.exerciseNames, f.foodNames)
        val key = AnalysisPrompts.personaKey(r.from, r.to, personaFingerprint(r) + evidence.hashCode())
        if (personaRequested == key) return
        val cached = runCatching { repo.aiAnalysisDao.getByKey(key)?.text }.getOrNull()
            ?.let { AnalysisPrompts.readStored(it) }
        kotlinx.coroutines.currentCoroutineContext().ensureActive()
        personaRequested = key
        _personaBusy.value = false
        if (cached != null) {
            applyPersona(PersonaGrounding.grounded(cached.split('\n'), evidence))
            return
        }
        // Keep the local status in place while an optional network analysis runs.
        applyPersona(PersonaGrounding.fallback(evidence))
        viewModelScope.launch {
            if (!container.canGenerateMemberReports()) return@launch
            val cfg = container.aiClientConfigOnce()
            if (personaRequested != key || !cfg.isConfigured) return@launch
            _personaBusy.value = true
            val prompt = AnalysisPrompts.personaPrompt(
                from = r.from, to = r.to, days = f.days,
                foodDays = f.foodDays, exerciseDays = f.exerciseDays,
                weightDays = f.weightDays, sleepDays = f.sleepDays,
                mealHabit = f.mealHabit,
                topExercise = f.exerciseNames.ifEmpty { listOf(f.topExercise) }.joinToString("、"),
                intakeAvg = Format.kcal(f.intakeAvg),
                targetIntake = if (f.targetIntake > 0f) Format.kcal(f.targetIntake) else "未设置",
                gapAvg = Format.kcal(f.gapAvg),
                exerciseTotal = Format.kcal(f.exerciseTotal),
                weightLine = AnalysisPrompts.weightLine(f.weightStart, f.weightEnd, f.weightChange, samples = f.weightDays, days = f.days)
            )
            val client = OpenAiClient(cfg.apiKey, cfg.baseUrl, cfg.model)
            val res = AiRetry.withRetry { client.completeText(prompt, OpenAiClient.DEFAULT_TEXT_TOKENS) }
            if (personaRequested != key) return@launch
            _personaBusy.value = false
            res.fold(
                onSuccess = { raw ->
                    val lines = PersonaGrounding.grounded(AnalysisPrompts.parsePersona(raw), evidence)
                    if (lines.isNotEmpty()) {
                        applyPersona(lines)
                        runCatching {
                            repo.aiAnalysisDao.deleteByPrefix("persona:${r.from}_${r.to}:")
                            repo.aiAnalysisDao.insert(AiAnalysisEntity(key, AnalysisPrompts.storedText(lines), DateUtils.nowMillis()))
                        }
                    } else {
                        applyPersona(PersonaGrounding.fallback(evidence))
                    }
                },
                onFailure = { e ->
                    Log.e("EaseReport", "人格标签生成失败", e)
                    applyPersona(PersonaGrounding.fallback(evidence))
                }
            )
        }
    }

    private fun applyPersona(lines: List<String>) {
        _persona.value = lines.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() }
        _personaNote.value = lines.drop(1).joinToString(" ").trim().takeIf { it.isNotEmpty() }
    }

    /** 手动生成/刷新本区间的 AI 分析，同时保留历史记录不覆盖旧解读 */
    fun analyze() {
        if (_aiBusy.value) return
        val r = report.value ?: return
        if (!r.hasAnyData) return
        _selectedHistory.value = null
        _aiBusy.value = true
        _aiNote.value = null
        viewModelScope.launch {
            val currentRange = range.value
            val key = AnalysisPrompts.reportKey(currentRange, r.from, r.to)
            if (!container.canGenerateMemberReports()) {
                _aiBusy.value = false
                _aiNote.value = "暂时无法解读报表"
                return@launch
            }
            val cfg = container.aiClientConfigOnce()
            if (!cfg.isConfigured) {
                _aiBusy.value = false
                _aiNote.value = "AI 未配置，去 设置 → AI 服务 填写 Key"
                return@launch
            }
            val profile = runCatching { repo.profileDao.get() }.getOrNull()
            val recordedFoodDays = r.rows.count { it.intake > 0f }
            val activeWorkoutDays = r.rows.count { it.exercise > 0f }
            val recordedIntakeAvg = if (recordedFoodDays > 0) r.intakeTotal / recordedFoodDays else 0f
            val extraContext = buildString {
                appendLine("记录覆盖：饮食 $recordedFoodDays/${r.days} 天（有记录日均摄入 ${Format.kcal(recordedIntakeAvg)} kcal）、专项运动 $activeWorkoutDays 天（共 ${r.workoutCount} 次）、睡眠 ${r.sleepDays} 天")
                if (r.sleepDays > 0) {
                    appendLine("睡眠明细：夜间平均 ${Format.hm(r.sleepAvgMinutes.toInt())}（质量 ${Format.num(r.sleepQualityAvg, 1)}/5），小睡 ${r.napCount} 次共 ${r.napTotalMinutes} 分钟")
                }
                if (r.frequentOutsidePlan.isNotEmpty()) {
                    appendLine("高频常吃：" + r.frequentOutsidePlan.take(5).joinToString("、") { "${it.name}(${it.count}次)" })
                }
                if (profile != null && profile.targetWeightKg > 0f && r.weightEnd != null) {
                    val diff = r.weightEnd - profile.targetWeightKg
                    appendLine("目标体重：${Format.weight(profile.targetWeightKg)} kg，当前 ${Format.weight(r.weightEnd)} kg（距目标 %+.1f kg）".format(diff))
                }
                if (r.rows.size >= 4) {
                    val mid = r.rows.size / 2
                    val firstIn = r.rows.take(mid).map { it.intake }.filter { it > 0f }.average().takeIf { !it.isNaN() }
                    val secondIn = r.rows.drop(mid).map { it.intake }.filter { it > 0f }.average().takeIf { !it.isNaN() }
                    val firstEx = r.rows.take(mid).count { it.exercise > 0f }
                    val secondEx = r.rows.drop(mid).count { it.exercise > 0f }
                    if (firstIn != null && secondIn != null) {
                        appendLine("前后半段走势：前半段有记录日均摄入 ${Format.kcal(firstIn.toFloat())} kcal（运动 ${firstEx} 天）→ 后半段日均摄入 ${Format.kcal(secondIn.toFloat())} kcal（运动 ${secondEx} 天）")
                    }
                }
            }.trimEnd()
            val rangeTag = when (currentRange) {
                Range.DAY -> "按天"
                Range.WEEK -> if (_weekRolling.value) "近 7 天" else "自然周"
                Range.THIRTY -> "近 30 天"
                else -> "自然月"
            }
            val prompt = AnalysisPrompts.reportPrompt(
                from = r.from, to = r.to, days = r.days,
                rangeLabel = rangeTag,
                weightLine = AnalysisPrompts.weightLine(
                    r.weightStart, r.weightEnd, r.weightChange,
                    samples = r.rows.count { it.weightKg != null },
                    days = r.days
                ),
                gapAvg = Format.kcal(r.gapAvg),
                intakeAvg = Format.kcal(r.intakeAvg),
                exerciseAvg = Format.kcal(r.exerciseAvg),
                proteinAvg = Format.grams(r.proteinAvg),
                carbAvg = Format.grams(r.carbAvg),
                fatAvg = Format.grams(r.fatAvg),
                waterL = Format.num(r.waterTotal / 1000f / r.days.coerceAtLeast(1), 2),
                expense = Format.money(r.expenseTotal),
                income = Format.money(r.incomeTotal),
                net = Format.signedMoney(r.netTotal),
                timeOfDay = AnalysisPrompts.timeOfDay(java.time.LocalTime.now().hour),
                exerciseNote = AnalysisPrompts.exerciseNote(
                    r.exerciseTotal,
                    DailyAdvice.exerciseTargetKcal(r.gapAvg.roundToInt())
                ),
                focus = AnalysisPrompts.FOCUS_AREAS[
                    focusIndex % AnalysisPrompts.FOCUS_AREAS.size
                ].also { focusIndex++ },
                previous = _aiText.value?.split('\n')?.filter { it.isNotBlank() } ?: emptyList(),
                extraContext = extraContext
            )
            val client = OpenAiClient(cfg.apiKey, cfg.baseUrl, cfg.model)
            val res = AiRetry.withRetry {
                client.completeText(prompt, OpenAiClient.ANALYSIS_TEXT_TOKENS)
            }
            _aiBusy.value = false
            res.fold(
                onSuccess = { raw ->
                    val lines = AnalysisPrompts.parse(raw)
                    if (lines.isEmpty()) {
                        _aiNote.value = "AI 这次没给出可用内容 · 稍后再试"
                    } else {
                        val now = DateUtils.nowMillis()
                        val stored = AnalysisPrompts.storedText(lines)
                        _aiText.value = lines.joinToString("\n")
                        _aiGeneratedAt.value = now
                        val histRange = if (currentRange == Range.WEEK && _weekRolling.value) "near7" else currentRange
                        val historyKey = "report_hist:$histRange:${r.from}_${r.to}:$now"
                        runCatching {
                            repo.aiAnalysisDao.insert(AiAnalysisEntity(key, stored, now))
                            repo.aiAnalysisDao.insert(AiAnalysisEntity(historyKey, stored, now))
                        }
                    }
                },
                onFailure = { e ->
                    Log.e("EaseReport", "AI 分析失败", e)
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

    fun setRange(r: String) { _range.value = r }
    fun setDate(d: String) { _date.value = d }
    fun setWeekRolling(rolling: Boolean) { if (_weekRolling.value != rolling) _weekRolling.value = rolling }

    fun shiftAnchor(backward: Boolean) {
        val anchor = LocalDate.parse(_date.value)
        val step = if (backward) -1L else 1L
        val shifted = when (_range.value) {
            Range.WEEK -> anchor.plusWeeks(step).let { week ->
                if (_weekRolling.value) week else week.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
            }
            Range.THIRTY -> anchor.plusDays(30 * step)
            Range.MONTH -> anchor.plusMonths(step).with(TemporalAdjusters.lastDayOfMonth())
            else -> anchor.plusDays(step)
        }
        _date.value = minOf(shifted, LocalDate.parse(DateUtils.today())).toString()
    }

    private suspend fun load(range: String, anchor: String, rolling: Boolean = false): ReportData = try {
        loadOrThrow(range, anchor, rolling).also { _error.value = null }
    } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel } catch (t: Throwable) {
        _error.value = "记录读取失败 · 请重试"
        Log.e("EaseReport", "报表数据加载失败 range=$range anchor=$anchor", t)
        val (from, to) = bounds(range, anchor, rolling)
        ReportData(
            from = from, to = to, days = DateUtils.daysBetween(from, to),
            intakeTotal = 0f, intakeAvg = 0f, exerciseTotal = 0f, exerciseAvg = 0f,
            gapAvg = 0f, waterTotal = 0, expenseTotal = 0.0,
            incomeTotal = 0.0, netTotal = 0.0,
            proteinAvg = 0f, carbAvg = 0f, fatAvg = 0f,
            weightStart = null, weightEnd = null, weightChange = null,
            sleepAvgMinutes = 0f, sleepQualityAvg = 0f, sleepDays = 0,
            napTotalMinutes = 0, napCount = 0, combinedSleepAvgMinutes = 0f,
            rows = emptyList(), hasAnyData = false
        )
    }

    private fun bounds(range: String, anchor: String, rolling: Boolean = false): Pair<String, String> =
        reportDateRange(range, anchor, rolling)

    private suspend fun loadOrThrow(range: String, anchor: String, rolling: Boolean = false): ReportData = coroutineScope {
        val (from, to) = bounds(range, anchor, rolling)
        val days = DateUtils.daysBetween(from, to)

        val insights = async {
            runCatching {
                com.healthdiary.app.data.ai.CrossMetricInsights.computeFromRepo(
                    repo = repo,
                    targets = container.settingsStore.bloodSugarTargets.first(),
                    includePeriod = true,
                    referenceDate = to,
                    lookbackDays = days.coerceAtLeast(14)
                )
            }.getOrElse { if (it is kotlinx.coroutines.CancellationException) throw it else emptyList() }
        }
        val foodsDeferred = async { repo.foodRecordDao.byRange(from, to) }
        val allExercisesDeferred = async { repo.exerciseDao.byRange(from, to) }
        val waterTotalsDeferred = async { repo.waterDao.observeTotalsByRange(from, to).first() }
        val bodiesDeferred = async { repo.bodyDao.getAllAsc() }
        val sleepsDeferred = async { repo.sleepDao.byRange(from, to) }
        val napsDeferred = async { repo.sleepNapDao.byRange(from, to) }
        val manualExpensesDeferred = async { repo.expenseDao.byRange(from, to, ExpensesViewModel.INCOME_NO) }
        val incomeEntriesDeferred = async { repo.expenseDao.byRange(from, to, ExpensesViewModel.INCOME_YES) }
        val planDoneDeferred = async { repo.exercisePlanDao.getAllDone().count { it.date in from..to } }
        val stoolCountsDeferred = async { repo.stoolDao.observeDayCounts(from, to).first() }
        val intimacyCountsDeferred = async {
            if (container.settingsStore.lockIntimacy.first()) emptyList()
            else repo.intimacyDao.observeDayCounts(from, to).first()
        }
        val studyDaysDeferred = async { repo.studyDao.byRange(from, to).map { it.date }.distinct().size }
        val noteDaysDeferred = async { repo.noteDao.observeDatesInRange(from, to).first().size }
        val profileDeferred = async { repo.profileDao.get() }
        val metricsDeferred = async { repo.currentMetricsOnce() }

        val foods = foodsDeferred.await()
        val planNamesDeferred = async { if (foods.isEmpty()) emptySet() else planFoodNames() }
        val allExercises = allExercisesDeferred.await()
        val exercises = allExercises.filter { it.isWorkout }
        val waterTotals = waterTotalsDeferred.await()
        val bodies = bodiesDeferred.await()
        val sleeps = sleepsDeferred.await()
        val naps = napsDeferred.await()
        val manualExpenses = manualExpensesDeferred.await()
        val incomeEntries = incomeEntriesDeferred.await()
        val planDone = planDoneDeferred.await()
        val stoolCounts = stoolCountsDeferred.await()
        val intimacyCounts = intimacyCountsDeferred.await()
        val studyDays = studyDaysDeferred.await()
        val noteDays = noteDaysDeferred.await()

        val nutrition = RecordedNutrition.total(foods)
        val intakeTotal = foods.sumOf { it.kcal.toDouble() }.toFloat()
        val intakeAvg = intakeTotal / days
        val proteinAvg = nutrition.protein / days
        val carbAvg = nutrition.carb / days
        val fatAvg = nutrition.fat / days
        val exerciseTotal = exercises.sumOf { it.kcal.toDouble() }.toFloat()
        val exerciseAvg = exerciseTotal / days
        val exerciseDays = exercises.map { it.date }.distinct().size
        val exerciseTotalMinutes = exercises.sumOf { it.minutes.toDouble() }.toFloat()
        val exerciseAvgMinutes = if (exercises.isEmpty()) 0f else exerciseTotalMinutes / exercises.size
        val exerciseItems = exercises
            .sortedWith(compareByDescending<ExerciseRecordEntity> { it.date }.thenByDescending { it.id })
            .map { ExerciseItem(it.date, it.exerciseName, it.minutes, it.kcal, it.steps) }

        val waterTotal = waterTotals.sumOf { it.total.toLong() }.toInt()
        val waterDays = waterTotals.count { it.total > 0 }
        val foodExpenseTotal = foods.filter { it.price != null }.sumOf { it.price!! }
        val manualExpenseTotal = manualExpenses.sumOf { it.amount }
        val expenseTotal = foodExpenseTotal + manualExpenseTotal
        val incomeTotal = incomeEntries.sumOf { it.amount }
        val netTotal = expenseTotal - incomeTotal

        val profile = profileDeferred.await()
        val metrics = metricsDeferred.await()
        val energyByDate: Map<String, DayEnergy> =
            if (profile != null && metrics.isComplete) {
                container.energy.byDateFromLoaded(from, to, profile, metrics, foods, allExercises)
            } else emptyMap()
        val targetIntake: Float = energyByDate.values.map { it.targetIntake }
            .takeIf { it.isNotEmpty() }?.average()?.toFloat() ?: 0f

        val intakeByDate = foods.groupBy { it.date }.mapValues { (_, list) -> list.sumOf { it.kcal.toDouble() }.toFloat() }
        val exerciseByDate = exercises.groupBy { it.date }.mapValues { (_, list) -> list.sumOf { it.kcal.toDouble() }.toFloat() }
        val waterByDate = waterTotals.associate { it.date to it.total }
        val bodyByDate = bodies.filter { it.date in from..to }.groupBy { it.date }.mapValues { (_, list) -> list.last() }
        val foodExpenseByDate = foods.filter { it.price != null }.groupBy { it.date }.mapValues { (_, list) -> list.sumOf { it.price!! } }
        val manualExpenseByDate = manualExpenses.groupBy { it.date }.mapValues { (_, list) -> list.sumOf { it.amount } }
        val incomeByDate = incomeEntries.groupBy { it.date }.mapValues { (_, list) -> list.sumOf { it.amount } }
        val sleepByDate = sleeps.groupBy { it.date }.mapValues { (_, list) -> list.sumOf { it.durationMinutes.toLong() }.toInt() }
        val napByDate = naps.groupBy { it.date }.mapValues { (_, list) -> list.sumOf { it.durationMinutes.toLong() }.toInt() }

        val dayList = (0 until days).map { DateUtils.addDays(from, it) }
        fun expenditureOf(day: String): Float = energyByDate[day]?.expenditure ?: 0f
        val gapList = dayList.map { day -> Calculations.dailyGap(expenditureOf(day), intakeByDate[day] ?: 0f) }
        val gapAvg = if (gapList.isEmpty()) 0f else gapList.average().toFloat()

        val overTargetDays = dayList.count { day ->
            val target = energyByDate[day]?.targetIntake ?: targetIntake
            target > 0f && (intakeByDate[day] ?: 0f) > target
        }
        val onTargetDays = dayList.count { day ->
            val intake = intakeByDate[day] ?: 0f
            val target = energyByDate[day]?.targetIntake ?: targetIntake
            intake > 0f && (target <= 0f || intake <= target)
        }

        val rows = dayList.map { day ->
            val foodKcal = intakeByDate[day] ?: 0f
            val exKcal = exerciseByDate[day] ?: 0f
            ReportDayRow(
                date = day,
                intake = foodKcal,
                exercise = exKcal,
                gap = Calculations.dailyGap(expenditureOf(day), foodKcal),
                weightKg = bodyByDate[day]?.weightKg,
                waterMl = waterByDate[day] ?: 0,
                expense = (foodExpenseByDate[day] ?: 0.0) + (manualExpenseByDate[day] ?: 0.0),
                income = incomeByDate[day] ?: 0.0,
                sleepMinutes = (sleepByDate[day] ?: 0) + (napByDate[day] ?: 0)
            )
        }

        val periodBodies = bodies.filter { it.date in from..to }
        val weightStart = periodBodies.firstOrNull()?.weightKg
        val weightEnd = periodBodies.lastOrNull()?.weightKg
        val weightChange = if (weightStart != null && weightEnd != null && periodBodies.size >= 2) weightEnd - weightStart else null

        val sleepAvgMinutes = if (sleeps.isEmpty()) 0f else sleeps.map { it.durationMinutes.toDouble() }.average().toFloat()
        val sleepQualityAvg = if (sleeps.isEmpty()) 0f else sleeps.map { it.quality.toDouble() }.average().toFloat()
        val nightTotalMinutes = sleeps.sumOf { it.durationMinutes.toLong() }.toInt()
        val napTotalMinutes = naps.sumOf { it.durationMinutes.toLong() }.toInt()
        val combinedSleepAvgMinutes = (nightTotalMinutes + napTotalMinutes) / days.toFloat()

        val hasAnyData =
            foods.isNotEmpty() || exercises.isNotEmpty() || manualExpenses.isNotEmpty() ||
                incomeEntries.isNotEmpty() || periodBodies.isNotEmpty() || waterTotal > 0 ||
                sleeps.isNotEmpty() || naps.isNotEmpty() || stoolCounts.isNotEmpty() ||
                intimacyCounts.isNotEmpty() || studyDays > 0 || noteDays > 0

        val periodLabel = when (range) {
            Range.DAY -> "当日"
            Range.WEEK -> if (rolling) "近 7 天" else "本周"
            Range.THIRTY -> "近 30 天"
            else -> "本月"
        }

        val foodDays = foods.map { it.date }.distinct().size
        val persona = PersonaFacts(
            days = days,
            foodDays = foodDays,
            exerciseDays = exerciseDays,
            weightDays = bodyByDate.size,
            sleepDays = sleeps.map { it.date }.distinct().size,
            mealHabit = mealHabit(foods.groupingBy { it.mealType }.eachCount(), foods.size),
            topExercise = exercises.groupingBy { it.exerciseName }.eachCount().maxByOrNull { it.value }?.key ?: "暂无",
            intakeAvg = intakeAvg,
            targetIntake = targetIntake,
            gapAvg = gapAvg,
            exerciseTotal = exerciseTotal,
            weightStart = weightStart,
            weightEnd = weightEnd,
            weightChange = weightChange,
            exerciseNames = exercises.map { it.exerciseName }.distinct(),
            foodNames = foods.map { it.foodName }.distinct(),
            traits = personaTraits(
                foodDays, foods.size, exerciseDays, exercises.size,
                bodyByDate.size, sleeps.map { it.date }.distinct().size, waterDays, studyDays, noteDays,
                manualExpenses.map { it.date }.distinct().size, stoolCounts.size, stoolCounts.sumOf { it.count },
                intimacyCounts.size, intimacyCounts.sumOf { it.count }, exercises.map { it.exerciseName }
            ).let { base ->
                val sports = exercises.groupBy { sportPersona(it.exerciseName).first }.map { (kind, entries) ->
                    val title = sportPersona(entries.first().exerciseName).second
                    val covered = entries.map { it.date }.distinct().size
                    PersonaTrait(kind, title, "${covered}天 · ${entries.size}次运动记录", covered, entries.size)
                }
                (base.filterNot { it.kind in setOf("exercise", "yoga", "rope", "incline", "cycling", "hike") } + sports)
                    .sortedWith(compareByDescending<PersonaTrait> { it.days }.thenByDescending { it.count }.thenBy { it.kind })
            }
        )

        val summary = DailyAdvice.weeklySummary(
            weightChange = weightChange,
            gapAvg = gapAvg,
            exerciseTotal = exerciseTotal,
            exerciseDays = exerciseDays,
            planDone = planDone,
            sleepAvgMinutes = sleepAvgMinutes,
            sleepQualityAvg = sleepQualityAvg,
            label = periodLabel
        ) + listOfNotNull(nutrition.focus().periodAdvice.takeIf { foods.isNotEmpty() })

        ReportData(
            from = from, to = to, days = days,
            intakeTotal = intakeTotal, intakeAvg = intakeAvg,
            exerciseTotal = exerciseTotal, exerciseAvg = exerciseAvg,
            gapAvg = gapAvg, waterTotal = waterTotal, expenseTotal = expenseTotal,
            incomeTotal = incomeTotal, netTotal = netTotal,
            proteinAvg = proteinAvg, carbAvg = carbAvg, fatAvg = fatAvg,
            weightStart = weightStart, weightEnd = weightEnd, weightChange = weightChange,
            sleepAvgMinutes = sleepAvgMinutes, sleepQualityAvg = sleepQualityAvg,
            sleepDays = sleeps.size,
            napTotalMinutes = napTotalMinutes, napCount = naps.size,
            combinedSleepAvgMinutes = combinedSleepAvgMinutes,
            rows = rows,
            workoutCount = exercises.size,
            hasFoodRecords = foods.isNotEmpty(),
            hasAnyData = hasAnyData,
            targetIntake = targetIntake,
            onTargetDays = onTargetDays,
            overTargetDays = overTargetDays,
            exerciseItems = exerciseItems,
            exerciseDays = exerciseDays,
            exerciseAvgMinutes = exerciseAvgMinutes,
            exerciseTotalMinutes = exerciseTotalMinutes,
            planDone = planDone,
            mealShares = mealSharesOf(foods),
            frequentOutsidePlan = frequentOutsidePlan(foods, planNamesDeferred.await()),
            treatDays = treatDaysOf(foods),
            summary = summary,
            persona = persona,
            crossInsights = insights.await()
        )
    }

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

    private fun mealHabit(counts: Map<String, Int>, total: Int): String {
        if (total <= 0) return "没有饮食记录"
        val top = counts.maxByOrNull { it.value } ?: return "没有饮食记录"
        val snack = counts[MealType.SNACK] ?: 0
        val pct = (snack * 100.0 / total).toInt()
        return "${MealType.label(top.key)}记录最多（${top.value} 条），加餐 $snack 条（占 $pct%）"
    }

    private fun parseHistoryItems(entries: List<AiAnalysisEntity>): List<AnalysisHistoryItem> {
        val today = LocalDate.now()
        val yesterday = today.minusDays(1)
        val zone = ZoneId.systemDefault()
        val hmFmt = DateTimeFormatter.ofPattern("HH:mm")
        val mdFmt = DateTimeFormatter.ofPattern("M月d日 HH:mm")

        fun formatTime(millis: Long): String {
            if (millis <= 0L) return "历史解读"
            val dt = Instant.ofEpochMilli(millis).atZone(zone)
            val d = dt.toLocalDate()
            return when (d) {
                today -> "今天 ${dt.format(hmFmt)}"
                yesterday -> "昨天 ${dt.format(hmFmt)}"
                else -> dt.format(mdFmt)
            }
        }

        val seenSignatures = mutableSetOf<String>()
        return entries.mapNotNull { entity ->
            val clean = AnalysisPrompts.readStored(entity.text) ?: return@mapNotNull null
            if (clean.isBlank()) return@mapNotNull null
            val key = entity.cacheKey
            val (periodLabel, from, to) = when {
                key.startsWith("report_hist:") -> {
                    val parts = key.split(':')
                    val r = parts.getOrNull(1).orEmpty()
                    val span = parts.getOrNull(2).orEmpty().split('_')
                    val label = when (r) {
                        "day" -> "按日"
                        "near7" -> "近7天"
                        "week" -> "自然周"
                        "thirty" -> "近30天"
                        "month" -> "按月"
                        else -> "时段"
                    }
                    Triple(label, span.getOrNull(0).orEmpty(), span.getOrNull(1).orEmpty())
                }
                key.startsWith("report:") -> {
                    val parts = key.split(':')
                    val r = parts.getOrNull(1).orEmpty()
                    val span = parts.getOrNull(2).orEmpty().split('_')
                    val label = when (r) {
                        "day" -> "按日"
                        "week" -> "周报"
                        "thirty" -> "近30天"
                        "month" -> "月报"
                        else -> "报告"
                    }
                    Triple(label, span.getOrNull(0).orEmpty(), span.getOrNull(1).orEmpty())
                }
                key.startsWith("weekly:") -> {
                    val parts = key.split(':')
                    val span = parts.getOrNull(1).orEmpty().split('_')
                    val f = span.getOrNull(0).orEmpty()
                    val t = span.getOrNull(1).orEmpty()
                    val spanDays = runCatching { DateUtils.daysBetween(f, t) }.getOrDefault(7)
                    Triple(if (spanDays >= 25) "近30天" else "近7天", f, t)
                }
                else -> return@mapNotNull null
            }
            // Deduplicate identical (generatedAt/1000 + text prefix) when both report: and report_hist: exist
            val sig = "${entity.generatedAt / 5000}_${clean.take(40)}"
            if (!seenSignatures.add(sig)) return@mapNotNull null
            AnalysisHistoryItem(
                cacheKey = key,
                periodLabel = periodLabel,
                from = from,
                to = to,
                text = clean,
                generatedAt = entity.generatedAt,
                timeLabel = formatTime(entity.generatedAt)
            )
        }
    }
}
