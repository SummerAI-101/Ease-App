package com.healthdiary.app.data

import com.healthdiary.app.data.entity.CheckinRecordEntity
import com.healthdiary.app.util.GymStreak
import java.time.LocalDate
import org.json.JSONObject

internal data class CheckinProgress(val total: Int = 0, val current: Int = 0, val best: Int = 0)

internal data class CheckinCarryover(
    val total: Int = 0,
    val current: Int = 0,
    val best: Int = 0,
    val totalFrom: LocalDate? = null,
    val streakFrom: LocalDate? = null
)

internal fun JSONObject.regularCheckinProgress(records: List<CheckinRecordEntity>, today: String): CheckinProgress {
    val dates = records.map { it.date }
    val yesterday = LocalDate.parse(today).minusDays(1).toString()
    val localCurrent = records.find { it.date == today }?.streakDays
        ?: records.find { it.date == yesterday }?.streakDays ?: 0
    return checkinProgress(dates, today, CheckinCarryover(
        optInt("total_days"), optInt("current_streak_days"), optInt("streak_days"),
        resumeDate("total_resume_on"), resumeDate("streak_resume_on")
    ), localCurrent, records.maxOfOrNull { it.streakDays } ?: 0)
}

internal fun JSONObject.gymCheckinProgress(dates: Collection<String>, today: String): CheckinProgress =
    checkinProgress(dates, today, CheckinCarryover(
        optInt("gym_total_days"), optInt("gym_streak_days"),
        totalFrom = resumeDate("gym_total_resume_on"),
        streakFrom = resumeDate("gym_streak_resume_on")
    ))

private fun JSONObject.resumeDate(field: String): LocalDate? =
    optString(field).takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

/**
 * Counts after each carryover date come from real check-ins. The carried streak only joins
 * an unbroken run starting on its resume date, and the inherited days never make today checked.
 */
internal fun checkinProgress(
    dates: Collection<String>,
    today: String,
    carryover: CheckinCarryover,
    localCurrent: Int = GymStreak.currentStreak(dates, today),
    localBest: Int = localCurrent
): CheckinProgress {
    val actual = dates.toHashSet()
    val now = LocalDate.parse(today)
    val streakFrom = carryover.streakFrom
    var continued = 0
    if (streakFrom != null && carryover.current > 0) {
        var cursor: LocalDate = streakFrom
        while (cursor <= now && cursor.toString() in actual) {
            continued++
            cursor = cursor.plusDays(1)
        }
    }
    val currentCarry = when {
        streakFrom == null -> carryover.current // older servers or an offline legacy cache
        streakFrom == now || continued > 0 && streakFrom.plusDays(continued.toLong()) >= now ->
            carryover.current + continued
        else -> 0
    }
    val best = maxOf(localBest, localCurrent, carryover.best, carryover.current + continued)
    fun cumulative(base: Int, from: LocalDate?): Int {
        if (base <= 0 || from == null) return base
        val cutoff = from.toString()
        return base + actual.count { it >= cutoff && it <= today }
    }
    val total = maxOf(actual.size, best, cumulative(carryover.total, carryover.totalFrom),
        cumulative(carryover.current, streakFrom))
    return CheckinProgress(total, maxOf(localCurrent, currentCarry), best)
}
