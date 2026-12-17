package com.healthdiary.app.ui.exercise

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.BodyMetrics
import com.healthdiary.app.data.HealthRepository
import com.healthdiary.app.data.entity.GymCheckinEntity
import com.healthdiary.app.data.entity.ExerciseRecordEntity
import com.healthdiary.app.data.entity.ExerciseTemplateEntity
import com.healthdiary.app.data.entity.ProfileEntity
import com.healthdiary.app.util.Calculations
import com.healthdiary.app.util.DAILY_ACTIVITY_LABEL
import com.healthdiary.app.util.DailyAdvice
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.SOURCE_DAILY
import com.healthdiary.app.util.isWorkout
import com.healthdiary.app.util.isDailyActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 今日运动建议：目标运动量 / 已完成 / 推荐项目（无推荐表示已达标） */
data class ExerciseAdvice(
    val targetKcal: Float,
    val alreadyKcal: Float,
    val suggestion: DailyAdvice.ExerciseSuggestion?
)

class ExerciseViewModel(private val container: AppContainer) : ViewModel() {

    private val repo: HealthRepository = container.repository
    private val energy = container.energy

    private val _date = MutableStateFlow(DateUtils.today())
    val date: StateFlow<String> = _date.asStateFlow()

    private val _recordsReady = MutableStateFlow(false)
    val recordsReady = _recordsReady.asStateFlow()

    val records: StateFlow<List<ExerciseRecordEntity>> =
        _date.flatMapLatest { repo.exerciseDao.observeByDate(it) }.onEach { _recordsReady.value = true }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // 设备汇总的日常消耗可含已识别的运动，优先使用它，避免再叠加专项运动。
    val nearbyActivityKcal = _date.flatMapLatest { date ->
        repo.exerciseDao.observeByRange(DateUtils.addDays(date, -3), DateUtils.addDays(date, 3))
    }.map { records ->
        records.filter { it.isDailyActivity || it.isWorkout }.groupBy { it.date }.mapValues { (_, day) ->
            val total = day.filter { it.isDailyActivity }.sumOf { it.kcal.toDouble() }.toFloat()
            total.takeIf { it > 0f } ?: day.filter { it.isWorkout }.sumOf { it.kcal.toDouble() }.toFloat()
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    /**
     * 健身房打卡的日期集合。连续/累计天数在界面层用 [com.healthdiary.app.util.GymStreak] 算——
     * 不落库字段，这样删掉某天会自动重算，不会留下对不上的旧值。
     */
    private val _gymReady = MutableStateFlow(false)
    val gymReady = _gymReady.asStateFlow()
    val gymDates: StateFlow<Set<String>> = repo.gymDates.onEach { _gymReady.value = true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    private var checkingIn = false
    /** Set today's state explicitly so a confirmed action cannot toggle twice. */
    fun setGymCheckin(checked: Boolean) {
        if (!repo.canEditRecords()) return
        if (checkingIn) return
        if (container.readOnly.value) {
            com.healthdiary.app.ui.components.showCannotEdit()
            return
        }
        checkingIn = true
        viewModelScope.launch {
            try {
                val today = DateUtils.today()
                if (checked) {
                    if (repo.gymCheckinDao.getByDate(today) == null)
                        repo.gymCheckinDao.insert(GymCheckinEntity(today, DateUtils.nowMillis()))
                    com.healthdiary.app.ui.components.EaseToast.showSuccess("已打卡")
                } else {
                    repo.gymCheckinDao.deleteByDate(today)
                    com.healthdiary.app.ui.components.EaseToast.showSuccess("已取消打卡")
                }
            } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
            catch (_: Exception) { com.healthdiary.app.ui.components.EaseToast.showError("打卡状态未更新 请重试") }
            finally { checkingIn = false }
        }
    }

    val templates: StateFlow<List<ExerciseTemplateEntity>> =
        repo.exerciseDao.observeTemplates().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 当前体重（最新记录优先，用于估算消耗） */
    val metrics: StateFlow<BodyMetrics> =
        repo.currentMetrics.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BodyMetrics(0f, 0f))

    private val profile: StateFlow<ProfileEntity?> =
        repo.profileDao.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /**
     * 运动页「今日运动建议」（只看今天，档案完整才显示）。
     *
     * ⚠️ **运动目标与全天总消耗是两件事**：这里的 `targetKcal` 只是「今天建议练掉多少」，
     * 它既不决定全天总消耗，也不参与热量缺口。总消耗永远按
     * `基础代谢 + 日常活动 + 专项运动` 算（见 `util/DailyEnergy.kt`），
     * 不会因为运动目标达成了就固定、也不会因为没达成而扣掉一块。
     */
    val advice: StateFlow<ExerciseAdvice?> =
        combine(
            repo.exerciseDao.observeByDate(DateUtils.today()),
            metrics,
            profile,
            energy.deficitTarget
        ) { today, m, p, deficit ->
            if (p == null || !m.isComplete || m.weightKg <= 0f || p.age <= 0 || p.targetWeightKg <= 0f) {
                null
            } else {
                val target = DailyAdvice.exerciseTargetKcal(deficit)
                // ⚠️ 只算真锻炼：日常记录不算运动，否则走一天路就把「今日运动建议」顶满了
                val already = today.filter { it.isWorkout }.sumOf { it.kcal.toDouble() }.toFloat()
                ExerciseAdvice(target, already, DailyAdvice.exerciseRecommendation(m.weightKg, target, already))
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun setDate(d: String) {
        _date.value = d
    }

    fun deleteRecord(record: ExerciseRecordEntity) {
        if (!repo.canEditRecords()) return
        // 走仓库而不是直接 deleteRecord：删除要留下同步墓碑（同喝水页的注释）
        viewModelScope.launch { repo.deleteExercise(record) }
    }

    fun updateWorkout(record: ExerciseRecordEntity, name: String, minutes: Float, kcal: Float, distanceKm: Float?, onResult: (Boolean) -> Unit) {
        if (!repo.canEditRecords() || !record.isWorkout || name.isBlank() || !minutes.isFinite() || minutes <= 0f ||
            !kcal.isFinite() || kcal < 0f || (distanceKm != null && (!distanceKm.isFinite() || distanceKm <= 0f))) {
            onResult(false)
            return
        }
        viewModelScope.launch {
            try {
                repo.updateExercise(record.copy(exerciseName = name.trim(), minutes = minutes, kcal = kcal, distanceKm = distanceKm))
                onResult(true)
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (error: Exception) {
                onResult(false)
            }
        }
    }

    /** 记录运动；kcal 为空时按 MET×当前体重×时长估算，否则使用自定义实际消耗 */
    fun addRecord(date: String, name: String, met: Float, minutes: Float, kcal: Float? = null) {
        if (!repo.canEditRecords()) return
        val weight = metrics.value.weightKg.takeIf { it > 0f } ?: 60f
        val finalKcal = kcal ?: Calculations.exerciseKcal(met, weight, minutes)
        viewModelScope.launch {
            repo.recordExercise(
                ExerciseRecordEntity(date = date, exerciseName = name, minutes = minutes, kcal = finalKcal)
            )
        }
    }

    /**
     * 写「日常」记录（步数 / 日常活动消耗，至少填一项）。
     *
     * ## 一天只有一条
     *
     * [existingAll] 是那一天**已有的全部**日常记录。第一条原地更新、没有才新插，
     * 其余的一律删掉——所以反复打开面板保存永远是覆盖，不会一天堆出好几条。
     * 收一个 List 而不是单个，是为了让「一天一条」对**脏数据**也成立：
     * 老版本没有这条约束，理论上可能同一天留下过两条（历史数据里没见到，但不想赌）。
     *
     * ## 为什么要把名字和 source 一起归一化
     *
     * 历史上有两批旧记录：早期的叫「运动消耗」（source=manual），截图导入的叫「日常活动消耗」
     * （source=metric）。用户编辑它们时顺手统一成 `日常活动` + `source="daily"`，
     * **不用专门写迁移**——改过的那条自然就正了，没改过的靠 [isDailyActivity] 的
     * `steps > 0` 分支照样认得出来。
     *
     * ⚠️ source 必须一起改：老记录是「有步数才算日常」，用户要是把步数清空、只留消耗，
     * source 还停在 manual 的话，这条记录**当场就不再被认作日常了**。
     *
     * 不自动估算消耗：用户填多少就是多少（旧截图通道那套「按 0.04 kcal/步折算」没有搬过来）。
     */
    fun saveDaily(date: String, existingAll: List<ExerciseRecordEntity>, steps: Int, kcal: Float) {
        if (!repo.canEditRecords()) return
        viewModelScope.launch {
            val existing = existingAll.firstOrNull()
            val normalized = (existing ?: ExerciseRecordEntity(date = date, exerciseName = "", minutes = 0f, kcal = 0f))
                .copy(
                    exerciseName = DAILY_ACTIVITY_LABEL,
                    minutes = 0f,
                    kcal = kcal,
                    steps = steps,
                    source = SOURCE_DAILY
                )
            if (existing != null) repo.updateExercise(normalized) else repo.recordExercise(normalized)
            // 兜住脏数据：同一天不止一条日常时，留下刚更新的那条，其余走仓库删除（会留同步墓碑）
            existingAll.drop(1).forEach { repo.deleteExercise(it) }
        }
    }
}
