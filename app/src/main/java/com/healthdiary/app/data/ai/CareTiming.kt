package com.healthdiary.app.data.ai

import java.time.LocalDate
import java.security.MessageDigest
import java.nio.ByteBuffer
import java.util.Random

/** Spread the chosen number of greetings across daytime; reopening does not reroll them. */
object CareTiming {
    fun minutes(seed: String, owner: String, day: LocalDate, dailyCount: Int = 3): List<Int> {
        val bytes = MessageDigest.getInstance("SHA-256").digest("$seed|$owner|$day".toByteArray(Charsets.UTF_8))
        val random = Random(ByteBuffer.wrap(bytes).long)
        val count = dailyCount.coerceIn(1, 8)
        if (count == 1) return listOf(570 + random.nextInt(301)) // 09:30–14:30
        val gap = 660 / (count - 1)
        val jitter = minOf(30, (gap - minimumGapMinutes(count)) / 2)
        return (0 until count).map { index ->
            (570 + index * gap + random.nextInt(jitter * 2 + 1) - jitter).coerceIn(570, 1230)
        }
    }

    fun minimumGapMinutes(dailyCount: Int): Int = when (dailyCount.coerceIn(1, 8)) {
        in 1..3 -> 180
        in 4..5 -> 120
        else -> 60
    }
}
