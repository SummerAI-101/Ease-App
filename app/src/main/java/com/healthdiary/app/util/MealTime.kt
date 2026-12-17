package com.healthdiary.app.util

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/** One rule for camera captures and the manual-entry default, in the device's local time. */
object MealTime {
    fun at(time: LocalTime): String = when (time.hour) {
        in 5..10 -> MealType.BREAKFAST
        in 11..15 -> MealType.LUNCH
        in 16..21 -> MealType.DINNER
        else -> MealType.SNACK
    }

    fun at(timestamp: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        at(Instant.ofEpochMilli(timestamp).atZone(zone).toLocalTime())
}
