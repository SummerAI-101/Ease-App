package com.healthdiary.app.util

/**
 * 健身房连续/累计天数。
 *
 * 从日期集合算，**不落库**——这样「删掉某天」之后连续天数会自动重算，
 * 不会像存字段那样留下一个对不上的旧值。
 */
object GymStreak {

    /** 累计去过多少天 */
    fun totalDays(dates: Collection<String>): Int = dates.toSet().size

    /**
     * 当前连续天数：从今天（或昨天）往前数不断的天数。
     *
     * 「从昨天起算」是刻意的：今天还没去不该算断——否则每天凌晨用户的连续天数会先归零一次，
     * 当天去了再跳回来，看着像 bug。
     */
    fun currentStreak(dates: Collection<String>, today: String): Int {
        val set = dates.toHashSet()
        if (set.isEmpty()) return 0
        // 起点：今天有记录就从今天数，否则从昨天数；两天都没有就是断了
        var cursor = when {
            set.contains(today) -> today
            set.contains(DateUtils.addDays(today, -1)) -> DateUtils.addDays(today, -1)
            else -> return 0
        }
        var n = 0
        while (set.contains(cursor)) {
            n++
            cursor = DateUtils.addDays(cursor, -1)
        }
        return n
    }
}
