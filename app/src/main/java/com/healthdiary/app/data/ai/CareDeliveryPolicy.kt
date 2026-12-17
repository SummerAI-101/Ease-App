package com.healthdiary.app.data.ai

import java.nio.ByteBuffer
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.Random

/** Daily greetings adapt to each day's situation without a fixed count cap when [UNLIMITED]. */
object CareDeliveryPolicy {
    /** Unlimited mode: greetings adapt dynamically to the day's records, rhythm, and interaction. */
    const val UNLIMITED = 0

    /**
     * Snapshot of today's situation used to pace spontaneous greetings naturally:
     * - [activitySignals]: today's logged records / interactions (more active day → livelier cadence)
     * - [unansweredStreak]: consecutive greetings sent today without a user reply yet (gently widens gap)
     * - [specialDay]: birthday, holiday, or solar term (slightly warmer cadence)
     */
    data class DailySituation(
        val activitySignals: Int = 0,
        val unansweredStreak: Int = 0,
        val specialDay: Boolean = false
    )

    fun allowed(
        enabled: Boolean,
        at: ZonedDateTime,
        lastDay: String?,
        lastMillis: Long,
        dailyLimit: Int = 1,
        sentCount: Int = 1,
        situation: DailySituation = DailySituation()
    ): Boolean {
        if (!enabled || at.hour !in 7..21) return false
        val sameDay = lastDay == at.toLocalDate().toString()
        if (dailyLimit > 0 && sameDay && sentCount >= dailyLimit) return false
        val minGapMin = if (dailyLimit <= 0) {
            adaptiveGapMinutes("", "", at.toLocalDate(), sentCount, situation, deterministicMin = true)
        } else {
            CareTiming.minimumGapMinutes(dailyLimit)
        }
        return lastMillis <= 0L || at.toInstant().toEpochMilli() - lastMillis >= minGapMin * 60_000L
    }

    fun dailyDue(
        seed: String,
        owner: String,
        at: ZonedDateTime,
        sentCount: Int = 0,
        dailyCount: Int = 3,
        lastMillis: Long = 0L,
        situation: DailySituation = DailySituation()
    ): Boolean {
        if (at.hour !in 7..21) return false
        if (dailyCount <= 0) {
            val day = at.toLocalDate()
            val firstMinute = firstMorningMinute(seed, owner, day)
            if (sentCount <= 0 || lastMillis <= 0L) {
                return at.hour * 60 + at.minute >= firstMinute
            }
            val gapMin = adaptiveGapMinutes(seed, owner, day, sentCount, situation)
            val nextEligible = Instant.ofEpochMilli(lastMillis).atZone(at.zone).plusMinutes(gapMin.toLong())
            return !at.isBefore(nextEligible)
        }
        return CareTiming.minutes(seed, owner, at.toLocalDate(), dailyCount).getOrNull(sentCount)?.let {
            at.hour * 60 + at.minute >= it
        } == true
    }

    /** Re-arm the next greeting using either adaptive unlimited pacing or an explicit legacy count. */
    fun nextAt(
        seed: String,
        owner: String,
        at: ZonedDateTime,
        lastDay: String?,
        lastMillis: Long,
        sentCount: Int,
        dailyCount: Int = 3,
        situation: DailySituation = DailySituation()
    ): ZonedDateTime {
        val day = at.toLocalDate()
        fun timeOn(date: LocalDate, minute: Int) = date.atTime(minute / 60, minute % 60).atZone(at.zone)
        if (dailyCount <= 0) {
            fun tomorrowMorning(): ZonedDateTime = day.plusDays(1).let {
                timeOn(it, firstMorningMinute(seed, owner, it))
            }
            if (at.hour >= 22) return tomorrowMorning()
            val count = if (lastDay == day.toString()) sentCount.coerceAtLeast(0) else 0
            val planned = if (count == 0 || lastMillis <= 0L) {
                timeOn(day, firstMorningMinute(seed, owner, day))
            } else {
                val gapMin = adaptiveGapMinutes(seed, owner, day, count, situation)
                Instant.ofEpochMilli(lastMillis).atZone(at.zone).plusMinutes(gapMin.toLong())
            }
            val next = maxOf(planned, at.plusMinutes(1))
            return if (next.toLocalDate() != day || next.hour >= 22) tomorrowMorning() else next
        }
        fun tomorrow(): ZonedDateTime = day.plusDays(1).let { timeOn(it, CareTiming.minutes(seed, owner, it, dailyCount).first()) }
        val count = if (lastDay == day.toString()) sentCount.coerceAtLeast(0) else 0
        val minute = CareTiming.minutes(seed, owner, day, dailyCount).getOrNull(count) ?: return tomorrow()
        if (at.hour >= 22) return tomorrow()
        val planned = timeOn(day, minute)
        val afterGap = if (lastMillis > 0L) Instant.ofEpochMilli(lastMillis).atZone(at.zone)
            .plusMinutes(CareTiming.minimumGapMinutes(dailyCount).toLong()) else planned
        val next = maxOf(planned, afterGap, at.plusMinutes(1))
        return if (next.toLocalDate() != day || next.hour >= 22) tomorrow() else next
    }

    /** First greeting of the day lands naturally between 08:30 and 10:45 (deterministic per day). */
    internal fun firstMorningMinute(seed: String, owner: String, day: LocalDate): Int {
        val bytes = MessageDigest.getInstance("SHA-256")
            .digest("morning|$seed|$owner|$day".toByteArray(Charsets.UTF_8))
        val random = Random(ByteBuffer.wrap(bytes).long)
        return 510 + random.nextInt(136) // 08:30..10:45
    }

    /**
     * Adaptive spacing in minutes based on today's situation:
     * - Active day (records/chat) or special day: 95..145 min
     * - Normal day: 135..195 min
     * - Quiet day with unanswered streak: gently relaxes up to 210..270 min so it feels warm, never pushy
     */
    internal fun adaptiveGapMinutes(
        seed: String,
        owner: String,
        day: LocalDate,
        sentCount: Int,
        situation: DailySituation,
        deterministicMin: Boolean = false
    ): Int {
        val (baseMin, spread) = when {
            situation.unansweredStreak >= 3 -> 210 to 60
            situation.unansweredStreak == 2 -> 170 to 50
            situation.activitySignals >= 3 || situation.specialDay -> 95 to 45
            situation.activitySignals >= 1 -> 115 to 50
            else -> 135 to 55
        }
        if (deterministicMin) return baseMin
        val bytes = MessageDigest.getInstance("SHA-256")
            .digest("gap|$seed|$owner|$day|$sentCount".toByteArray(Charsets.UTF_8))
        val random = Random(ByteBuffer.wrap(bytes).long)
        return baseMin + random.nextInt(spread + 1)
    }
}
