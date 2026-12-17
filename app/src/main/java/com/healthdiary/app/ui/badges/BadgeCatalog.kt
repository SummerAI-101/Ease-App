package com.healthdiary.app.ui.badges

import androidx.compose.ui.graphics.Color

/** 集章与收藏页使用同一套插画，避免新旧图案混用。 */
val Badge.stampRes: Int get() = BadgeIllustrations[id] ?: 0

/**
 * 一整套徽章进度口径。
 *
 * ⚠️ **所有会掉的指标一律取「历史峰值」**：减了 5kg 又反弹、连续打卡断了、健身房停了，
 * 徽章都不能变灰。徽章只发不收回，否则用户会看到它得而复失——那比没有更伤人。
 * 好在这几个峰值全都能从既有记录里推出来（记录不会删历史），不需要新建表。
 */
data class BadgeProgress(
    /** 历史最高连续打卡天数 */
    val bestStreak: Int = 0,
    /** 累计打卡天数（断签也算） */
    val totalCheckins: Int = 0,
    /** 历史最大减重 ×10（避免浮点比较；30 表示 3.0kg） */
    val maxLostKgX10: Int = 0,
    /** 运动总次数 */
    val exerciseCount: Int = 0,
    /** 单周最多运动几天 */
    val bestWeekExerciseDays: Int = 0,
    /** 健身房累计次数 / 历史最长连续周 */
    val gymTotal: Int = 0,
    /** 饮食记录条数 */
    val foodCount: Int = 0,
    /** 体重记录条数 */
    val bodyCount: Int = 0,
    /** 笔记篇数 */
    val noteCount: Int = 0,
    /** 喝水达标的天数（当天总量 ≥ 当时的日目标，这里用当前目标近似） */
    val waterGoalDays: Int = 0,
    /** 睡眠记录条数 */
    val sleepCount: Int = 0,
    val grantedBadgeIds: Set<String> = emptySet()
)

/** 徽章分组：给整组一个色系，铺在网格里才不会糊成一片灰蓝 */
enum class BadgeGroup(val label: String, val color: Color) {
    STREAK("连续打卡", Color(0xFFEAB308)),
    TOTAL("累计打卡", Color(0xFF3B82F6)),
    WEIGHT("减重里程", Color(0xFF10B981)),
    FITNESS("运动健身", Color(0xFFF97316)),
    HABIT("记录习惯", Color(0xFF8B5CF6)),
    START("起步", Color(0xFF64748B))
}

/**
 * 本地徽章。
 *
 * [metric] 是这枚徽章自己的取数口径——不再是所有徽章共用「历史最高连续天数」。
 * 之前那 3 枚其实是**同一枚徽章的三个刻度**，不是三种徽章；现在每种依据一组，才是真的「不同类型」。
 */
data class Badge(
    val id: String,
    val name: String,
    val description: String,
    val threshold: Int,
    /** 成就指标主题；每枚徽章使用独立插画。 */
    val theme: BadgeTheme,
    /** 第几级（1 起），决定内盘底部画几个点 */
    val level: Int,
    /** 这个主题一共有几级。≤1 的不画点 */
    val maxLevel: Int,
    val group: BadgeGroup,
    val metric: (BadgeProgress) -> Int
) {
    fun progressIn(p: BadgeProgress): Int =
        if (id in p.grantedBadgeIds) maxOf(metric(p), threshold) else metric(p)
    fun unlockedIn(p: BadgeProgress): Boolean = progressIn(p) >= threshold
    /** 进度 0..1，用于格子里的细进度条 */
    fun ratioIn(p: BadgeProgress): Float =
        if (threshold <= 0) 1f else (progressIn(p).toFloat() / threshold).coerceIn(0f, 1f)
}

object BadgeCatalog {

    /** 会弹「恭喜」弹窗的组。其余组静默点亮——20 多枚每枚都弹会非常吵 */
    val POPUP_GROUPS = setOf(BadgeGroup.STREAK, BadgeGroup.WEIGHT)

    /**
     * ⚠️ **`id` 是持久化的键**（`worn_badge_order` 的 JSON、备份文件都存它），一个都不能改。
     * 这次重做换掉的是 [Badge.theme] / [Badge.level]，**没有动 id**，所以老数据不会失联。
     *
     * 参数顺序：id, 名称, 说明, 阈值, 主题, 等级, 总级数, 分组, 取数口径。
     */
    private val progression = listOf(BadgeGroup.START, BadgeGroup.HABIT, BadgeGroup.FITNESS,
        BadgeGroup.WEIGHT, BadgeGroup.TOTAL, BadgeGroup.STREAK)

    val all: List<Badge> = listOf(
        // ---- 连续打卡：最难、最值得庆祝的一条线，保留弹窗。同主题 4 级 ----
        Badge("week", "坚持一周", "连续打卡满 7 天", 7, BadgeTheme.STREAK, 1, 4, BadgeGroup.STREAK) { it.bestStreak },
        Badge("month", "坚持一月", "连续打卡满 30 天", 30, BadgeTheme.STREAK, 2, 4, BadgeGroup.STREAK) { it.bestStreak },
        Badge("hundred", "坚持百天", "连续打卡满 100 天", 100, BadgeTheme.STREAK, 3, 4, BadgeGroup.STREAK) { it.bestStreak },
        Badge("year", "坚持一年", "连续打卡满 365 天", 365, BadgeTheme.STREAK, 4, 4, BadgeGroup.STREAK) { it.bestStreak },

        // ---- 累计打卡：断过签的人也有路走。同主题 4 级 ----
        Badge("total10", "小有积累", "累计打卡满 10 天", 10, BadgeTheme.TOTAL, 1, 4, BadgeGroup.TOTAL) { it.totalCheckins },
        Badge("total50", "习惯成自然", "累计打卡满 50 天", 50, BadgeTheme.TOTAL, 2, 4, BadgeGroup.TOTAL) { it.totalCheckins },
        Badge("total100", "百日之约", "累计打卡满 100 天", 100, BadgeTheme.TOTAL, 3, 4, BadgeGroup.TOTAL) { it.totalCheckins },
        Badge("total200", "长期主义", "累计打卡满 200 天", 200, BadgeTheme.TOTAL, 4, 4, BadgeGroup.TOTAL) { it.totalCheckins },

        // ---- 减重里程：取历史最大减重，反弹也不收回。同主题 4 级 ----
        Badge("lose1", "轻装上阵", "减重满 1 kg", 10, BadgeTheme.WEIGHT, 1, 4, BadgeGroup.WEIGHT) { it.maxLostKgX10 },
        Badge("lose3", "初见成效", "减重满 3 kg", 30, BadgeTheme.WEIGHT, 2, 4, BadgeGroup.WEIGHT) { it.maxLostKgX10 },
        Badge("lose5", "焕然一新", "减重满 5 kg", 50, BadgeTheme.WEIGHT, 3, 4, BadgeGroup.WEIGHT) { it.maxLostKgX10 },
        Badge("lose10", "脱胎换骨", "减重满 10 kg", 100, BadgeTheme.WEIGHT, 4, 4, BadgeGroup.WEIGHT) { it.maxLostKgX10 },

        // ---- 运动健身 ----
        Badge("firstMove", "迈开第一步", "记录第一次运动", 1, BadgeTheme.MOVE, 1, 2, BadgeGroup.START) { it.exerciseCount },
        Badge("move50", "动起来了", "累计运动满 50 次", 50, BadgeTheme.MOVE, 2, 2, BadgeGroup.FITNESS) { it.exerciseCount },
        Badge("week5", "一周五练", "某一周运动满 5 天", 5, BadgeTheme.WEEK5, 1, 1, BadgeGroup.FITNESS) { it.bestWeekExerciseDays },
        Badge("gym20", "健身房常客", "健身房打卡满 20 次", 20, BadgeTheme.GYM, 1, 1, BadgeGroup.FITNESS) { it.gymTotal },

        // ---- 记录习惯 ----
        Badge("food100", "食事记录者", "饮食记录满 100 条", 100, BadgeTheme.FOOD, 2, 2, BadgeGroup.HABIT) { it.foodCount },
        Badge("body30", "身体观察员", "体重记录满 30 次", 30, BadgeTheme.BODY, 2, 2, BadgeGroup.HABIT) { it.bodyCount },
        Badge("note10", "笔耕不辍", "写满 10 篇笔记", 10, BadgeTheme.NOTE, 1, 1, BadgeGroup.HABIT) { it.noteCount },
        Badge("water7", "水到渠成", "喝水达标满 7 天", 7, BadgeTheme.WATER, 1, 1, BadgeGroup.HABIT) { it.waterGoalDays },

        // ---- 起步：有过就永久保留。和上面同主题，只是第 1 级 ----
        Badge("firstFood", "记下第一餐", "记录第一条饮食", 1, BadgeTheme.FOOD, 1, 2, BadgeGroup.START) { it.foodCount },
        Badge("firstBody", "上秤了", "记录第一次体重", 1, BadgeTheme.BODY, 1, 2, BadgeGroup.START) { it.bodyCount },
        Badge("firstSleep", "睡个好觉", "记录第一次睡眠", 1, BadgeTheme.SLEEP, 1, 1, BadgeGroup.START) { it.sleepCount },

        // 新插画收藏：沿用既有记录指标，不改变已有成就条件。
        Badge("streak14", "山野晨光", "连续打卡满 14 天", 14, BadgeTheme.STREAK, 1, 1, BadgeGroup.STREAK) { it.bestStreak },
        Badge("total30", "好事发生", "累计打卡满 30 天", 30, BadgeTheme.TOTAL, 1, 1, BadgeGroup.TOTAL) { it.totalCheckins },
        Badge("checkin500", "把坚持刻下来", "累计打卡满 500 天", 500, BadgeTheme.TOTAL, 1, 1, BadgeGroup.TOTAL) { it.totalCheckins },
        Badge("exercise10", "小步也算数", "累计运动满 10 次", 10, BadgeTheme.MOVE, 1, 1, BadgeGroup.FITNESS) { it.exerciseCount },
        Badge("exercise100", "一路同行", "累计运动满 100 次", 100, BadgeTheme.MOVE, 1, 1, BadgeGroup.FITNESS) { it.exerciseCount },
        Badge("gym50", "湖畔休息站", "健身房打卡满 50 次", 50, BadgeTheme.GYM, 1, 1, BadgeGroup.FITNESS) { it.gymTotal },
        Badge("gym100", "山海同行", "健身房打卡满 100 次", 100, BadgeTheme.GYM, 1, 1, BadgeGroup.FITNESS) { it.gymTotal },
        Badge("food30", "好好吃饭", "饮食记录满 30 条", 30, BadgeTheme.FOOD, 1, 1, BadgeGroup.HABIT) { it.foodCount },
        Badge("note30", "树下读日子", "写满 30 篇笔记", 30, BadgeTheme.NOTE, 1, 1, BadgeGroup.HABIT) { it.noteCount },
        Badge("note100", "把日子种成花", "写满 100 篇笔记", 100, BadgeTheme.NOTE, 1, 1, BadgeGroup.HABIT) { it.noteCount },
        Badge("sleep7", "月夜小屋", "睡眠记录满 7 次", 7, BadgeTheme.SLEEP, 1, 1, BadgeGroup.HABIT) { it.sleepCount },
        Badge("sleep30", "早点睡", "睡眠记录满 30 次", 30, BadgeTheme.SLEEP, 1, 1, BadgeGroup.HABIT) { it.sleepCount },
        Badge("sleep100", "一起说晚安", "睡眠记录满 100 次", 100, BadgeTheme.SLEEP, 1, 1, BadgeGroup.HABIT) { it.sleepCount }
    ).sortedWith(compareBy<Badge> { progression.indexOf(it.group) }.thenBy { it.threshold })

    private val byId = all.associateBy { it.id }

    /** 徽章在总表里的次序。给「盖章」动效做错峰用 —— 一道道盖下来，而不是 23 枚同时炸。 */
    private val orderIndex: Map<String, Int> = all.withIndex().associate { (i, b) -> b.id to i }

    fun indexOf(badge: Badge): Int = orderIndex[badge.id] ?: 0

    fun find(id: String): Badge? = byId[id]

    /** 当前达标和曾经收藏的徽章都算入收藏，且只统计目录中的徽章。 */
    fun collectedIds(progress: BadgeProgress, previouslyCollected: Set<String>): Set<String> =
        all.mapNotNullTo(mutableSetOf()) { badge ->
            badge.id.takeIf { it in previouslyCollected || badge.unlockedIn(progress) }
        }

    /** 徽章页按组展示时的顺序 */
    val grouped: List<Pair<BadgeGroup, List<Badge>>> =
        progression.map { g -> g to all.filter { it.group == g } }.filter { it.second.isNotEmpty() }
}
