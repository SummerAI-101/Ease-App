package com.healthdiary.app.data.activity

data class DailyActivitySnapshot(val steps: Int, val kcal: Float?)

data class DailyActivityNotificationEvent(
    val snapshot: DailyActivitySnapshot, val postedAt: Long, val fromActiveNotification: Boolean = false
)

/** Huawei's cumulative daily notification. Goal reminders and watch connection messages are not data. */
object DailyActivityNotificationParser {
    const val PACKAGE = "com.huawei.health"
    private const val NUMBER = "(?:\\d{1,3}(?:,\\d{3})+|\\d{1,7})"
    private const val STEPS = "(?:今日|今天|当前|全天)?\\s*(?:步数\\s*[:：]?\\s*)?($NUMBER)\\s*步"
    private const val KCAL = "(?:活动消耗\\s*[:：]?\\s*)?($NUMBER(?:\\.\\d{1,2})?)\\s*(?:千卡|大卡|kcal)"
    private val dailyHeaders = setOf("华为运动健康", "运动健康", "今日活动", "今日步数", "今天步数", "全天活动")
    private val dailyStepPrefixes = listOf("今日", "今天", "全天", "当前步数")
    private val summary = Regex("$STEPS\\s*(?:[·•|｜,，]\\s*)?$KCAL", RegexOption.IGNORE_CASE)
    private val stepsOnly = Regex(STEPS)
    private val caloriesOnly = Regex(KCAL, RegexOption.IGNORE_CASE)

    fun parse(packageName: String, title: String, texts: List<String>): DailyActivitySnapshot? {
        if (packageName != PACKAGE) return null
        val header = title.trim().take(120)
        val isDailyHeader = header in dailyHeaders
        val candidates = if (isDailyHeader) {
            texts.take(16).flatMap { it.take(1024).lines() }.map { it.trim() }.distinct()
        } else listOf(header)
        val totals = candidates.mapNotNull { summary.matchEntire(it) }
        val stepMatches = totals.map { it.groupValues[1] } +
            candidates.mapNotNull { line ->
                // A bare step total needs a known daily title; workout notifications can show their own steps.
                if (!isDailyHeader && dailyStepPrefixes.none { line.startsWith(it) }) null
                else stepsOnly.matchEntire(line)?.groupValues?.get(1)
            }
        val count = stepMatches.map {
            it.replace(",", "").toIntOrNull()?.takeIf { value -> value in 0..200_000 } ?: return null
        }.distinct().singleOrNull() ?: return null
        val calorieMatches = totals.map { it.groupValues[2] } +
            if (isDailyHeader || stepsOnly.matches(header)) {
                (if (isDailyHeader) candidates else texts.take(16).map { it.take(1024).trim() })
                    .mapNotNull { caloriesOnly.matchEntire(it)?.groupValues?.get(1) }
            } else emptyList()
        val calories = calorieMatches.map {
            it.replace(",", "").toFloatOrNull()?.takeIf { value -> value in 0f..20_000f } ?: return null
        }.distinct()
        if (calories.size > 1) return null
        return DailyActivitySnapshot(count, calories.singleOrNull())
    }

}
