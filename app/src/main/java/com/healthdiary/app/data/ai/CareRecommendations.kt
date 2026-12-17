package com.healthdiary.app.data.ai

import com.healthdiary.app.data.entity.BodyRecordEntity
import com.healthdiary.app.data.entity.bodyRecordOrder
import com.healthdiary.app.data.entity.ProfileEntity
import com.healthdiary.app.data.fasting.EatingWindow
import com.healthdiary.app.data.fasting.planTimes
import com.healthdiary.app.util.MealPlan
import com.healthdiary.app.util.MealSlot
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

internal object CareRecommendations {
    enum class Stage { GENERAL, MAINTAIN, PROGRESS, REVIEW, RECOVERY }
    val waterCheckTime: LocalTime = LocalTime.of(15, 0)
    private val waterCheckEnd: LocalTime = LocalTime.of(18, 0)

    fun waterDue(time: LocalTime): Boolean = time >= waterCheckTime && time < waterCheckEnd

    fun water(totalMl: Int, goalMl: Int, recordedRecently: Boolean): String? = when {
        goalMl <= 0 || totalMl * 2L >= goalMl -> null
        totalMl > 0 -> "今天记下的饮水有 $totalMl 毫升 比平时目标少一点 忙完手上的事记得喝几口水"
        recordedRecently -> "今天还没看到饮水记录 忙起来别忘了倒杯水慢慢喝几口呀"
        else -> null
    }

    fun stage(profile: ProfileEntity?, records: List<BodyRecordEntity>, today: LocalDate): Stage {
        if (profile == null || profile.age < 18 || profile.heightCm !in 120f..230f ||
            profile.targetWeightKg !in 25f..350f ||
            (profile.weightKg > 0f && profile.targetWeightKg > profile.weightKg + .5f)) return Stage.GENERAL
        val points = records.filter {
            it.date in today.minusDays(13).toString()..today.toString() && it.weightKg in 25f..350f
        }.sortedWith(bodyRecordOrder).associate { it.date to it.weightKg }
        val current = points.entries.lastOrNull() ?: return Stage.GENERAL
        if (current.key < today.minusDays(5).toString()) return Stage.GENERAL
        val heightM = profile.heightCm / 100
        if (minOf(current.value, profile.targetWeightKg) / (heightM * heightM) < 18.5f) return Stage.GENERAL
        val recent = points.filterKeys { it >= today.minusDays(6).toString() }.values
        val baseline = points.filterKeys { it < today.minusDays(6).toString() }.values
        if (recent.size < 3) return Stage.GENERAL
        val average = recent.average()
        val change = if (baseline.size >= 3) average - baseline.average() else null
        if (change != null && change < -average * .01) {
            val middle = recent.sorted()[recent.size / 2]
            val previousMiddle = baseline.sorted()[baseline.size / 2]
            if (middle - previousMiddle < -average * .01) return Stage.RECOVERY
        }
        if (average <= profile.targetWeightKg + .5f) return Stage.MAINTAIN
        if (change == null) return Stage.GENERAL
        return if (change < -.3) Stage.PROGRESS else Stage.REVIEW
    }

    fun mealDue(
        at: ZonedDateTime,
        window: EatingWindow,
        times: Map<String, String>,
        completed: Set<String>
    ): MealSlot? {
        if (window.enabled && !window.status(at).eating) return null
        val mealTimes = window.planTimes(times)
        return MealSlot.entries.filter { it != MealSlot.BEDTIME && it.id !in completed }.mapNotNull { slot ->
            val scheduled = at.toLocalDate().atTime(LocalTime.parse(MealPlan.timeOf(mealTimes, slot))).atZone(at.zone)
            val minutes = Duration.between(scheduled, at).toMinutes()
            if (minutes in -30..30 && (!window.enabled || window.status(scheduled).eating)) {
                slot to kotlin.math.abs(minutes)
            } else null
        }.minByOrNull { it.second }?.first
    }

    fun exerciseDue(at: ZonedDateTime, times: Map<String, String>, alreadyActive: Boolean): Boolean {
        if (alreadyActive) return false
        val planned = at.toLocalDate().atTime(LocalTime.parse(MealPlan.timeOf(times, MealPlan.KEY_EXERCISE))).atZone(at.zone)
        return Duration.between(planned, at).toMinutes() in 0..45
    }

    fun diet(stage: Stage, meal: MealSlot, plannedDish: String?): String {
        val label = meal.label
        return when (stage) {
            Stage.GENERAL -> "还没想好${label}吃什么的话 可以先挑样爱吃的主食 再搭点蔬菜和鸡蛋豆腐或鱼肉"
            Stage.RECOVERY -> "最近平均体重降得快了些 ${label}照平时吃 给主食和蛋白质都留个位置 吃舒服了再忙"
            Stage.MAINTAIN -> "最近的体重已经接近目标啦 ${label}照平时吃 挑个你吃着舒服的搭配就好"
            Stage.REVIEW, Stage.PROGRESS -> {
                val dish = plannedDish?.substringBefore('。')?.trim()?.take(64)
                    ?.takeIf { it.isNotBlank() && !it.startsWith("当前忌口条件") }
                val note = if (stage == Stage.PROGRESS) "最近的平均体重在往目标靠近 照着现在的步子来就好"
                    else "最近的平均体重变化不大 今天先照常吃正餐"
                val suggestion = if (dish != null) "还在想${label}吃什么的话 计划里的${dish}可以参考"
                    else "${label}可以搭份主食和蔬菜 再选样喜欢的鱼肉鸡蛋或豆制品"
                "$note\n\n$suggestion"
            }
        }
    }

    fun exercise(stage: Stage, recentActivities: List<String>): String {
        val familiar = recentActivities.firstNotNullOfOrNull { name ->
            when {
                listOf("散步", "健走", "步行").any { it in name } -> "在平路上轻松走一段"
                listOf("拉伸", "瑜伽", "舒展").any { it in name } -> "做一组熟悉的轻柔舒展"
                listOf("骑车", "骑行", "自行车").any { it in name } -> "轻松骑一小段"
                else -> null
            }
        } ?: "轻松走一段或做几下舒展"
        return when (stage) {
            Stage.RECOVERY -> "最近平均体重降得快了些 到活动时间啦 今天轻松散个步 觉得累就歇会儿"
            Stage.MAINTAIN -> "到你留给活动的时间啦 今天可以${familiar} 照着自己舒服的节奏来"
            Stage.PROGRESS -> "到活动时间啦 手上的事忙完了可以${familiar} 给自己换换心情"
            Stage.REVIEW -> "现在方便的话可以${familiar} 先动一小会儿觉得舒服再继续"
            Stage.GENERAL -> "到你安排的活动时间啦 想动一动的话可以${familiar}"
        }
    }
}
