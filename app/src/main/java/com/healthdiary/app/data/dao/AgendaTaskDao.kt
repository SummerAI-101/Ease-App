package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.healthdiary.app.data.entity.AgendaTaskEntity
import com.healthdiary.app.data.entity.MedicineEntity
import com.healthdiary.app.data.entity.MedicineLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AgendaTaskDao {
    @Query("SELECT * FROM agenda_task ORDER BY enabled DESC, timeHhmm, title")
    fun observeTasks(): Flow<List<AgendaTaskEntity>>

    @Query("SELECT * FROM agenda_task WHERE weekly = 1 AND startDate <= :end")
    suspend fun weeklyTasksStartingThrough(end: String): List<AgendaTaskEntity>

    @Query("SELECT * FROM agenda_task WHERE id = :id")
    suspend fun task(id: String): AgendaTaskEntity?

    @Insert
    suspend fun insertTasks(tasks: List<AgendaTaskEntity>)

    @Query("UPDATE agenda_task SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: String, enabled: Boolean)

    @Query("DELETE FROM agenda_task WHERE id = :id")
    suspend fun deleteTask(id: String)

    @Query("SELECT * FROM agenda_task WHERE medicineId = :id")
    suspend fun medicineTasks(id: String): List<AgendaTaskEntity>

    @Query("SELECT * FROM medicine ORDER BY name, strength")
    fun observeMedicines(): Flow<List<MedicineEntity>>

    @Query("SELECT * FROM medicine WHERE id = :id")
    suspend fun medicine(id: String): MedicineEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveMedicine(medicine: MedicineEntity)

    @Query("UPDATE agenda_task SET title = :title, note = :note WHERE medicineId = :id")
    suspend fun updateMedicineTasks(id: String, title: String, note: String)

    @Query("DELETE FROM medicine WHERE id = :id")
    suspend fun deleteMedicine(id: String)

    @Query("SELECT * FROM medicine_log ORDER BY date DESC, timeHhmm DESC, id")
    fun observeMedicineLogs(): Flow<List<MedicineLogEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMedicineLog(log: MedicineLogEntity)

    @Query("DELETE FROM medicine_log WHERE id = :id")
    suspend fun deleteMedicineLog(id: String)

    @Query("DELETE FROM medicine_log")
    suspend fun clearLogs()

    @Query("DELETE FROM agenda_task")
    suspend fun clearTasks()

    @Query("DELETE FROM medicine")
    suspend fun clearMedicines()
}
