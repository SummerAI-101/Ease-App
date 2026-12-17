package com.healthdiary.app.util.recommend

/**
 * 首页「上周回顾」的门槛。
 *
 * ⚠️ **这两个数不是用户设的**——项目里压根没有「每周运动几天」这个设置项
 * （计划页只有 `planWeeks`，那是计划总周数，不是周目标）。
 * 所以它们是明确写死的默认常量，**卡片文案必须把门槛写出来**
 * （「上周运动 1 天，目标 3 天」），不能让用户以为是自己什么时候设过。
 *
 * 哪天真的加了设置项，改这里一处即可，判据与文案都跟着走。
 */
object WeeklyGoals {
    /** 运动天数门槛。口径见 [workoutDates]（「最小行动」下线后只剩真锻炼这一种） */
    const val WORKOUT_DAYS = 3

    /** 饮食记录天数门槛：记过至少一笔就算这天记了 */
    const val FOOD_DAYS = 5
}

/**
 * 上周达成情况。纯数据，不含任何「该不该展示」的判断——那个在 [shouldShowWeeklyReview]。
 *
 * 用**天数**而不是热量/时长：这个卡的目的是「上周有没有坚持」，
 * 热量高低会让它变成一张成绩单，而它想说的是「这周可以补回来」。
 */
data class WeeklyReview(
    /** 上周一的日期，同时是这张卡的「周期身份」——换一周就是新的一张卡 */
    val weekStart: String,
    val workoutDays: Int,
    val foodDays: Int
) {
    val workoutGoal: Int get() = WeeklyGoals.WORKOUT_DAYS
    val foodGoal: Int get() = WeeklyGoals.FOOD_DAYS

    val workoutMet: Boolean get() = workoutDays >= workoutGoal
    val foodMet: Boolean get() = foodDays >= foodGoal
    val allMet: Boolean get() = workoutMet && foodMet
}

/**
 * 汇总上周数据。
 *
 * [workoutDates] 传 [workoutDates] 那份（只认真锻炼）。它以前有第二个参数，
 * 把「完成过最小行动」也算成动过——那个功能下线后两个口径塌成了一个。
 *
 * ⚠️ 因为这张卡**只在没达标时才显示**，口径变窄会让它更常出现。
 */
fun weeklyReviewOf(
    weekStart: String,
    workoutDates: Collection<String>,
    foodDates: Collection<String>
): WeeklyReview = WeeklyReview(
    weekStart = weekStart,
    workoutDays = workoutDates.toSet().size,
    foodDays = foodDates.toSet().size
)

/**
 * 这张卡该不该出现。
 *
 * 需求要点是「**未达成也显示**，而不是完成了才显示、没完成就沉默」——
 * 所以判据是「**有没达成的项**」，全都达成了反而没什么可说的（没有需要鼓励的事），
 * 天天顶着一张「你上周很棒」的卡只会让人把它当噪音。
 *
 * [dismissedWeek] 是用户上次关掉的那张卡属于哪一周（周一的日期，空串 = 没关过）。
 * 存「周」而不是时间戳：关掉就是这一周的事，下周自然又是一张新卡，
 * 不需要再维护一套「隔几天再提」的状态机。
 */
fun shouldShowWeeklyReview(review: WeeklyReview, dismissedWeek: String): Boolean =
    !review.allMet && review.weekStart != dismissedWeek
