package com.healthdiary.app.data.activity

import androidx.room.withTransaction
import com.healthdiary.app.data.AppDatabase
import com.healthdiary.app.data.HealthRepository
import com.healthdiary.app.data.SettingsStore
import com.healthdiary.app.data.entity.ExerciseRecordEntity
import com.healthdiary.app.data.payments.paymentOwnerKey
import com.healthdiary.app.util.DAILY_ACTIVITY_LABEL
import com.healthdiary.app.util.SOURCE_DAILY
import com.healthdiary.app.util.isDailyActivity
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class DailyActivityCapture(private val db: AppDatabase, private val settings: SettingsStore, private val config: DailyActivityCaptureStore) {
    suspend fun capture(input: DailyActivityNotificationEvent, now: Long = System.currentTimeMillis()): ExerciseRecordEntity? {
        val identity = settings.paymentLedgerIdentity.first() ?: return null
        val snapshot = config.state.value
        val zone = ZoneId.systemDefault()
        val at = Instant.ofEpochMilli(input.postedAt).atZone(zone)
        // An ongoing notification's `when` can be its original creation time; postTime is the update time.
        if (!snapshot.enabled || snapshot.owner != paymentOwnerKey(identity) || input.postedAt <= 0L ||
            input.postedAt > now + 300_000 || at.toLocalDate() != Instant.ofEpochMilli(now).atZone(zone).toLocalDate() ||
            (!input.fromActiveNotification && input.postedAt < snapshot.enabledAt)) return null
        val data = input.snapshot
        if (data.steps !in 0..200_000 || data.kcal?.let { it !in 0f..20_000f } == true) return null
        suspend fun allowed() = config.state.value == snapshot && settings.paymentLedgerIdentity.first() == identity
        val saved = db.withTransaction {
            if (!allowed()) return@withTransaction null
            val date = at.toLocalDate().toString()
            val uid = "auto-activity:huawei:${snapshot.owner}:$date"
            if (db.syncTombstoneDao().contains("exercise", uid)) return@withTransaction null
            val adoptedUid = config.recordUid(snapshot.owner, date)
            if (adoptedUid != null && db.syncTombstoneDao().contains("exercise", adoptedUid)) return@withTransaction null
            val daily = db.exerciseDao().byRange(date, date).filter { it.isDailyActivity }
            // Ignore queued/old snapshots after a newer import or manual correction.
            if (daily.any { it.updatedAt > input.postedAt }) return@withTransaction null
            val existing = daily.firstOrNull()
            // If an older manual row becomes the daily total, remember its uid so
            // deleting it also stops automatic re-creation for this day.
            if (existing != null && existing.uid != adoptedUid) config.rememberRecord(snapshot.owner, date, existing.uid)
            val kcal = data.kcal ?: existing?.kcal ?: 0f
            if (daily.size == 1 && existing?.steps == data.steps && existing.kcal == kcal) return@withTransaction null
            val row = (existing ?: ExerciseRecordEntity(date = date, exerciseName = DAILY_ACTIVITY_LABEL,
                minutes = 0f, kcal = 0f, uid = uid, createdAt = input.postedAt)).copy(
                source = SOURCE_DAILY, exerciseName = DAILY_ACTIVITY_LABEL, minutes = 0f,
                steps = data.steps, kcal = kcal, updatedAt = input.postedAt)
            val result = if (existing == null) row.copy(id = db.exerciseDao().insertRecord(row)) else {
                db.exerciseDao().updateRecord(row)
                row
            }
            // Preserve the original uid and write deletion tombstones when consolidating legacy daily rows.
            val repo = HealthRepository(db)
            daily.drop(1).forEach { repo.deleteExercise(it) }
            check(allowed()) { "账号或自动记录设置已变化" }
            result
        }
        if (saved != null) {
            val calories = data.kcal?.let { " · ${it.toInt()} kcal" }.orEmpty()
            config.report(snapshot.owner, "最近更新 ${at.format(DateTimeFormatter.ofPattern("MM-dd HH:mm"))} · ${saved.steps} 步$calories")
        }
        return saved
    }
}
