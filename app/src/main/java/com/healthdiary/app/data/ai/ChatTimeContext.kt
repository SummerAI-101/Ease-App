package com.healthdiary.app.data.ai

import com.healthdiary.app.data.entity.ChatMessageEntity
import java.time.Instant
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.format.DateTimeFormatter

/** 时间关系由程序标注；助手旧回答不能成为用户事实。 */
object ChatTimeContext {
    private val stamp = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    private val pause = Duration.ofMinutes(30)
    private val references = Regex("(?:(?:上上|下下|上|下|本|这)?(?:星期|礼拜|周)[一二三四五六日天]|大前天|前天|昨天|昨日|昨晚|今天|今日|今早|今晚|明天|明早|明晚|后天|大后天)")
    private val corrections = Regex("取消|改期|改到|改成|推迟|提前|不去了|不用提醒|不提醒|不是|说错|不对")

    fun weekday(date: LocalDate): String = "星期" + "一二三四五六日"[date.dayOfWeek.value - 1]

    fun periodOf(hour: Int): String = when (hour) {
        in 0..4 -> "凌晨"
        in 5..10 -> "早上"
        in 11..13 -> "中午"
        in 14..17 -> "下午"
        in 18..21 -> "晚上"
        else -> "深夜"
    }

    fun isProactiveCare(message: ChatMessageEntity): Boolean =
        !message.isUser && message.uid.startsWith("context-")

    fun formatGap(before: java.time.ZonedDateTime, now: java.time.ZonedDateTime): String {
        val minutes = Duration.between(before, now).toMinutes().coerceAtLeast(0L)
        return when {
            minutes < 1 -> "不到一分钟"
            minutes < 60 -> "${minutes}分钟"
            minutes < 1440 -> "${minutes / 60}小时${minutes % 60}分钟"
            else -> "${minutes / 1440}天${minutes % 1440 / 60}小时"
        }
    }

    /** Prefix each historical turn with its send clock and proactive-care marker when timestamped. */
    fun turnTag(message: ChatMessageEntity, zone: ZoneId): String {
        val proactive = isProactiveCare(message)
        if (message.createdAt <= 0L) return if (proactive) "[小易主动关心] " else ""
        val time = Instant.ofEpochMilli(message.createdAt).atZone(zone).format(stamp)
        return if (proactive) "[$time · 小易主动关心] " else "[$time] "
    }

    /** Live clock anchor placed directly on the latest user turn so small/long-context models never reuse stale times. */
    fun liveClockPrefix(now: LocalDateTime, zone: ZoneId, recent: List<ChatMessageEntity>): String {
        val nowZoned = now.atZone(zone)
        val sentAt = nowZoned.toInstant().toEpochMilli()
        val previous = recent.lastOrNull { it.createdAt > 0 && it.createdAt <= sentAt }
        val parts = buildList {
            add("当前真实时间：${now.format(stamp)} ${weekday(now.toLocalDate())} ${periodOf(now.hour)}")
            if (previous != null) {
                val before = Instant.ofEpochMilli(previous.createdAt).atZone(zone)
                val gap = formatGap(before, nowZoned)
                val who = when {
                    previous.isUser -> "用户上一条"
                    isProactiveCare(previous) -> "小易主动关心"
                    else -> "小易上一条"
                }
                val crossDay = if (before.toLocalDate() != now.toLocalDate()) "，已跨日" else ""
                add("距${who}（${before.format(stamp)}）已过去${gap}$crossDay")
            }
        }
        return "[${parts.joinToString("；")}｜回答时间以此为准，回复正文不要带方括号时间戳]"
    }

    /** Interpret relative words at their original send date, never at the latest request date. */
    fun references(text: String, sentDay: LocalDate, currentDay: LocalDate): String =
        references.findAll(text).map { match ->
            val word = match.value
            val relative = when (word) {
                "大前天" -> -3L
                "前天" -> -2L
                "昨天", "昨日", "昨晚" -> -1L
                "今天", "今日", "今早", "今晚" -> 0L
                "明天", "明早", "明晚" -> 1L
                "后天" -> 2L
                "大后天" -> 3L
                else -> null
            }
            val target = if (relative != null) sentDay.plusDays(relative) else {
                val day = "一二三四五六日天".indexOf(word.last()).let { if (it == 7) 7 else it + 1 }
                val monday = sentDay.minusDays((sentDay.dayOfWeek.value - 1).toLong())
                val shift = when {
                    word.startsWith("上上") -> -2L
                    word.startsWith("下下") -> 2L
                    word.startsWith("上") -> -1L
                    word.startsWith("下") -> 1L
                    else -> 0L
                }
                monday.plusWeeks(shift).plusDays((day - 1).toLong())
            }
            val bareWeekday = relative == null && (word.startsWith("星期") || word.startsWith("周") || word.startsWith("礼拜"))
            val delta = ChronoUnit.DAYS.between(currentDay, target)
            val relation = when {
                delta == 0L -> "与本轮同一天"
                delta > 0 -> "距本轮还有${delta}天，不是今天"
                else -> "在本轮之前${-delta}天，完成情况未知"
            }
            "「$word」→$target ${weekday(target)}（$relation${if (bareWeekday) "；按发言当周标注，若原话指向其他周或有歧义需确认，不能自行滚动到下一周" else ""}）"
        }.distinct().take(12).joinToString("；")

    fun requestClock(now: LocalDateTime, zone: ZoneId): String {
        val day = now.toLocalDate()
        val solarTerm = SolarTerms.on(day)?.let { "今天的节气是${it.name}。" }.orEmpty()
        return "【本轮时间基准，仅供内部核对，不主动播报】${now.format(stamp)} ${weekday(day)}，时区 $zone。今天=$day；明天=${day.plusDays(1)}；昨天=${day.minusDays(1)}。历史里的相对日期按各自发言日期解释。$solarTerm"
    }

    internal fun timelineLabel(message: ChatMessageEntity, previousAt: Long?, zone: ZoneId): String? {
        if (message.createdAt <= 0) return null
        val at = Instant.ofEpochMilli(message.createdAt).atZone(zone)
        val previous = previousAt?.takeIf { it > 0 }?.let { Instant.ofEpochMilli(it).atZone(zone) }
        val proactive = isProactiveCare(message)
        return if (proactive || previous == null || previous.toLocalDate() != at.toLocalDate() || Duration.between(previous, at) >= pause)
            at.format(stamp) else null
    }

    fun continuity(recent: List<ChatMessageEntity>, sentAt: Long, zone: ZoneId): String {
        val previous = recent.lastOrNull { it.createdAt > 0 && it.createdAt <= sentAt } ?: return ""
        val before = Instant.ofEpochMilli(previous.createdAt).atZone(zone)
        val now = Instant.ofEpochMilli(sentAt).atZone(zone)
        val elapsed = Duration.between(before, now)
        val gap = formatGap(before, now)
        val fromCare = isProactiveCare(previous)
        val author = when {
            previous.isUser -> "用户"
            fromCare -> "小易的主动关心"
            else -> "小易"
        }
        val recentCare = recent.filter { isProactiveCare(it) && it.createdAt > 0 && it.createdAt <= sentAt }.takeLast(3)
        return buildString {
            appendLine("【发言间隔与时间推移，仅用于理解上下文】上一条来自${author}，发于${before.format(stamp)}，到本轮实际间隔${gap}。")
            if (before.toLocalDate() != now.toLocalDate()) {
                appendLine("已经跨日。旧消息中的今天、今晚、明天属于发出时的日期。本轮的相对日期用本轮时间基准。")
            }
            if (elapsed >= pause) {
                appendLine("这是隔一段时间后的回复。时间已经往前走了，旧消息里的饭点、课程、打球、症状、计划或状态未必仍然适用。对方开启新话题就跟着转，不重复先前的关心，也不默认对方仍在做数小时前的事。")
            }
            if (fromCare) {
                appendLine("上一条是小易主动发出的关心话语，原文：「${previous.text.take(120)}」。用户说「好」「嗯」「吃了」「刚忙完」等大概率是在回应这条关心，必须先接住这条关心话语的语境，不要越过它去接更早之前的话题；不能从旧消息推定哪一餐、何时吃的或对方仍在原来的情境。")
            }
            if (recentCare.isNotEmpty()) {
                appendLine("【小易近期主动发过的关心话语（你发过的，对话中应知道）】")
                recentCare.forEach { care ->
                    val atStr = Instant.ofEpochMilli(care.createdAt).atZone(zone).format(stamp)
                    appendLine("- [$atStr] ${care.text.take(160)}")
                }
            }
        }.trimEnd()
    }

    fun history(recent: List<ChatMessageEntity>, todayUsers: List<ChatMessageEntity>, zone: ZoneId,
                now: LocalDateTime = LocalDateTime.now(zone), earlierUsers: List<ChatMessageEntity> = emptyList(),
                includeTranscript: Boolean = true): String = buildString {
        fun line(m: ChatMessageEntity): String {
            val time = if (m.createdAt > 0) Instant.ofEpochMilli(m.createdAt).atZone(zone).format(stamp) else "时间未知"
            val dates = if (m.isUser && m.createdAt > 0) references(m.text.take(600), Instant.ofEpochMilli(m.createdAt).atZone(zone).toLocalDate(), now.toLocalDate()) else ""
            val box = com.healthdiary.app.data.record.DraftBox.decode(m.draftJson)
            val receipt = if (m.isUser || box.items.isEmpty()) "" else "\n  记录卡状态：" + box.items.take(8).joinToString("；") {
                "${it.title}：" + when {
                    it.saved -> "有保存回执（是否仍存在及最新内容以当前数据库为准）"
                    box.status == com.healthdiary.app.data.record.DraftStatus.CANCELLED -> "已取消，不是待新增记录"
                    else -> "尚未确认保存，不能当作已经入库"
                }
            }
            val roleLabel = when {
                m.isUser -> "用户原话"
                isProactiveCare(m) -> "小易主动关心"
                else -> "小易旧回复（不是用户事实，也不是提醒已设置的凭据）"
            }
            return "[$time] ${roleLabel}：${m.text.take(if (m.isUser) 600 else 350)}" +
                (if (dates.isBlank()) "" else "\n  日期标注（仅解释原话，不代表已建立行程）：$dates") + receipt
        }
        val recentIds = recent.map { it.uid.ifBlank { "id:${it.id}" } }.toSet()
        val today = if (includeTranscript) todayUsers else todayUsers.filter { it.uid.ifBlank { "id:${it.id}" } !in recentIds }
        val included = (recent + todayUsers).map { it.uid.ifBlank { "id:${it.id}" } }.toSet()
        val earlier = earlierUsers.filter { it.isUser && it.createdAt > 0 && (references.containsMatchIn(it.text) || corrections.containsMatchIn(it.text)) && it.uid.ifBlank { "id:${it.id}" } !in included }
        if (earlier.isNotEmpty()) {
            appendLine("【近期用户日期原话：仅作背景，后续取消、更正优先；未确认的计划不能当已生效提醒】")
            earlier.sortedWith(compareBy<ChatMessageEntity> { it.createdAt }.thenBy { it.id }).takeLast(16).forEach { appendLine(line(it)) }
        }
        if (today.isNotEmpty()) {
            appendLine("【当天用户原话备忘：发言时间不是事件发生时间，后面的更正优先】")
            today.takeLast(40).forEach { appendLine(line(it)) }
        }
        val annotated = if (includeTranscript) recent else recent.filter {
            (it.isUser && references.containsMatchIn(it.text)) || it.draftJson.isNotBlank() || isProactiveCare(it)
        }
        if (annotated.isNotEmpty()) {
            appendLine("【最近对话：小易旧回复可能有误，不能当作用户说过的事实】")
            annotated.takeLast(24).forEach { appendLine(line(it)) }
        }
    }

    fun agendaStatus(date: String, time: String, done: Boolean, now: LocalDateTime): String {
        if (done) return "已完成，不再当作待办"
        val day = runCatching { LocalDate.parse(date) }.getOrNull() ?: return "日期未确定，不能当作今天安排"
        val at = runCatching { java.time.LocalTime.parse(time) }.getOrNull()
        return when {
            day < now.toLocalDate() -> "过去日期，完成情况未确认"
            day > now.toLocalDate() -> "未来日期的安排"
            at == null -> "时间未确定"
            at < now.toLocalTime() -> "安排时间已过，完成情况未确认；不能挪到下午或未来"
            else -> "尚未到安排时间，是否变更以用户最新说明为准"
        }
    }
}
