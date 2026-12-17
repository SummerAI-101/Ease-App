package com.healthdiary.app.ui.badges

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.HealthRepository
import com.healthdiary.app.data.SettingsStore
import com.healthdiary.app.data.entity.CheckinRecordEntity
import com.healthdiary.app.data.regularCheckinProgress
import com.healthdiary.app.data.gymCheckinProgress
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.isWorkout
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

class BadgesViewModel(
    private val repo: HealthRepository,
    private val settingsStore: SettingsStore,
) : ViewModel() {

    /** 历史最高连续天数（首页弹窗也用它，不会因中断变灰） */
    val bestStreak: StateFlow<Int> =
        combine(repo.checkinDao.observeAll(), settingsStore.accountAchievements) { rows, settings ->
            settings.regularCheckinProgress(rows, DateUtils.today()).best
        }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    /**
     * 全部徽章的取数口径。
     *
     * 一次把所有表读出来在内存里算——量级是「几百条」，比给每枚徽章配一个 SQL 简单得多，
     * 也不会因为漏改某条查询而口径不一致。**所有会掉的指标在这里一律取峰值。**
     */
    private val _progress = MutableStateFlow(BadgeProgress())
    val progress: StateFlow<BadgeProgress> = _progress.asStateFlow()

    private val _loading = MutableStateFlow(true)
    val loading = _loading.asStateFlow()
    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()

    private val _dates = MutableStateFlow<Map<String, String>>(emptyMap())
    val dates = _dates.asStateFlow()

    fun refresh() {
        viewModelScope.launch {
            val (localProgress, checkins, gymDates) = runCatching {
                val goalMl = settingsStore.waterGoalMl.first()
                val checkins = repo.checkinDao.getAll()
                val body = repo.bodyDao.getAllAsc()
                // ⚠️ 只要真锻炼：下面 `exerciseCount` / `bestWeekExerciseDays` 喂的是
                // 「运动次数」「一周最多运动几天」两枚徽章。「日常」不算运动，
                // 否则每天走路上班就能把运动徽章拿满
                val exercises = repo.exerciseDao.getAllRecords().filter { it.isWorkout }
                val gym = repo.gymDates.first()
                val foods = repo.foodRecordDao.getAll()
                val notes = repo.noteDao.getAll()
                val sleeps = repo.sleepDao.getAll()
                val water = repo.waterDao.getAll()

                // 最大减重：初始体重（最早一条）− 历史最轻。两者都是历史值，反弹不会回退
                val first = body.firstOrNull()?.weightKg ?: 0f
                val lightest = body.minOfOrNull { it.weightKg } ?: 0f
                val lost = if (first > 0f && lightest > 0f) (first - lightest).coerceAtLeast(0f) else 0f

                val local = BadgeProgress(
                    bestStreak = checkins.maxOfOrNull { it.streakDays } ?: 0,
                    totalCheckins = checkins.size,
                    maxLostKgX10 = (lost * 10).roundToInt(),
                    exerciseCount = exercises.size,
                    bestWeekExerciseDays = exercises.map { it.date }.toSet().let(::bestWeekCount),
                    gymTotal = gym.size,
                    foodCount = foods.size,
                    bodyCount = body.size,
                    noteCount = notes.size,
                    // 喝水达标天数：按日汇总后数「当天总量 ≥ 当前目标」的天数
                    waterGoalDays = water.groupBy { it.date }
                        .count { (_, logs) -> logs.sumOf { it.amountMl } >= goalMl },
                    sleepCount = sleeps.size
                )
                val workouts = exercises.map { it.date }.sorted()
                val weeks = workouts.distinct().groupBy { date ->
                    runCatching { LocalDate.parse(date).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }.getOrNull()
                }.filterKeys { it != null }.values
                val milestones = mapOf(
                    BadgeTheme.TOTAL to checkins.map { it.date }.sorted(),
                    BadgeTheme.MOVE to workouts, BadgeTheme.GYM to gym.sorted(),
                    BadgeTheme.BODY to body.map { it.date }.sorted(),
                    BadgeTheme.FOOD to foods.map { it.date }.sorted(),
                    BadgeTheme.NOTE to notes.map { it.date }.sorted(),
                    BadgeTheme.SLEEP to sleeps.map { it.date }.sorted(),
                    BadgeTheme.WATER to water.groupBy { it.date }.filterValues { logs ->
                        logs.sumOf { it.amountMl } >= goalMl
                    }.keys.sorted()
                )
                val dates = BadgeCatalog.all.mapNotNull { badge ->
                    val n = badge.threshold
                    val date = when (badge.theme) {
                        BadgeTheme.STREAK -> checkins.filter { it.streakDays >= n }.minOfOrNull { it.date }
                        BadgeTheme.WEEK5 -> weeks.mapNotNull { it.getOrNull(n - 1) }.minOrNull()
                        BadgeTheme.WEIGHT -> body.firstOrNull { it.weightKg > 0 && ((first - it.weightKg) * 10).roundToInt() >= n }?.date
                        else -> milestones[badge.theme]?.getOrNull(n - 1)
                    }
                    date?.let { badge.id to it }
                }.toMap()
                _dates.value = settingsStore.rememberBadgeDates(dates.filterKeys { id ->
                    BadgeCatalog.find(id)?.unlockedIn(local) == true
                })
                Triple(local, checkins, gym)
            }.getOrElse {
                _error.value = "记录读取失败 · 请重试"
                _loading.value = false
                return@launch
            }
            _error.value = null
            _progress.value = localProgress.withAccountAchievements(null, checkins, gymDates)
            _loading.value = false
        }
    }


}

private fun BadgeProgress.withAccountAchievements(
    settings: JSONObject?,
    checkins: List<CheckinRecordEntity>,
    gymDates: Collection<String>
): BadgeProgress {
    if (settings == null) return this
    val today = DateUtils.today()
    val daily = settings.regularCheckinProgress(checkins, today)
    val gym = settings.gymCheckinProgress(gymDates, today)
    val ids = settings.optJSONArray("badge_ids")
    val granted = (0 until (ids?.length() ?: 0)).mapNotNullTo(mutableSetOf()) { index ->
        ids?.optString(index)?.takeIf { BadgeCatalog.find(it) != null }
    }
    return copy(
        bestStreak = daily.best,
        totalCheckins = daily.total,
        gymTotal = gym.total,
        grantedBadgeIds = granted
    )
}

/** 同一周（周一起算）里最多有几天有记录 */
private fun bestWeekCount(dates: Set<String>): Int {
    if (dates.isEmpty()) return 0
    val byWeek = dates.groupBy { d ->
        runCatching {
            LocalDate.parse(d).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toString()
        }.getOrDefault(d)
    }
    return byWeek.values.maxOf { it.size }
}
