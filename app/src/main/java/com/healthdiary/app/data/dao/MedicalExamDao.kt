package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.healthdiary.app.data.entity.MedicalExamRecordEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MedicalExamDao {
    @Query("SELECT * FROM medical_exam_record ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<MedicalExamRecordEntity>>

    @Query("SELECT * FROM medical_exam_record ORDER BY date DESC, id DESC")
    suspend fun getAll(): List<MedicalExamRecordEntity>

    @Query("SELECT * FROM medical_exam_record WHERE id = :id LIMIT 1")
    suspend fun byId(id: Long): MedicalExamRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: MedicalExamRecordEntity): Long

    @Update
    suspend fun update(record: MedicalExamRecordEntity)

    @Delete
    suspend fun delete(record: MedicalExamRecordEntity)

    @Query("DELETE FROM medical_exam_record")
    suspend fun clearAll()
}
