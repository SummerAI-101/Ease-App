package com.healthdiary.app.util

import android.database.Cursor
import androidx.room.withTransaction
import com.healthdiary.app.data.AppDatabase
import org.json.JSONArray
import org.json.JSONObject

/** Tables omitted by older backups. Names and columns always come from this app, never from JSON. */
private val supplementalTables = listOf("study_plan", "study_record", "study_timer", "study_reminder",
    "agenda_reminder", "food_override", "agenda_task", "medicine", "medicine_log")

internal suspend fun exportSupplementalBackup(db: AppDatabase): JSONObject = db.withTransaction {
    JSONObject().put("version", 1).also { backup ->
        for (table in supplementalTables) {
            val rows = JSONArray()
            db.query("SELECT * FROM `$table`", null).use { cursor ->
                while (cursor.moveToNext()) {
                    val row = JSONObject()
                    for (i in 0 until cursor.columnCount) {
                        val value: Any = when (cursor.getType(i)) {
                            Cursor.FIELD_TYPE_NULL -> JSONObject.NULL
                            Cursor.FIELD_TYPE_INTEGER -> cursor.getLong(i)
                            Cursor.FIELD_TYPE_FLOAT -> cursor.getDouble(i)
                            else -> cursor.getString(i)
                        }
                        row.put(cursor.getColumnName(i), value)
                    }
                    if (table == "study_timer" && row.optInt("paused") == 0 && row.optLong("resumedAt") > 0 && row.optInt("saved") == 0) {
                        // Freeze the backup's timer; time spent transferring a backup is not study.
                        row.put("accumulatedMs", row.getLong("accumulatedMs") + (System.currentTimeMillis() - row.getLong("resumedAt")).coerceAtLeast(0))
                        row.put("paused", 1).put("resumedAt", 0)
                    }
                    rows.put(row)
                }
            }
            backup.put(table, rows)
        }
    }
}

internal suspend fun restoreSupplementalBackup(db: AppDatabase, backup: JSONObject?): Int = db.withTransaction {
    if (backup == null) {
        // Old backups have no study section: preserve existing study data. Agenda rows,
        // however, were replaced by the importer, so their old reminder keys are invalid.
        db.agendaReminderDao().clearWithoutRecurringTasks()
        return@withTransaction 0
    }
    require(backup.getInt("version") == 1) { "学习备份版本不受支持" }
    val includedTables = supplementalTables.filter { backup.has(it) }
    val rows = includedTables.associateWith { table ->
        val columns = db.query("SELECT * FROM `$table` LIMIT 0", null).use { it.columnNames.toList() }
        val array = backup.getJSONArray(table)
        columns to (0 until array.length()).map { index ->
            val row = array.getJSONObject(index)
            require(row.keys().asSequence().toSet() == columns.toSet()) { "学习备份字段不完整" }
            columns.map { column ->
                row.get(column).let { value ->
                    require(value === JSONObject.NULL || value is String || value is Number) { "学习备份字段格式不正确" }
                    if (value === JSONObject.NULL) null else value
                }
            }.toTypedArray()
        }
    }
    val hasRecurringTasks = "agenda_task" in includedTables
    for (table in includedTables.asReversed()) {
        if (table == "agenda_reminder" && !hasRecurringTasks) db.agendaReminderDao().clearWithoutRecurringTasks()
        else db.openHelper.writableDatabase.execSQL("DELETE FROM `$table`")
    }
    rows.forEach { (table, data) ->
        val (columns, values) = data
        val sql = "INSERT INTO `$table` (${columns.joinToString { "`$it`" }}) VALUES (${columns.joinToString { "?" }})"
        values.forEach { db.openHelper.writableDatabase.execSQL(sql, it) }
    }
    rows.values.sumOf { it.second.size }
}
