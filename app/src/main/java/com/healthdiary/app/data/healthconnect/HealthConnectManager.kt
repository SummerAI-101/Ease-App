package com.healthdiary.app.data.healthconnect

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.BloodGlucoseRecord
import androidx.health.connect.client.records.BloodPressureRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.healthdiary.app.data.HealthRepository
import com.healthdiary.app.data.SettingsStore
import com.healthdiary.app.data.entity.BloodPressurePeriod
import com.healthdiary.app.data.entity.BloodPressureRecordEntity
import com.healthdiary.app.data.entity.BloodSugarRecordEntity
import com.healthdiary.app.data.entity.BloodSugarSlot
import com.healthdiary.app.data.entity.BodyRecordEntity
import com.healthdiary.app.data.entity.ExerciseRecordEntity
import com.healthdiary.app.data.entity.SleepRecordEntity
import com.healthdiary.app.util.Calculations
import com.healthdiary.app.util.DAILY_ACTIVITY_LABEL
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.SOURCE_DAILY
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt

enum class HealthConnectAvailability {
    AVAILABLE,
    NOT_INSTALLED_OR_UPDATE_REQUIRED,
    NOT_SUPPORTED
}

data class HealthConnectSyncSummary(
    val stepsDays: Int = 0,
    val weights: Int = 0,
    val sleeps: Int = 0,
    val exercises: Int = 0,
    val bloodSugars: Int = 0,
    val bloodPressures: Int = 0
) {
    val totalImported: Int
        get() = stepsDays + weights + sleeps + exercises + bloodSugars + bloodPressures

    fun toDisplayText(): String {
        if (totalImported == 0) return "已是最新，近 7 天没有新增可导入记录"
        val parts = buildList {
            if (stepsDays > 0) add("步数 ${stepsDays}天")
            if (weights > 0) add("体重 ${weights}条")
            if (sleeps > 0) add("睡眠 ${sleeps}条")
            if (exercises > 0) add("运动 ${exercises}条")
            if (bloodSugars > 0) add("血糖 ${bloodSugars}条")
            if (bloodPressures > 0) add("血压 ${bloodPressures}条")
        }
        return "同步完成：" + parts.joinToString(" · ")
    }
}

/**
 * Android Health Connect 只读同步管理器：
 * 从小米运动健康 / 华为 / 三星 / Google Fit / 智能秤写入系统的健康数据中，
 * 拉取近 7 天步数、体重、睡眠、运动、血糖与血压，去重后写入 Ease 本地数据库。
 */
object HealthConnectManager {

    val READ_PERMISSIONS: Set<String> = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(WeightRecord::class),
        HealthPermission.getReadPermission(SleepSessionRecord::class),
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
        HealthPermission.getReadPermission(HeartRateRecord::class),
        HealthPermission.getReadPermission(BloodGlucoseRecord::class),
        HealthPermission.getReadPermission(BloodPressureRecord::class)
    )

    fun availability(context: Context): HealthConnectAvailability =
        when (HealthConnectClient.getSdkStatus(context)) {
            HealthConnectClient.SDK_AVAILABLE -> HealthConnectAvailability.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED ->
                HealthConnectAvailability.NOT_INSTALLED_OR_UPDATE_REQUIRED
            else -> HealthConnectAvailability.NOT_SUPPORTED
        }

    fun permissionContract() = PermissionController.createRequestPermissionResultContract()

    fun openHealthConnectSettings(context: Context) {
        val intent = runCatching {
            Intent("androidx.health.ACTION_HEALTH_CONNECT_SETTINGS")
        }.getOrNull()
        runCatching {
            if (intent != null && intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } else {
                context.startActivity(
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("market://details?id=com.google.android.apps.healthdata")
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }

    suspend fun grantedPermissions(context: Context): Set<String> {
        if (availability(context) != HealthConnectAvailability.AVAILABLE) return emptySet()
        return runCatching {
            HealthConnectClient.getOrCreate(context).permissionController.getGrantedPermissions()
        }.getOrDefault(emptySet())
    }

    suspend fun syncRecentDays(
        context: Context,
        repo: HealthRepository,
        settings: SettingsStore,
        days: Int = 7
    ): Result<HealthConnectSyncSummary> = runCatching {
        check(availability(context) == HealthConnectAvailability.AVAILABLE) {
            "当前设备尚未启用 Health Connect"
        }
        val client = HealthConnectClient.getOrCreate(context)
        val granted = client.permissionController.getGrantedPermissions()
        check(granted.any { it in READ_PERMISSIONS }) { "请先授予 Health Connect 读取权限" }

        val end = Instant.now()
        val start = end.minus(days.toLong(), ChronoUnit.DAYS)
        val range = TimeRangeFilter.between(start, end)
        val zone = ZoneId.systemDefault()
        val hhmmFmt = DateTimeFormatter.ofPattern("HH:mm")

        var stepsDays = 0
        var weights = 0
        var sleeps = 0
        var exercises = 0
        var bloodSugars = 0
        var bloodPressures = 0

        // 1. 步数（按天汇总，更新或新增日常活动记录）
        if (HealthPermission.getReadPermission(StepsRecord::class) in granted) {
            val res = client.readRecords(ReadRecordsRequest(StepsRecord::class, range))
            val byDate = res.records.groupBy { it.endTime.atZone(zone).toLocalDate().toString() }
                .mapValues { (_, list) -> list.sumOf { it.count }.toInt() }
            byDate.forEach { (date, totalSteps) ->
                if (totalSteps <= 0) return@forEach
                val existing = repo.exerciseDao.byRange(date, date)
                    .firstOrNull { it.source == SOURCE_DAILY }
                if (existing == null) {
                    repo.recordExercise(
                        ExerciseRecordEntity(
                            date = date,
                            exerciseName = DAILY_ACTIVITY_LABEL,
                            minutes = 0f,
                            kcal = 0f,
                            steps = totalSteps,
                            source = SOURCE_DAILY
                        )
                    )
                    stepsDays++
                } else if (totalSteps > existing.steps) {
                    repo.exerciseDao.updateRecord(existing.copy(steps = totalSteps))
                    stepsDays++
                }
            }
        }

        // 2. 体重（按日期+数值去重）
        if (HealthPermission.getReadPermission(WeightRecord::class) in granted) {
            val res = client.readRecords(ReadRecordsRequest(WeightRecord::class, range))
            val existingBodies = repo.bodyDao.getAllAsc()
            res.records.forEach { rec ->
                val zdt = rec.time.atZone(zone)
                val date = zdt.toLocalDate().toString()
                val kg = rec.weight.inKilograms.toFloat()
                if (kg !in 20f..300f) return@forEach
                val dup = existingBodies.any { it.date == date && abs(it.weightKg - kg) < 0.15f }
                if (!dup) {
                    repo.bodyDao.insert(
                        BodyRecordEntity(
                            date = date,
                            weightKg = kg,
                            timeHhmm = zdt.format(hhmmFmt)
                        )
                    )
                    weights++
                }
            }
        }

        // 3. 睡眠（按醒来日期去重，仅导入夜间 >= 180 分钟主睡眠）
        if (HealthPermission.getReadPermission(SleepSessionRecord::class) in granted) {
            val res = client.readRecords(ReadRecordsRequest(SleepSessionRecord::class, range))
            val fromDate = start.atZone(zone).toLocalDate().toString()
            val toDate = end.atZone(zone).toLocalDate().toString()
            val existingDates = repo.sleepDao.byRange(fromDate, toDate).map { it.date }.toMutableSet()
            res.records.forEach { rec ->
                val startZdt = rec.startTime.atZone(zone)
                val endZdt = rec.endTime.atZone(zone)
                val minutes = ChronoUnit.MINUTES.between(rec.startTime, rec.endTime).toInt()
                val wakeDate = endZdt.toLocalDate().toString()
                if (minutes < 180 || minutes > 16 * 60 || wakeDate in existingDates) return@forEach
                repo.sleepDao.insert(
                    SleepRecordEntity(
                        date = wakeDate,
                        sleepTime = startZdt.format(hhmmFmt),
                        wakeTime = endZdt.format(hhmmFmt),
                        durationMinutes = minutes,
                        quality = 3
                    )
                )
                existingDates.add(wakeDate)
                sleeps++
            }
        }

        // 4. 专项运动
        if (HealthPermission.getReadPermission(ExerciseSessionRecord::class) in granted) {
            val res = client.readRecords(ReadRecordsRequest(ExerciseSessionRecord::class, range))
            val weightKg = repo.currentMetricsOnce().weightKg.takeIf { it > 20f } ?: 60f
            res.records.forEach { rec ->
                val mins = ChronoUnit.MINUTES.between(rec.startTime, rec.endTime).toFloat()
                if (mins < 5f || mins > 360f) return@forEach
                val date = rec.startTime.atZone(zone).toLocalDate().toString()
                val label = rec.title?.takeIf { it.isNotBlank() } ?: exerciseTypeLabel(rec.exerciseType)
                val dayEx = repo.exerciseDao.byRange(date, date)
                val dup = dayEx.any { it.exerciseName == label && abs(it.minutes - mins) < 2f }
                if (!dup) {
                    val estKcal = Calculations.exerciseKcal(5.5f, weightKg, mins)
                    repo.recordExercise(
                        ExerciseRecordEntity(
                            date = date,
                            exerciseName = label,
                            minutes = mins,
                            kcal = estKcal,
                            createdAt = rec.startTime.toEpochMilli()
                        )
                    )
                    exercises++
                }
            }
        }

        // 5. 血糖
        if (HealthPermission.getReadPermission(BloodGlucoseRecord::class) in granted) {
            val res = client.readRecords(ReadRecordsRequest(BloodGlucoseRecord::class, range))
            val existing = repo.bloodSugarDao.getAll()
            res.records.forEach { rec ->
                val zdt = rec.time.atZone(zone)
                val date = zdt.toLocalDate().toString()
                val hhmm = zdt.format(hhmmFmt)
                val mmol = rec.level.inMillimolesPerLiter.toFloat()
                if (mmol !in 1.0f..35.0f) return@forEach
                val dup = existing.any { it.date == date && it.timeHhmm == hhmm && abs(it.valueMmol - mmol) < 0.05f }
                if (!dup) {
                    val slot = BloodSugarSlot.suggestForHour(zdt.hour)
                    repo.bloodSugarDao.insert(
                        BloodSugarRecordEntity(
                            date = date,
                            timeHhmm = hhmm,
                            slotCode = slot.code,
                            valueMmol = mmol,
                            note = "Health Connect",
                            createdAt = rec.time.toEpochMilli()
                        )
                    )
                    bloodSugars++
                }
            }
        }

        // 6. 血压
        if (HealthPermission.getReadPermission(BloodPressureRecord::class) in granted) {
            val res = client.readRecords(ReadRecordsRequest(BloodPressureRecord::class, range))
            val existing = repo.bloodPressureDao.getAll()
            res.records.forEach { rec ->
                val zdt = rec.time.atZone(zone)
                val date = zdt.toLocalDate().toString()
                val hhmm = zdt.format(hhmmFmt)
                val sys = rec.systolic.inMillimetersOfMercury.roundToInt()
                val dia = rec.diastolic.inMillimetersOfMercury.roundToInt()
                if (sys !in 50..260 || dia !in 30..160 || sys <= dia) return@forEach
                val dup = existing.any { it.date == date && it.timeHhmm == hhmm && it.systolic == sys && it.diastolic == dia }
                if (!dup) {
                    repo.bloodPressureDao.insert(
                        BloodPressureRecordEntity(
                            date = date,
                            timeHhmm = hhmm,
                            systolic = sys,
                            diastolic = dia,
                            periodCode = BloodPressurePeriod.suggestForHour(zdt.hour).code,
                            note = "Health Connect",
                            createdAt = rec.time.toEpochMilli()
                        )
                    )
                    bloodPressures++
                }
            }
        }

        settings.setHealthConnectLastSyncMs(DateUtils.nowMillis())
        HealthConnectSyncSummary(stepsDays, weights, sleeps, exercises, bloodSugars, bloodPressures)
    }

    private fun exerciseTypeLabel(type: Int): String = when (type) {
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL -> "跑步"
        ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> "健走"
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING,
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY -> "骑行"
        ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL,
        ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER -> "游泳"
        ExerciseSessionRecord.EXERCISE_TYPE_YOGA -> "瑜伽"
        ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING,
        ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING -> "力量训练"
        ExerciseSessionRecord.EXERCISE_TYPE_HIKING -> "徒步爬山"
        ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING -> "HIIT"
        else -> "运动"
    }
}
