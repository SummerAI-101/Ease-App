package com.healthdiary.app.data

import com.healthdiary.app.util.AgendaKind
import com.healthdiary.app.util.AgendaPlan
import com.healthdiary.app.data.entity.AgendaItemEntity
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID

internal const val MAX_ROUTINE_WEEKS = 53
internal const val MAX_ROUTINE_ROWS = 100
internal const val MAX_ROUTINE_PERIODS = 30

internal data class RoutinePeriodTime(val start: String, val end: String)

internal data class RoutineEntry(
    val day: Int,
    val time: String,
    val title: String,
    val note: String,
    val period: Int = 0,
    val kind: AgendaKind = AgendaKind.LIFE,
    val weeks: String? = null,
    val lastPeriod: Int = period,
    val room: String = "",
    val color: Int? = null
) {
    val periodLabel: String get() = when {
        period <= 0 -> ""
        lastPeriod <= period -> "第 $period 节"
        else -> "第 $period–$lastPeriod 节"
    }
    val weekRule: String get() = weeks ?: weekRules.findAll(note).joinToString("、") { it.value }
    val teachingWeeks: Set<Int> get() = if (kind == AgendaKind.STUDY) parseTeachingWeeks(weekRule) else emptySet()
    fun occursIn(week: Int): Boolean = kind != AgendaKind.STUDY || weekRule.isBlank() || week in teachingWeeks
}

internal fun List<RoutineEntry>.mergeAdjacentCourses(): List<RoutineEntry> {
    val timed = filter { it.kind == AgendaKind.STUDY && it.period > 0 }
    val others = filterNot { it.kind == AgendaKind.STUDY && it.period > 0 }
    val courseGroups = timed.groupBy { row ->
        Triple(row.day, row.title.filterNot(Char::isWhitespace).lowercase(), row.teachingWeeks)
    }
    val combined = (courseGroups.values.flatMap { courses ->
        val merged = mutableListOf<RoutineEntry>()
        for (course in courses.sortedWith(compareBy({ it.period }, { -it.lastPeriod }))) {
            fun compatible(a: String, b: String) = a.isBlank() || b.isBlank() || a.trim() == b.trim()
            val index = merged.indexOfLast { previous ->
                course.period <= previous.lastPeriod + 1 &&
                    compatible(previous.room, course.room) && compatible(previous.note, course.note) &&
                    compatible(previous.time, course.time) &&
                    (previous.color == null || course.color == null || previous.color == course.color) &&
                    (course.teachingWeeks.isNotEmpty() || previous.weekRule == course.weekRule)
            }
            if (index < 0) merged += course else {
                val previous = merged[index]
                merged[index] = previous.copy(lastPeriod = maxOf(previous.lastPeriod, course.lastPeriod),
                    room = previous.room.ifBlank { course.room }, note = previous.note.ifBlank { course.note },
                    time = previous.time.ifBlank { course.time.takeIf { course.period == previous.period }.orEmpty() },
                    color = previous.color ?: course.color)
            }
        }
        merged
    } + others).distinct()
    return if (combined.size == size) this else combined
        .sortedWith(compareBy({ it.day }, { if (it.period > 0) it.period else Int.MAX_VALUE }, { it.time }))
}

private const val WEEK_RANGE = """(\d{1,2})(?:\s*[-–—至~～－]\s*(\d{1,2}))?"""
private const val WEEK_PARITY = """\s*[（(]([单双])周?[）)]"""
private const val WEEK_SPAN = "$WEEK_RANGE(?:$WEEK_PARITY)?"
private val weekSpan = Regex("""第?\s*$WEEK_SPAN\s*周?(?:$WEEK_PARITY)?""")
private val weekRules = Regex(
    """(?<!\d)第?(?:$WEEK_SPAN(?:\s*[,，、]\s*$WEEK_SPAN)*\s*周(?:$WEEK_PARITY)?|$WEEK_RANGE$WEEK_PARITY)"""
)

private fun parseTeachingWeeks(value: String): Set<Int> = buildSet {
    val spans = value.trim().removeSurrounding("(", ")").removeSurrounding("（", "）")
        .takeIf { weekSpan.matches(it.split(',', '，', '、').first().trim()) }
        ?: value.trim()
    for (part in spans.split(',', '，', '、')) {
        val span = weekSpan.matchEntire(part.trim()) ?: return emptySet()
        val first = span.groupValues[1].toInt()
        val last = span.groupValues[2].toIntOrNull() ?: first
        if (first !in 1..MAX_ROUTINE_WEEKS || last !in first..MAX_ROUTINE_WEEKS) return emptySet()
        val parity = span.groupValues[3].ifEmpty { span.groupValues[4] }
        addAll((first..last).filter { week ->
            when (parity) {
                "单" -> week % 2 == 1
                "双" -> week % 2 == 0
                else -> true
            }
        })
    }
}

internal fun LocalDate.naturalMonday(): LocalDate = minusDays(dayOfWeek.value - 1L)

internal fun routineTime(value: String): String? {
    val parts = value.trim().replace('：', ':').split(':')
    if (parts.size != 2 || parts[0].length !in 1..2 || parts[1].length != 2 ||
        parts.any { part -> part.any { it !in '0'..'9' } }) return null
    val time = parts[0].padStart(2, '0') + ":" + parts[1]
    return time.takeIf { AgendaPlan.minutesOf(it) != null }
}

internal data class RoutineTimetable(
    val name: String,
    val firstMonday: LocalDate,
    val weekCount: Int,
    val rows: List<RoutineEntry>,
    val allowAi: Boolean = false,
    val id: String = UUID.randomUUID().toString(),
    val exceptions: Map<Int, List<RoutineEntry>> = emptyMap(),
    val periodTimes: List<RoutinePeriodTime> = emptyList()
) {
    val lastSunday: LocalDate get() = firstMonday.plusWeeks(weekCount.toLong()).minusDays(1)
    fun weekOf(date: LocalDate): Int = ChronoUnit.WEEKS.between(firstMonday, date.naturalMonday()).toInt() + 1
    fun mondayOf(week: Int): LocalDate = firstMonday.plusWeeks(week - 1L)
    fun startOf(row: RoutineEntry): String = if (row.kind == AgendaKind.STUDY) {
        periodTimes.getOrNull(row.period - 1)?.start ?: row.time
    } else row.time
    fun endOf(row: RoutineEntry): String = if (row.kind == AgendaKind.STUDY) {
        periodTimes.getOrNull(row.lastPeriod - 1)?.end.orEmpty()
            .takeIf { end -> startOf(row).let { it.isNotBlank() && end > it } }.orEmpty()
    } else shiftEnd(row)

    fun entriesIn(week: Int): List<RoutineEntry> {
        if (week !in 1..weekCount) return emptyList()
        return (exceptions[week] ?: rows.filter { it.occursIn(week) })
            .sortedWith(compareBy({ it.day }, { startOf(it).ifEmpty { "99:99" } }, { it.period }))
    }

    fun agendaEntriesIn(week: Int): List<AgendaItemEntity> = entriesIn(week).mapNotNull { agendaEntry(week, it) }

    fun agendaEntry(week: Int, row: RoutineEntry): AgendaItemEntity? {
        val start = routineTime(startOf(row)) ?: return null
        val end = endOf(row)
        val courseEnd = end.takeIf { row.kind == AgendaKind.STUDY && it.isNotBlank() }?.let { "下课 $it" }
        val note = listOfNotNull(row.room, row.note, courseEnd)
            .filter(String::isNotBlank).joinToString(" · ")
        return AgendaItemEntity(date = mondayOf(week).plusDays(row.day.toLong()).toString(),
            title = row.title, timeHhmm = start, note = note, type = row.kind.id,
            source = AgendaPlan.SOURCE_CUSTOM, refKey = AgendaPlan.ROUTINE_PREFIX + (routineTime(end) ?: start))
    }
}

private val shiftTimeRange = Regex("""(\d{1,2}[:：]\d{2})\s*[-–—~～至]\s*(\d{1,2}[:：]\d{2})""")
private val shiftEndTime = Regex("""(?:结束(?:时间)?|下班|至)\s*[:：]?\s*(\d{1,2}[:：]\d{2})""")

private fun shiftEnd(row: RoutineEntry): String {
    val explicit = shiftEndTime.find(row.note)?.groupValues?.get(1)?.let(::routineTime)
    val range = shiftTimeRange.find(row.note)?.destructured?.let { (from, to) ->
        routineTime(to).takeIf { routineTime(from) == routineTime(row.time) }
    }
    return (explicit ?: range ?: routineTime(row.note)).orEmpty()
}

internal fun RoutineTimetable.toJson(): JSONObject = JSONObject().put("id", id)
    .put("name", name).put("monday", firstMonday.toString()).put("count", weekCount)
    .put("allowAi", allowAi).put("rows", rows.toRoutineJson())
    .put("periodTimes", JSONArray().also { json ->
        periodTimes.forEach { json.put(JSONObject().put("start", it.start).put("end", it.end)) }
    })
    .put("exceptions", JSONObject().also { json ->
        exceptions.forEach { (week, rows) -> json.put(week.toString(), rows.toRoutineJson()) }
    })

private fun List<RoutineEntry>.toRoutineJson(): JSONArray = JSONArray().also { json ->
    forEach { entry ->
        json.put(JSONObject().put("day", entry.day).put("title", entry.title)
            .put("time", entry.time).put("note", entry.note).put("period", entry.period)
            .put("kind", entry.kind.id).put("weeks", entry.weeks ?: JSONObject.NULL)
            .put("lastPeriod", entry.lastPeriod).put("room", entry.room).put("color", entry.color ?: JSONObject.NULL))
    }
}

internal fun JSONObject.toRoutineTimetable(): RoutineTimetable {
    val overrides = optJSONObject("exceptions") ?: JSONObject()
    val times = optJSONArray("periodTimes") ?: JSONArray()
    return RoutineTimetable(getString("name"), LocalDate.parse(getString("monday")), getInt("count"),
        getJSONArray("rows").toRoutineRows().mergeAdjacentCourses(), optBoolean("allowAi"), getString("id"),
        overrides.keys().asSequence().associate { it.toInt() to overrides.getJSONArray(it).toRoutineRows().mergeAdjacentCourses() },
        List(times.length().coerceAtMost(MAX_ROUTINE_PERIODS)) { index ->
            val item = times.getJSONObject(index)
            RoutinePeriodTime(item.optString("start"), item.optString("end"))
        })
}

private fun JSONArray.toRoutineRows(): List<RoutineEntry> = List(length()) { index ->
    val row = getJSONObject(index)
    RoutineEntry(row.getInt("day"), row.optString("time"), row.getString("title"), row.optString("note"),
        row.optInt("period"), AgendaKind.of(row.optString("kind")),
        row.optString("weeks").takeUnless { row.isNull("weeks") }, row.optInt("lastPeriod", row.optInt("period")),
        row.optString("room"), row.optInt("color").takeUnless { row.isNull("color") })
}

/** The same date, start and title used when copying a timetable into the agenda. */
internal fun AgendaItemEntity.agendaSlot(): Triple<String, String, String> =
    Triple(date, timeHhmm, title.trim())
