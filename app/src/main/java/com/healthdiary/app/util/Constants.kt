package com.healthdiary.app.util

/** 餐次常量 */
object MealType {
    const val BREAKFAST = "breakfast"
    const val LUNCH = "lunch"
    const val DINNER = "dinner"
    const val SNACK = "snack"
    val all = listOf(BREAKFAST, LUNCH, DINNER, SNACK)

    fun label(type: String): String = when (type) {
        BREAKFAST -> "早餐"
        LUNCH -> "午餐"
        DINNER -> "晚餐"
        else -> "加餐"
    }
}

/** 活动水平（1 久坐 ~ 5 高强度），对应活动系数 */
object ActivityLevel {
    const val SEDENTARY = 1
    const val LIGHT = 2
    const val MODERATE = 3
    const val ACTIVE = 4
    const val VERY_ACTIVE = 5

    fun label(level: Int): String = when (level) {
        SEDENTARY -> "久坐"
        LIGHT -> "轻度活动"
        MODERATE -> "中度活动"
        ACTIVE -> "高度活动"
        else -> "高强度"
    }

    fun desc(level: Int): String = when (level) {
        SEDENTARY -> "几乎不运动"
        LIGHT -> "每周运动 1-3 天"
        MODERATE -> "每周运动 3-5 天"
        ACTIVE -> "每周运动 6-7 天"
        else -> "体力劳动或每天训练"
    }
}

/** 食物分类 */
object FoodCategory {
    /**
     * 食堂 / 外卖。两个来源共用这一个分类名：
     * - Room 食物库里手写的食堂家常菜（见 `SeedData.foods`）；
     * - 内置营养库里**按来源文件**判定的品牌单品与快餐套餐（见 `NutritionIndex.build`）。
     *
     * ⚠️ 营养库那边不能用「有没有份量」判定：`food_db_light.json` 的蛋白粉 / 每日坚果 /
     * 水煮西兰花也是按份计量的（70 条），会被误收进「外卖」。
     */
    const val CANTEEN = "食堂外卖"

    /** 「不过滤」那一档。搜索页与食物本页的分类标签都以它打头 */
    const val ALL = "全部"

    /** 顺序即搜索页分类标签的展示顺序。「食堂外卖」放最前——目标用户最高频的一档 */
    val all = listOf(
        CANTEEN,
        "主食", "肉蛋奶", "蔬菜", "水果", "豆制品",
        "饮品", "零食", "坚果", "调味", "其他"
    )
}

/** 运动计划类型：单日（每日重复）/ 一周 */
object PlanMode {
    const val DAY = "day"
    const val WEEK = "week"

    fun label(mode: String): String = when (mode) {
        WEEK -> "每周"
        else -> "每日"
    }
}

/** 自定义运动强度档位：(名称, MET, 示例) */
val CustomIntensityLevels = listOf(
    Triple("低强度", 3.0f, "散步、瑜伽"),
    Triple("中强度", 5.0f, "快走、骑自行车"),
    Triple("高强度", 8.0f, "跑步、跳绳、游泳")
)

/** 睡眠质量：quality 1..5 对应 */
object SleepQuality {
    val labels = listOf("很好", "较好", "一般", "较差", "很差")

    fun label(quality: Int): String = labels.getOrElse(quality - 1) { "一般" }
}
