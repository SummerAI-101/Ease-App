package com.healthdiary.app.data.ai

import com.healthdiary.app.data.entity.FoodRecordEntity
import com.healthdiary.app.data.fasting.EatingWindow
import com.healthdiary.app.data.fasting.planTimes
import com.healthdiary.app.util.MealPlan
import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime
import kotlin.math.roundToInt

internal object CareSignals {
    data class Steps(val total: Int, val time: Long)
    data class Food(val kind: String, val detail: String)

    fun stepHistory(previous: List<Steps>, latest: Steps?, now: Long): List<Steps> =
        (previous + listOfNotNull(latest)).filter { now - it.time in 0L..5_400_000L }
            .distinctBy { it.time }.sortedBy { it.time }.takeLast(12)

    fun stepGain(samples: List<Steps>, now: Long): Int? {
        val last = samples.lastOrNull()?.takeIf { now - it.time in 0L..2_100_000L } ?: return null
        val baseline = samples.filter { last.time - it.time in 480_000L..5_400_000L }
            .minOfOrNull { it.total } ?: return null
        return (last.total - baseline).takeIf { it >= 1_500 }
    }

    fun food(
        records: List<FoodRecordEntity>,
        target: Float,
        at: ZonedDateTime,
        window: EatingWindow,
        savedTimes: Map<String, String>,
        hasMentionedMeal: Boolean
    ): Food? {
        val now = at.toInstant().toEpochMilli()
        val logged = records.filter { it.kcal.isFinite() && it.kcal > 0f }
        val total = logged.sumOf { it.kcal.toDouble() }
        val recent = logged.filter { now - it.createdAt in 0L..5_400_000L }.sumOf { it.kcal.toDouble() }
        if (target.isFinite() && target > 0f && total >= target * 1.22f &&
            total - target >= 350f && recent >= maxOf(440f, target * .24f)) {
            return Food("extra", (total - target).roundToInt().toString())
        }

        if (hasMentionedMeal || (window.enabled && !window.status(at).eating)) return null
        val mealTimes = window.planTimes(savedTimes)
        val mealLabels = mapOf("breakfast" to "早餐", "lunch" to "午餐", "dinner" to "晚餐")
        val relevantMeal = mealLabels.keys.filter { it in savedTimes }.mapNotNull { meal ->
            val scheduled = at.toLocalDate().atTime(LocalTime.parse(MealPlan.timeOf(mealTimes, meal))).atZone(at.zone)
            val elapsed = Duration.between(scheduled, at).toMinutes()
            if (elapsed in 55L..115L && (!window.enabled || window.status(scheduled).eating)) meal to scheduled else null
        }.maxByOrNull { it.second } ?: return null
        val mealStart = relevantMeal.second.minusMinutes(40).toInstant().toEpochMilli()
        return if (records.none { it.mealType == relevantMeal.first || it.createdAt in mealStart..now })
            Food("missed", mealLabels.getValue(relevantMeal.first)) else null
    }

    private val mealAcknowledgement = Regex(
        "^[嗯啊哦，,。\\s]*(?:我)?(?:今天)?(?:早饭|午饭|晚饭|早餐|午餐|晚餐|早上|中午|晚上)?" +
            "(?:刚刚|刚|已经|早就)?(?:吃了|吃过|吃完|用过餐|吃饱)"
    )
    fun mentionsMeal(text: String): Boolean = mealAcknowledgement.containsMatchIn(text.trim())

    private val activityAcknowledgement = Regex(
        "^[嗯啊哦，,。\\s]*(?:我)?(?:今天)?(?:已经|刚刚|刚)(?:练完|跑完|运动完|锻炼完|散步回来)"
    )
    fun mentionsActivity(text: String): Boolean = activityAcknowledgement.containsMatchIn(text.trim())
}
