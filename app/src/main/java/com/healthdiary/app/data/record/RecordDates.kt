package com.healthdiary.app.data.record

import java.time.LocalDate

/** Dates must be grounded in the user's words rather than an invented model field. */
object RecordDates {
    fun mentionedDates(question: String, today: LocalDate = LocalDate.now()): List<String> =
        tokens.findAll(question).mapNotNull { parse(it.value, today)?.toString() }.distinct().take(14).toList()
    private val tokens = Regex("(?:\\d{4}[-年/]\\d{1,2}[-月/]\\d{1,2}日?|\\d{1,2}月\\d{1,2}日?|大前天|前天|昨天|昨日|昨晚|今天|今日|今早|今晚|大后天|后天|明天|明早|明晚)")
    private fun parse(text: String, today: LocalDate): LocalDate? = runCatching {
        when (text) {
            "大前天" -> today.minusDays(3)
            "前天" -> today.minusDays(2)
            "昨天", "昨日", "昨晚" -> today.minusDays(1)
            "今天", "今日", "今早", "今晚" -> today
            "明天", "明早", "明晚" -> today.plusDays(1)
            "后天" -> today.plusDays(2)
            "大后天" -> today.plusDays(3)
            else -> {
                val n = Regex("\\d+").findAll(text).map { it.value.toInt() }.toList()
                if (n.size == 3) LocalDate.of(n[0], n[1], n[2]) else LocalDate.of(today.year, n[0], n[1])
            }
        }
    }.getOrNull()

    fun resolve(question: String, drafts: List<RecordDraft>, today: LocalDate = LocalDate.now()): List<RecordDraft> {
        val mentions = tokens.findAll(question).map { parse(it.value, today)?.toString() }.toList()
        val dates = mentions.filterNotNull().distinct()
        val vague = Regex("上周|上星期|上个月|上月|去年|上次|那天|几天前|(?:星期|礼拜|周)[一二三四五六日天]").containsMatchIn(question)
        return drafts.map { d ->
            val date = when {
                mentions.any { it == null } -> ""
                dates.size == 1 -> dates.single()
                dates.size > 1 -> d.date.takeIf { it in dates }.orEmpty()
                vague -> ""
                else -> today.toString()
            }
            d.copy(date = date, dateResolved = true)
        }
    }
}
