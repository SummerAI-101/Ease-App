package com.healthdiary.app.ui.plan

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.ai.AiRetry
import com.healthdiary.app.data.ai.AnalysisPrompts
import com.healthdiary.app.data.ai.OpenAiClient
import com.healthdiary.app.data.entity.AiAnalysisEntity
import com.healthdiary.app.util.Calculations
import com.healthdiary.app.util.DailyAdvice
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format
import com.healthdiary.app.util.recommend.exerciseLevelFactor
import com.healthdiary.app.util.recommend.workoutStatsOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class PlanHistoryUiState(
    val days: List<PlanHistoryDay> = emptyList(),
    val targetIntake: Float = 0f,
    val proteinTarget: Float = 0f,
    val exerciseTarget: Float = 0f,
    val loading: Boolean = true,
    val error: String? = null,
    // ---- 顶部总结卡（三个 X / 7 天）----
    /** 饮食执行：当天有饮食记录 */
    val dietDays: Int = 0,
    /** 运动达标：当天运动消耗 ≥ 目标的 90%（留 10% 容差，否则「差一点」永远算没达标） */
    val exerciseDays: Int = 0,
    /** 记录完整：当天既有饮食又有运动记录 */
    val fullDays: Int = 0,
    val waterDays: Int = 0,
    // ---- 本周概览 ----
    val avgIntake: Float = 0f,
    val avgProtein: Float = 0f,
    val exerciseTotalKcal: Float = 0f,
    val exerciseCount: Int = 0,
    val exerciseMinutes: Int = 0,
    /** 本期首末两次体重的差（负=在减）。样本不足 2 次时为 null */
    val weightChange: Float? = null,
    // ---- AI 本周小结 ----
    val aiSummary: String? = null,
    val aiBusy: Boolean = false
) {
    /** 整周什么都没有 → 页面给空态；AI 小结也换成「记录不足」话术 */
    val hasAnyData: Boolean get() = dietDays > 0 || exerciseCount > 0
}

/** 周小结的输出预算：目标是一段 60 字，给太多模型就会顺手写成一篇长分析 */
private const val SUMMARY_TEXT_TOKENS = 300

/**
 * 近 7 天**执行**历史。
 *
 * ⚠️ 这里能查到的只有「实际发生了什么」（吃了多少 / 动了多少 / 体重多少），
 * **不是当初规划的那份清单**——`SettingsStore.planToday` 只保留当天那一份，
 * 过一天就被覆盖了。所以页面标题用的是「近 7 天」而不是「这周的菜单」。
 *
 * 计算口径与 `WeightLossPlanViewModel.load()` 里那段近 7 天完全一致，
 * 抽成独立 VM 是因为两个页面是不同的路由、各自持有自己的 ViewModel 作用域。
 */
class PlanHistoryViewModel(container: AppContainer) : ViewModel() {
    private val app = container
    private val repo = container.repository
    private val store = container.settingsStore

    private val _state = MutableStateFlow(PlanHistoryUiState())
    val state: StateFlow<PlanHistoryUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            _state.value = runCatching { compute() }.getOrElse { t ->
                // Room flow / 计算里任何一处抛异常都不能让页面白屏
                Log.e("EasePlanHistory", "执行历史加载失败", t)
                PlanHistoryUiState(loading = false, error = t.message ?: "加载失败")
            }
            ensureAiSummary()
        }
    }

    private suspend fun compute(): PlanHistoryUiState {
        val profile = repo.profileDao.get()
        val metrics = repo.currentMetricsOnce()
        val today = DateUtils.today()
        val from = DateUtils.addDays(today, -6)

        if (profile == null || !metrics.isComplete || metrics.weightKg <= 0f) {
            return PlanHistoryUiState(loading = false)
        }

        val deficit = store.planDeficitKcal.first().takeIf { it > 0 } ?: profile.dailyDeficit
        val bmr = Calculations.bmr(metrics.weightKg, metrics.heightCm, profile.age, profile.gender)
        val targetIntake = Calculations.dailyTargetKcal(
            Calculations.tdee(bmr, profile.activityLevel), deficit
        )
        val level = store.planExerciseLevel.first()
        val exerciseTarget = (DailyAdvice.exerciseTargetKcal(deficit) * exerciseLevelFactor(level))
            .coerceIn(100f, 700f)
        val proteinTarget = metrics.weightKg * 1.2f

        val foods = repo.foodRecordDao.byRange(from, today)
        val exercises = repo.exerciseDao.byRange(from, today)
        val waterDays = repo.waterDao.observeTotalsByRange(from, today).first().count { it.total > 0 }
        val bodies = repo.bodyDao.getAllAsc().filter { it.date <= today }

        val intakeByDate = foods.groupBy { it.date }
            .mapValues { (_, l) -> l.sumOf { it.kcal.toDouble() }.toFloat() }
        val proteinByDate = foods.groupBy { it.date }
            .mapValues { (_, l) -> l.sumOf { it.protein.toDouble() }.toFloat() }
        val exerciseByDate = exercises.groupBy { it.date }
            .mapValues { (_, l) -> l.sumOf { it.kcal.toDouble() }.toFloat() }

        val days = (0..6).map { i ->
            val day = DateUtils.addDays(from, i)
            val intake = intakeByDate[day] ?: 0f
            // ⚠️ 口径必须与 WeightLossPlanViewModel.load() 里那段完全一致。
            // 这份一致性由 workoutStatsOf 这一个函数保证，不靠两边各写一遍再互相提醒
            val workout = workoutStatsOf(exercises.filter { it.date == day })
            PlanHistoryDay(
                date = day,
                intake = intake,
                intakePct = if (targetIntake > 0f) (intake / targetIntake).coerceIn(0f, 1f) else 0f,
                proteinG = proteinByDate[day] ?: 0f,
                exerciseKcal = exerciseByDate[day] ?: 0f,
                // 步数记录不算锻炼，理由与口径见 workoutStatsOf
                workoutKcal = workout.kcal,
                exerciseMinutes = workout.minutes,
                exerciseCount = workout.count,
                weightKg = bodies.lastOrNull { it.date <= day }?.weightKg
            )
        }

        // ---- 三个执行率 ----
        // 「运动达标」只看真锻炼（workoutKcal），步数记录不算——否则每天走够 9000 步
        // 就会显示成「运动达标 7/7 天」，这个指标也就没意义了
        val dietDays = days.count { it.intake > 0f }
        val exerciseDays = days.count { exerciseTarget > 0f && it.workoutKcal >= exerciseTarget * 0.9f }
        val fullDays = days.count { it.intake > 0f && it.exerciseCount > 0 }

        // ---- 本周概览：平均只统计**有记录的**天，不然没记的那天会把均值拉成 0 ----
        val dietDayList = days.filter { it.intake > 0f }
        val avgIntake = dietDayList.map { it.intake }.takeIf { it.isNotEmpty() }?.average()?.toFloat() ?: 0f
        val avgProtein = dietDayList.map { it.proteinG }.takeIf { it.isNotEmpty() }?.average()?.toFloat() ?: 0f
        // 运动合计同样只算真锻炼，与「运动达标」保持同一口径——
        // 两个数字摆在同一页上，口径不一致的话用户一对就发现对不上
        val exerciseTotal = days.sumOf { it.workoutKcal.toDouble() }.toFloat()
        val exerciseCount = days.sumOf { it.exerciseCount }
        val exerciseMinutes = days.sumOf { it.exerciseMinutes }

        // 体重变化：只在本期有 ≥2 次记录时才给，1 个点看不出趋势
        val weights = days.mapNotNull { it.weightKg }
        val weightChange = if (weights.size >= 2) weights.last() - weights.first() else null

        return PlanHistoryUiState(
            days = days,
            targetIntake = targetIntake,
            proteinTarget = proteinTarget,
            exerciseTarget = exerciseTarget,
            loading = false,
            dietDays = dietDays,
            exerciseDays = exerciseDays,
            fullDays = fullDays,
            waterDays = waterDays,
            avgIntake = avgIntake,
            avgProtein = avgProtein,
            exerciseTotalKcal = exerciseTotal,
            exerciseCount = exerciseCount,
            exerciseMinutes = exerciseMinutes,
            weightChange = weightChange
        )
    }

    // -----------------------------------------------------------------------
    // AI 本周小结
    // -----------------------------------------------------------------------

    /**
     * 落地页顶部的 AI 小结。
     *
     * 三条与每日反馈一致的规矩：**开关关掉不发请求**、**没配 Key 不发请求且不弹提示**
     * （用户没主动要 AI）、**任何失败都静默回落到本地文案**（卡片永远有内容）。
     *
     * 数据不足时**根本不调 AI**：让模型对着「0 天记录」写总结，它只会编。
     */
    private suspend fun ensureAiSummary() {
        val s = _state.value
        if (s.loading || s.days.isEmpty()) return
        if (!s.hasAnyData) return

        // 本地兜底文案先摆上，AI 回来了再替换——用户不会盯着一块空白等
        _state.value = s.copy(aiSummary = s.aiSummary ?: localSummary(s))

        if (!store.aiAdvice.first()) return
        val cfg = app.aiClientConfigOnce()
        if (!cfg.isConfigured) return

        val key = AnalysisPrompts.planWeeklyKey(DateUtils.today())
        repo.aiAnalysisDao.getByKey(key)?.let { cached ->
            AnalysisPrompts.readStored(cached.text)?.let { text ->
                _state.value = _state.value.copy(aiSummary = text)
            }
            return
        }

        _state.value = _state.value.copy(aiBusy = true)
        try {
            val first = s.days.first().date
            val last = s.days.last().date
            val weights = s.days.mapNotNull { it.weightKg }
            val prompt = AnalysisPrompts.planWeeklyPrompt(
                from = first, to = last, days = s.days.size,
                dietDays = s.dietDays, exerciseDays = s.exerciseDays, fullDays = s.fullDays,
                intakeAvg = Format.kcal(s.avgIntake),
                targetIntake = Format.kcal(s.targetIntake),
                proteinAvg = Format.grams(s.avgProtein),
                exerciseTotal = Format.kcal(s.exerciseTotalKcal),
                exerciseCount = s.exerciseCount,
                exerciseMinutes = s.exerciseMinutes,
                weightLine = AnalysisPrompts.weightLine(
                    start = weights.firstOrNull(),
                    end = weights.lastOrNull(),
                    change = s.weightChange,
                    samples = weights.size,
                    days = s.days.size
                )
            )
            val client = OpenAiClient(cfg.apiKey, cfg.baseUrl, cfg.model)
            // 只用第一档退避：卡片已经有本地文案兜底，等太久没有收益
            // 一段 60 字的小结，300 tokens 绰绰有余；用 1000 只会让模型顺势多写
            val raw = AiRetry.withRetry(delaysMs = longArrayOf(1_500L)) {
                client.completeText(prompt, SUMMARY_TEXT_TOKENS, systemPrompt = com.healthdiary.app.util.AppCopy.proseSystemPrompt())
            }.getOrNull()

            val lines = raw?.let { AnalysisPrompts.parse(it) }.orEmpty()
            if (lines.isNotEmpty()) {
                val text = lines.joinToString(if (com.healthdiary.app.util.AppCopy.isEnglish()) " " else "")
                repo.aiAnalysisDao.insert(
                    AiAnalysisEntity(
                        cacheKey = key,
                        text = AnalysisPrompts.storedText(lines),
                        generatedAt = DateUtils.nowMillis()
                    )
                )
                _state.value = _state.value.copy(aiSummary = text)
            }
        } catch (t: Throwable) {
            Log.w("EasePlanHistory", "AI 周小结失败，沿用本地文案：${t.message}")
        } finally {
            _state.value = _state.value.copy(aiBusy = false)
        }
    }

    /**
     * 本地兜底小结。
     *
     * 语气规则与 AI 提示词里那几条一致：**不夸张鼓励、不用负面词、不拿单日数据下结论**。
     * 数据太少时如实说明，不硬编。
     */
    private fun localSummary(s: PlanHistoryUiState): String {
        if (!s.hasAnyData) return "目前记录不足，还需要继续记录几天后才能生成更完整的趋势分析。"
        val sb = StringBuilder()
        sb.append("这 7 天有 ${s.dietDays} 天记录了饮食")
        if (s.exerciseCount > 0) {
            sb.append("，运动 ${s.exerciseCount} 次、达标 ${s.exerciseDays} 天")
        } else {
            sb.append("，还没有运动记录")
        }
        sb.append("。")
        when {
            s.weightChange != null && s.weightChange < -0.05f ->
                sb.append("体重整体在往下走 · 保持现在的节奏就好")
            s.weightChange != null && s.weightChange > 0.05f ->
                sb.append("体重略有回升，多半是水分波动，接着看后面的趋势。")
            s.dietDays < 4 ->
                sb.append("记录完整一点 · 趋势会更有参考价值")
            else ->
                sb.append("摄入比较稳定 · 可以继续保持当前节奏")
        }
        return sb.toString()
    }
}
