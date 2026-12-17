package com.healthdiary.app.util

/** 推荐运动条目（草稿，尚未入库） */
data class PlanItemDraft(
    val dayOfWeek: Int?,   // null=每日计划；1=周一 .. 7=周日
    val exerciseName: String,
    val met: Float,
    val minutes: Float
)

/**
 * 系统运动推荐：根据用户体重给出每日 / 一周运动安排。
 * 体重越大越推荐低冲击项目以保护关节，体重轻者加入跑步、跳绳等高消耗项目。
 */
object ExercisePlanner {

    private data class Exercise(val name: String, val met: Float)

    private data class Tier(
        val label: String,
        val warmup: Exercise,   // 热身 / 低强度
        val cardio: Exercise,   // 主有氧
        val cardio2: Exercise,  // 换项有氧
        val strength: Exercise  // 力量
    )

    private fun tier(weightKg: Float): Tier = when {
        weightKg >= 90f -> Tier(
            "大体重 · 低冲击",
            Exercise("快走", 4.3f),
            Exercise("游泳", 8.0f),
            Exercise("骑行", 7.5f),
            Exercise("力量训练", 6.0f)
        )
        weightKg >= 70f -> Tier(
            "中等体重 · 中强度",
            Exercise("快走", 4.3f),
            Exercise("慢跑", 8.0f),
            Exercise("健身操", 7.0f),
            Exercise("力量训练", 6.0f)
        )
        weightKg >= 55f -> Tier(
            "标准体重 · 有氧燃脂",
            Exercise("慢跑", 8.0f),
            Exercise("跳绳", 11.0f),
            Exercise("慢跑", 8.0f),
            Exercise("力量训练", 6.0f)
        )
        else -> Tier(
            "偏瘦 · 增肌塑形",
            Exercise("慢跑", 8.0f),
            Exercise("跑步", 9.8f),
            Exercise("跳绳", 11.0f),
            Exercise("力量训练", 6.0f)
        )
    }

    /** 每日推荐：热身 + 主有氧 + 拉伸放松，约 40-45 分钟 */
    fun recommendDay(weightKg: Float): List<PlanItemDraft> {
        val t = tier(weightKg)
        return listOf(
            PlanItemDraft(null, t.warmup.name, t.warmup.met, 10f),
            PlanItemDraft(null, t.cardio.name, t.cardio.met, 30f),
            PlanItemDraft(null, "拉伸放松", 2.5f, 10f)
        )
    }

    /** 一周推荐：力量 / 有氧 / 柔韧穿插，含一天休息日 */
    fun recommendWeek(weightKg: Float): List<PlanItemDraft> {
        val t = tier(weightKg)
        return listOf(
            PlanItemDraft(1, t.strength.name, t.strength.met, 25f),
            PlanItemDraft(1, t.warmup.name, t.warmup.met, 10f),
            PlanItemDraft(2, t.cardio.name, t.cardio.met, 30f),
            PlanItemDraft(2, "拉伸放松", 2.5f, 10f),
            PlanItemDraft(3, "瑜伽", 3.0f, 30f),
            PlanItemDraft(4, t.strength.name, t.strength.met, 25f),
            PlanItemDraft(4, t.warmup.name, t.warmup.met, 10f),
            PlanItemDraft(5, t.cardio2.name, t.cardio2.met, 35f),
            PlanItemDraft(6, t.cardio.name, t.cardio.met, 30f),
            PlanItemDraft(6, "拉伸放松", 2.5f, 10f),
            PlanItemDraft(7, "散步", 3.0f, 30f)
        )
    }

    /** 推荐的强度档位说明（体重分层） */
    fun tierLabel(weightKg: Float): String = tier(weightKg).label

    /** 预估总消耗（按当前体重） */
    fun totalKcal(drafts: List<PlanItemDraft>, weightKg: Float): Float =
        drafts.sumOf { Calculations.exerciseKcal(it.met, weightKg, it.minutes).toDouble() }.toFloat()
}
