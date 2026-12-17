package com.healthdiary.app.ui.profile

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** Inclusive dates; elapsed days, never a fixed number of milliseconds. */
internal fun reportDateRange(range: String, anchor: String, rollingWeek: Boolean = false): Pair<String, String> {
    val end = LocalDate.parse(anchor)
    val start = when (range) {
        "week" -> if (rollingWeek) end.minusDays(6) else end.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        "month" -> end.withDayOfMonth(1)
        "thirty" -> end.minusDays(29)
        else -> end
    }
    return start.toString() to end.toString()
}
