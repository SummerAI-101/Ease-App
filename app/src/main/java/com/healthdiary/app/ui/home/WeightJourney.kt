package com.healthdiary.app.ui.home

import com.healthdiary.app.data.entity.BodyRecordEntity
import com.healthdiary.app.data.entity.bodyRecordOrder
import com.healthdiary.app.ui.components.EtaState
import com.healthdiary.app.ui.components.estimateEta
import com.healthdiary.app.ui.components.weightProgress
import java.time.LocalDate
import java.time.temporal.ChronoUnit

internal data class WeightMilestone(val fraction: Float, val weightKg: Float, val reached: Boolean)

internal fun weightMilestones(initial: Float, current: Float, target: Float): List<WeightMilestone> {
    if (!initial.isFinite() || !current.isFinite() || !target.isFinite() || target <= 0f || current <= 0f || initial <= target) return emptyList()
    val progress = weightProgress(initial, current, target)
    return (1..4).map { step ->
        val fraction = step / 4f
        WeightMilestone(fraction, initial - (initial - target) * fraction, progress + .00001f >= fraction)
    }
}

/** Same trend estimator as the detail card, with fresh, valid, distinct-day evidence. */
internal fun homeWeightEta(records: List<BodyRecordEntity>, target: Float, current: Float, today: String): EtaState {
    if (!current.isFinite() || !target.isFinite() || current <= 0f || target <= 0f) return EtaState.Accumulating
    if (current <= target) return EtaState.Reached
    val date = runCatching { LocalDate.parse(today) }.getOrNull() ?: return EtaState.Accumulating
    val daily = records.filter {
        it.weightKg.isFinite() && it.weightKg > 0f && runCatching { LocalDate.parse(it.date) <= date }.getOrDefault(false)
    }.sortedWith(bodyRecordOrder).associateBy { it.date }.values.toList()
    val recent = daily.filter { it.date >= date.minusDays(14).toString() }
    if (recent.size < 3 || ChronoUnit.DAYS.between(LocalDate.parse(recent.first().date), LocalDate.parse(recent.last().date)) < 7 || ChronoUnit.DAYS.between(LocalDate.parse(recent.last().date), date) > 7) return EtaState.Accumulating
    return estimateEta(daily, target, current, today)
}
