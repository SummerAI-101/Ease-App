package com.healthdiary.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.healthdiary.app.data.sync.newSyncId
import com.healthdiary.app.util.AgendaSeed
import java.time.LocalDate

@Entity(tableName = "agenda_task")
data class AgendaTaskEntity(
    @PrimaryKey val id: String = newSyncId(),
    val startDate: String,
    val title: String,
    val timeHhmm: String,
    val note: String,
    val type: String,
    val weekly: Boolean,
    val enabled: Boolean = true,
    val medicineId: String? = null
) {
    val refKey: String get() = "$PREFIX$id"

    fun seed(date: String): AgendaSeed? {
        if (!enabled || date < startDate) return null
        if (weekly && LocalDate.parse(date).dayOfWeek != LocalDate.parse(startDate).dayOfWeek) return null
        return AgendaSeed(date, type, timeHhmm, title, note, refKey)
    }

    companion object {
        const val PREFIX = "task:"
    }
}

@Entity(tableName = "medicine")
data class MedicineEntity(
    @PrimaryKey val id: String = newSyncId(),
    val name: String,
    val category: String,
    val strength: String,
    val instructions: String
)

@Entity(tableName = "medicine_log")
data class MedicineLogEntity(
    @PrimaryKey val id: String = newSyncId(),
    val medicineId: String,
    val name: String,
    val strength: String,
    val amount: String,
    val date: String,
    val timeHhmm: String,
    val taskRef: String? = null
)
