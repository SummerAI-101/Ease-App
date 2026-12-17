package com.healthdiary.app.ui.exercise

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.BodyMetrics
import com.healthdiary.app.data.HealthRepository
import com.healthdiary.app.data.entity.ExercisePlanEntity
import com.healthdiary.app.data.entity.ExercisePlanItemEntity
import com.healthdiary.app.data.entity.ExerciseTemplateEntity
import com.healthdiary.app.util.ExercisePlanner
import com.healthdiary.app.util.PlanItemDraft
import com.healthdiary.app.util.PlanMode
import com.healthdiary.app.util.recommend.ExerciseMatcher
import com.healthdiary.app.util.recommend.RecommendPrefs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 运动计划：计划的增删改、启用停用、系统推荐保存 */
class ExercisePlanViewModel(container: AppContainer) : ViewModel() {

    private val repo: HealthRepository = container.repository
    private val store = container.settingsStore

    /** 「AI 推荐设置」里的运动条件与运动时长。用于生成推荐草稿 */
    private val _prefs = MutableStateFlow(RecommendPrefs())
    val prefs: StateFlow<RecommendPrefs> = _prefs.asStateFlow()

    /**
     * 统一的写入包装：成功回调 `true`，抛异常回调 `false` + 原因。
     * [CancellationException] 原样抛出——那是取消不是失败，见 AgendaViewModel 里的同款注释。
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
                onResult?.invoke(true, null)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                onResult?.invoke(false, t.message ?: "写入失败 · 请重试")
            }
        }
    }

    init {
        viewModelScope.launch { _prefs.value = store.recommendPrefsOnce() }
    }

    /**
     * 生成推荐草稿。
     *
     * 用户填过运动条件 → 按他的条件生成；没填过 → **完全走原来的体重分档**，
     * 与加这个功能之前一模一样。这条分支是刻意的：不能让没动过设置的人被改了行为。
     */
    fun drafts(mode: String, weightKg: Float): List<PlanItemDraft> {
        val p = _prefs.value
        val t = templates.value.associate { it.name to it.met }
        val custom = if (mode == PlanMode.WEEK) {
            ExerciseMatcher.suggestWeek(p, t, weightKg)
        } else {
            ExerciseMatcher.suggestDay(p, t, weightKg)
        }
        return custom ?: if (mode == PlanMode.WEEK) {
            ExercisePlanner.recommendWeek(weightKg)
        } else {
            ExercisePlanner.recommendDay(weightKg)
        }
    }

    val plans: StateFlow<List<ExercisePlanEntity>> =
        repo.exercisePlanDao.observePlans()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val items: StateFlow<List<ExercisePlanItemEntity>> =
        repo.exercisePlanDao.observeAllItems()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val templates: StateFlow<List<ExerciseTemplateEntity>> =
        repo.exerciseDao.observeTemplates()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 当前体重（最新记录优先，用于预估消耗） */
    val metrics: StateFlow<BodyMetrics> =
        repo.currentMetrics
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BodyMetrics(0f, 0f))

    /** 新建计划，返回 id 供跳转编辑 */
    fun createPlan(name: String, mode: String, onCreated: (Long) -> Unit) {
        if (!repo.canEditRecords()) return
        viewModelScope.launch {
            val id = repo.exercisePlanDao.insertPlan(
                ExercisePlanEntity(name = name.trim(), mode = mode, isEnabled = true)
            )
            onCreated(id)
        }
    }

    /** 将系统推荐保存为计划 */
    fun saveRecommendation(mode: String, drafts: List<PlanItemDraft>, onCreated: (Long) -> Unit) {
        if (!repo.canEditRecords()) return
        viewModelScope.launch {
            val name = if (mode == "week") "一周推荐" else "每日推荐"
            val id = repo.exercisePlanDao.insertPlan(
                ExercisePlanEntity(name = name, mode = mode, isEnabled = true, isSystem = true)
            )
            drafts.forEach {
                repo.exercisePlanDao.insertItem(
                    ExercisePlanItemEntity(
                        planId = id,
                        dayOfWeek = it.dayOfWeek,
                        exerciseName = it.exerciseName,
                        met = it.met,
                        minutes = it.minutes
                    )
                )
            }
            onCreated(id)
        }
    }

    fun renamePlan(
        plan: ExercisePlanEntity,
        name: String,
        onResult: ((Boolean, String?) -> Unit)? = null
    ) = write(onResult) { repo.exercisePlanDao.updatePlan(plan.copy(name = name.trim())) }

    fun setEnabled(
        plan: ExercisePlanEntity,
        enabled: Boolean,
        onResult: ((Boolean, String?) -> Unit)? = null
    ) = write(onResult) { repo.exercisePlanDao.updatePlan(plan.copy(isEnabled = enabled)) }

    fun deletePlan(plan: ExercisePlanEntity, onResult: ((Boolean, String?) -> Unit)? = null) =
        // 走仓库而不是直接 deletePlan：删除要留下同步墓碑，
        // 否则整份计划会在下次同步时从云端复活（条目级联删除仍在 DAO 里）
        write(onResult) { repo.deletePlan(plan) }

    fun addItem(
        planId: Long,
        dayOfWeek: Int?,
        name: String,
        met: Float,
        minutes: Float,
        onResult: ((Boolean, String?) -> Unit)? = null
    ) = write(onResult) {
        repo.exercisePlanDao.insertItem(
            ExercisePlanItemEntity(
                planId = planId,
                dayOfWeek = dayOfWeek,
                exerciseName = name.trim(),
                met = met,
                minutes = minutes
            )
        )
    }

    fun updateItem(
        item: ExercisePlanItemEntity,
        dayOfWeek: Int?,
        name: String,
        met: Float,
        minutes: Float,
        onResult: ((Boolean, String?) -> Unit)? = null
    ) = write(onResult) {
        repo.exercisePlanDao.updateItem(
            item.copy(
                dayOfWeek = dayOfWeek,
                exerciseName = name.trim(),
                met = met,
                minutes = minutes
            )
        )
    }

    fun deleteItem(item: ExercisePlanItemEntity, onResult: ((Boolean, String?) -> Unit)? = null) =
        write(onResult) { repo.exercisePlanDao.deleteItem(item) }
}
