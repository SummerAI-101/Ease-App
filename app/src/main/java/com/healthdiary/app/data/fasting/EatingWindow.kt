package com.healthdiary.app.data.fasting

import java.time.ZonedDateTime

/** A recurring local-wall-clock schedule, not a physiological fasting measurement. */
data class EatingWindow(val enabled: Boolean = false, val startMinute: Int = 480,
    val eatingHours: Int = 12, val reminders: Boolean = false) {
    init { require(startMinute in 0..1439); require(eatingHours in listOf(8, 10, 12)) }
    val endMinute: Int get() = (startMinute + eatingHours * 60) % 1440
    fun status(now: ZonedDateTime): WindowStatus {
        val today = now.toLocalDate().atStartOfDay(now.zone).withHour(startMinute / 60).withMinute(startMinute % 60)
        val start = if (now < today) today.minusDays(1) else today
        // Wall-clock end, including cross-midnight windows and DST changes.
        val end = start.toLocalDate().atStartOfDay(now.zone).plusDays(if (endMinute <= startMinute) 1 else 0)
            .withHour(endMinute / 60).withMinute(endMinute % 60)
        val eating = now < end
        val from = if (eating) start else end
        val until = if (eating) end else today.plusDays(if (now >= today) 1 else 0)
        val total = java.time.Duration.between(from, until).seconds.coerceAtLeast(1)
        val remaining = java.time.Duration.between(now, until).seconds.coerceAtLeast(0)
        return WindowStatus(eating, until, remaining, (1f - remaining.toFloat()/total).coerceIn(0f,1f))
    }

    internal fun chatContext(now: ZonedDateTime): String {
        if (!enabled) return "未开启"
        val current = status(now)
        val next = current.next.format(java.time.format.DateTimeFormatter.ofPattern("M月d日 HH:mm"))
        val state = if (current.eating) "当前已开启，结束于$next" else "当前已关闭，下次开启于$next"
        return "${24 - eatingHours}+${eatingHours}，${hm(startMinute)}至${hm(endMinute)}。$state。"
    }
    companion object { fun hm(minute: Int) = "%02d:%02d".format(minute/60, minute%60) }
}
data class WindowStatus(val eating: Boolean, val next: ZonedDateTime, val remainingSeconds: Long, val progress: Float)

/** Fill in meal times the user has not set using the recurring window. */
fun EatingWindow.planTimes(saved: Map<String, String>): Map<String, String> {
    if (!enabled) return saved
    val span = eatingHours * 60
    val fractions = listOf("breakfast" to 0f, "lunch" to .40f, "dinner" to .75f, "bedtime" to .94f)
    return fractions.associate { (key, fraction) ->
        key to EatingWindow.hm((startMinute + (span * fraction).toInt()) % 1440)
    } + saved
}
