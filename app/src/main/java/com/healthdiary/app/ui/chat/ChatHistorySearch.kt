package com.healthdiary.app.ui.chat

import com.healthdiary.app.data.entity.ChatMessageEntity
import java.time.Instant
import java.time.LocalDate
import java.time.MonthDay
import java.time.YearMonth
import java.time.ZoneId

/** Search message text and the actual local sending date; spaces combine conditions. */
internal fun searchChatHistory(
    messages: List<ChatMessageEntity>, query: String,
    today: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()
): List<ChatMessageEntity> {
    val terms = query.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    if (terms.isEmpty()) return emptyList()
    val conditions = terms.map { term ->
        val dateTest = dateCondition(term, today);
        { message: ChatMessageEntity ->
            message.text.contains(term, ignoreCase = true) ||
                (message.createdAt > 0 && dateTest != null &&
                    dateTest(Instant.ofEpochMilli(message.createdAt).atZone(zone).toLocalDate()))
        }
    }
    return messages.asReversed().filter { message -> conditions.all { it(message) } }
}

private fun dateCondition(term: String, today: LocalDate): ((LocalDate) -> Boolean)? {
    val relative = when (term.lowercase(java.util.Locale.ROOT)) {
        "今天", "today" -> today
        "昨天", "yesterday" -> today.minusDays(1)
        "前天" -> today.minusDays(2)
        else -> null
    }
    if (relative != null) return { it == relative }
    return runCatching {
        val full = Regex("^(\\d{4})[-/.年](\\d{1,2})[-/.月](\\d{1,2})日?$").matchEntire(term)
        val monthDay = Regex("^(\\d{1,2})[-/.月](\\d{1,2})日?$").matchEntire(term)
        val yearMonth = Regex("^(\\d{4})[-/.年](\\d{1,2})月?$").matchEntire(term)
        val month = Regex("^(\\d{1,2})月$").matchEntire(term)
        when {
            full != null -> {
                val day = LocalDate.of(full.groupValues[1].toInt(), full.groupValues[2].toInt(), full.groupValues[3].toInt());
                { candidate: LocalDate -> candidate == day }
            }
            yearMonth != null -> {
                val ym = YearMonth.of(yearMonth.groupValues[1].toInt(), yearMonth.groupValues[2].toInt());
                { candidate: LocalDate -> YearMonth.from(candidate) == ym }
            }
            monthDay != null -> {
                val day = MonthDay.of(monthDay.groupValues[1].toInt(), monthDay.groupValues[2].toInt());
                { candidate: LocalDate -> MonthDay.from(candidate) == day }
            }
            month != null -> {
                val number = month.groupValues[1].toInt().also { require(it in 1..12) };
                { candidate: LocalDate -> candidate.monthValue == number }
            }
            else -> null
        }
    }.getOrNull()
}
