package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Update
import androidx.room.Insert
import androidx.room.Query
import com.healthdiary.app.data.entity.IntimacyRecordEntity
import kotlinx.coroutines.flow.Flow

/** 按日汇总的条数投影（日历上打点用） */
data class IntimacyDayCount(val date: String, val count: Int)

/** 保护措施占比投影：protection 0/1 → 各自条数 */
data class ProtectionShare(val protection: Int, val count: Int)

@Dao
interface IntimacyDao {
    @Query("SELECT ciphertext FROM intimacy_photo WHERE recordId = :recordId")
    suspend fun photo(recordId: Long): ByteArray?

    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE)
    suspend fun putPhoto(photo: com.healthdiary.app.data.entity.IntimacyPhoto)

    @Query("DELETE FROM intimacy_photo")
    suspend fun clearPhotos()

    @Query("DELETE FROM intimacy_photo WHERE recordId = :recordId")
    suspend fun removePhoto(recordId: Long)

    @Query("SELECT * FROM intimacy_record WHERE date = :date ORDER BY id")
    fun observeByDate(date: String): Flow<List<IntimacyRecordEntity>>

    @Query(
        "SELECT date, COUNT(*) AS count FROM intimacy_record " +
            "WHERE date BETWEEN :from AND :to GROUP BY date ORDER BY date"
    )
    fun observeDayCounts(from: String, to: String): Flow<List<IntimacyDayCount>>

    @Query(
        "SELECT protection, COUNT(*) AS count FROM intimacy_record " +
            "WHERE date BETWEEN :from AND :to GROUP BY protection"
    )
    fun observeProtectionShares(from: String, to: String): Flow<List<ProtectionShare>>

    @Query("SELECT COUNT(*) FROM intimacy_record WHERE date BETWEEN :from AND :to")
    fun observeCountByRange(from: String, to: String): Flow<Int>

    @Query("SELECT * FROM intimacy_record WHERE date BETWEEN :from AND :to ORDER BY date DESC, id DESC")
    fun observeByRange(from: String, to: String): Flow<List<IntimacyRecordEntity>>

    @Insert
    suspend fun insert(entry: IntimacyRecordEntity): Long

    @Update
    suspend fun update(entry: IntimacyRecordEntity)

    @Delete
    suspend fun delete(entry: IntimacyRecordEntity)

    @Query("DELETE FROM intimacy_record")
    suspend fun clearAll()

    @Query("SELECT * FROM intimacy_record")
    suspend fun getAll(): List<IntimacyRecordEntity>

    @Insert
    suspend fun insertAll(entries: List<IntimacyRecordEntity>)
}

/** Called inside the restore transaction. Only locally held photos with matching record UIDs are reattached. */
internal fun androidx.sqlite.db.SupportSQLiteDatabase.stageIntimacyPhotos() {
    execSQL("CREATE TEMP TABLE local_intimacy_photos AS SELECT r.uid, p.ciphertext FROM intimacy_photo p JOIN intimacy_record r ON r.id = p.recordId WHERE r.uid <> ''")
}

internal fun androidx.sqlite.db.SupportSQLiteDatabase.reattachIntimacyPhotos() {
    execSQL("INSERT INTO intimacy_photo (recordId, ciphertext) SELECT r.id, p.ciphertext FROM intimacy_record r JOIN local_intimacy_photos p ON p.uid = r.uid")
    execSQL("DROP TABLE local_intimacy_photos")
}
