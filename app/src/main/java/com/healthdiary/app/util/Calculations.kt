package com.healthdiary.app.util

import java.util.Locale
import kotlin.math.ceil

/** 减脂相关计算 */
object Calculations {

    fun isMale(gender: String): Boolean = gender == "男"

    /** Mifflin-St Jeor 基础代谢 */
    fun bmr(weightKg: Float, heightCm: Float, age: Int, gender: String): Float {
        val base = 10f * weightKg + 6.25f * heightCm - 5f * age
        return base + (if (isMale(gender)) 5f else -161f)
    }

    fun activityFactor(level: Int): Float = when (level) {
        1 -> 1.2f
        2 -> 1.375f
        3 -> 1.55f
        4 -> 1.725f
        else -> 1.9f
    }

    /**
     * **没有当天实测数据时**的全天消耗估算 = BMR × 活动系数。
     *
     * ⚠️ 它只是统一模型 `util/DailyEnergy.kt` 的一个**分支**，不是另一套公式：
     *
     * ```
     * 全天总消耗 = 基础代谢 + 日常活动额外消耗 + 专项运动额外消耗
     *            = BMR + [有实测 ? 实测 : BMR × (系数 − 1)] + 当天运动记录
     * ```
     *
     * 令「日常活动」那一项回落到估算，就是 `BMR + BMR × (系数 − 1)` = `BMR × 系数`，
     * 也就是这个函数。所以**已经记了饮食/运动的具体某一天**不要调它，要用
     * `EnergyService`（首页 / 运动页 / 热量详情页 / 报表都走那条）；
     * 它留给「还没有具体某一天」的地方：建档预览、计划设定、"平时一天大概多少"。
     */
    fun tdee(bmr: Float, activityLevel: Int): Float = bmr * activityFactor(activityLevel)

    /** 建议摄入热量 = TDEE − 每日缺口 */
    fun dailyTargetKcal(tdee: Float, deficit: Int): Float =
        (tdee - deficit).coerceAtLeast(1000f)

    /** 由热量目标换算参考克数，按蛋白质 20%、碳水 50%、脂肪 30% 排列。 */
    fun macroGoals(targetKcal: Float): Triple<Float, Float, Float> {
        if (!targetKcal.isFinite() || targetKcal <= 0f) return Triple(0f, 0f, 0f)
        return Triple(
            targetKcal * 0.20f / 4f,
            targetKcal * 0.50f / 4f,
            targetKcal * 0.30f / 9f
        )
    }

    /** 运动热量 = MET × 体重(kg) × 时长(h) */
    fun exerciseKcal(met: Float, weightKg: Float, minutes: Float): Float =
        met * weightKg * (minutes / 60f)

    /**
     * 当日热量缺口 = **全天总消耗 − 当天总摄入**。
     *
     * 参数就叫 `expenditure` 而不是 `bmr`/`tdee`——**签名本身就是防线**：
     * 传裸 BMR 进来会算出差一个活动系数的缺口，而那种错误在代码上看不出来。
     *
     * 历史上这里踩过两次坑，两次都是「两个操作数不是同一套口径」：
     * - 更早：(BMR + 运动消耗) − 摄入 —— 运动算进来了，但踩的是 BMR；
     * - 2026-10-01：换成 BMR × 活动系数 − 摄入 —— 口径自洽了，但**当天运动被排除在外**，
     *   于是「删掉一条运动记录，热量缺口纹丝不动」。
     *
     * 现在两个操作数都来自 `util/DailyEnergy.kt` 的同一个 `DayEnergy`：
     * `DayEnergy.gap` 就是 `全天总消耗 − 当天摄入`，需要缺口请直接用那个属性。
     * 这个函数留着是给**逐日聚合**（周报/月报/报表）用的——那边逐日算完再取平均。
     */
    fun dailyGap(expenditure: Float, intakeKcal: Float): Float = expenditure - intakeKcal

    /** 按每周减约 0.5kg 预估减脂周期（周） */
    fun estimateWeeks(currentKg: Float, targetKg: Float, ratePerWeek: Float = 0.5f): Int {
        val need = currentKg - targetKg
        if (need <= 0f) return 0
        return ceil(need / ratePerWeek).toInt()
    }

    /**
     * Deurenberg 体脂率估算公式（成人）：
     * 体脂率% = 1.20 × BMI + 0.23 × 年龄 − 10.8 × 性别 − 5.4（男=1，女=0）
     */
    fun bodyFatPercentage(bmi: Float, age: Int, gender: String): Float {
        val sex = if (isMale(gender)) 1f else 0f
        return (1.20f * bmi + 0.23f * age - 10.8f * sex - 5.4f).coerceIn(3f, 60f)
    }

    /** 睡眠时长（分钟）：入睡与起床为 "HH:mm"，跨午夜自动加 24h */
    fun sleepDurationMinutes(sleepTime: String, wakeTime: String): Int {
        val s = parseHm(sleepTime) ?: return 0
        val w = parseHm(wakeTime) ?: return 0
        var diff = w - s
        if (diff < 0) diff += 24 * 60
        return diff
    }

    /** 将手动输入的时间规范为 HH:mm（非法输入返回原串） */
    fun normalizeHm(time: String): String {
        val m = parseHm(time) ?: return time
        return String.format(Locale.CHINA, "%02d:%02d", m / 60, m % 60)
    }

    /** 解析 HH:mm（允许 "7:5" 这类未补零输入），非法返回 null */
    private fun parseHm(time: String): Int? {
        val parts = time.split(":")
        if (parts.size != 2) return null
        val h = parts[0].trim().toIntOrNull() ?: return null
        val m = parts[1].trim().toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }
}
