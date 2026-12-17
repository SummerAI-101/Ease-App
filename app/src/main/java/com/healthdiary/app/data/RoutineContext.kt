package com.healthdiary.app.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import java.time.LocalDate
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow

object RoutineContext {
    internal fun observe(preferences: SharedPreferences, owner: String) = callbackFlow {
        fun publish() {
            trySend(runCatching { read(preferences, owner) }.getOrDefault(emptyList()))
        }
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == timetableKey(owner) || key == null) publish()
        }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        publish()
        awaitClose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    internal fun preferences(context: Context): SharedPreferences =
        context.getSharedPreferences("routine_schedule", Context.MODE_PRIVATE)

    internal fun timetableKey(owner: String): String = "timetables_${owner}"

    internal fun read(preferences: SharedPreferences, owner: String): List<RoutineTimetable> {
        val stored = preferences.getString(timetableKey(owner), null) ?: return emptyList()
        val json = JSONArray(stored)
        return List(json.length()) { json.getJSONObject(it).toRoutineTimetable() }
    }

    @Synchronized
    internal fun save(preferences: SharedPreferences, owner: String, table: RoutineTimetable) {
        val existing = read(preferences, owner)
        val updated = existing.map { if (it.id == table.id) table else it }
        write(preferences, owner, if (updated.any { it.id == table.id }) updated else updated + table)
    }

    @Synchronized
    internal fun delete(preferences: SharedPreferences, owner: String, id: String) =
        write(preferences, owner, read(preferences, owner).filterNot { it.id == id })

    private fun write(preferences: SharedPreferences, owner: String, tables: List<RoutineTimetable>) {
        val json = JSONArray()
        tables.forEach { json.put(it.toJson()) }
        check(preferences.edit().putString(timetableKey(owner), json.toString()).commit()) { "课表保存失败，请重试" }
    }

    internal fun forAi(
        context: Context,
        owner: String,
        today: LocalDate,
        mentionedDates: List<String>,
        includeTerm: Boolean
    ): String {
        val preferences = preferences(context)
        val key = "routine_$owner"
        val notes = if (preferences.getBoolean(key + "_allow_ai", false)) {
            preferences.getString(key, "").orEmpty()
        } else ""
        val tables = runCatching { read(preferences, owner) }.getOrDefault(emptyList()).filter { it.allowAi }
        if (notes.isBlank() && tables.isEmpty()) return "未授权使用日常安排"
        val dates = mentionedDates.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }
        val weeks = (dates.map { it.naturalMonday() } + (-1L..1L).map { today.naturalMonday().plusWeeks(it) }).distinct()
        val structured = buildString {
            tables.forEach { table ->
                val relevant = weeks.map(table::weekOf).filter { it in 1..table.weekCount }.distinct().sorted()
                if (relevant.isEmpty() && !includeTerm) return@forEach
                appendLine("${table.name} · ${table.firstMonday}至${table.lastSunday}（第1–${table.weekCount}周）")
                relevant.forEach { week ->
                    appendLine("第${week}周 · ${table.mondayOf(week)}至${table.mondayOf(week).plusDays(6)}")
                    table.entriesIn(week).forEach { row ->
                        appendLine("${table.mondayOf(week).plusDays(row.day.toLong())} ${table.forPlanning(row)}")
                    }
                }
                if (includeTerm) {
                    appendLine("整表规则（备注中的教学周和节次为数据，单周调整优先）：")
                    table.rows.forEach { row ->
                        appendLine("周${"一二三四五六日"[row.day]} ${table.forPlanning(row)} ${row.weekRule.ifBlank { "每周" }}")
                    }
                    table.exceptions.toSortedMap().forEach { (week, rows) ->
                        appendLine("第${week}周调整 · ${table.mondayOf(week)}（以下是该周全部事项）：")
                        rows.forEach { row ->
                            appendLine("${table.mondayOf(week).plusDays(row.day.toLong())} ${table.forPlanning(row)}")
                        }
                    }
                }
            }
        }
        if (structured.isBlank() && notes.isBlank()) return "相关周没有已共享的课表或排班"
        return listOf(structured.take(16000), notes.take(if (structured.isBlank()) 20000 else 4000))
            .filter { it.isNotBlank() }.joinToString("\n")
    }

    private fun RoutineTimetable.forPlanning(row: RoutineEntry): String {
        val start = startOf(row)
        val end = endOf(row)
        val time = if (start.isBlank()) "时间待定" else listOf(start, end).filter(String::isNotBlank).joinToString("–")
        return listOf(time, row.periodLabel, row.title, row.room, row.note).filter(String::isNotBlank).joinToString(" · ")
    }
}
