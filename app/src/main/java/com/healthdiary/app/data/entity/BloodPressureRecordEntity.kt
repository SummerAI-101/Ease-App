package com.healthdiary.app.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.healthdiary.app.data.sync.newSyncId
import com.healthdiary.app.data.sync.nowMs

/**
 * 血压与静息心率记录：一次一条（支持单日多次测量）。
 */
@Entity(
    tableName = "blood_pressure_record",
    indices = [Index(value = ["date"])]
)
data class BloodPressureRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    /** 测量日期 yyyy-MM-dd */
    val date: String,
    /** 测量时刻 HH:mm */
    val timeHhmm: String,
    /** 收缩压 / 高压（mmHg） */
    val systolic: Int,
    /** 舒张压 / 低压（mmHg） */
    val diastolic: Int,
    /** 静息心率 / 脉搏（次/分，可选） */
    val heartRate: Int? = null,
    /** 测量时段代号，见 [BloodPressurePeriod.code] */
    val periodCode: String = BloodPressurePeriod.MORNING.code,
    /** 测量部位：left / right */
    val arm: String = "left",
    /** 备注（如服药前后、静坐 5 分钟等） */
    val note: String = "",
    val createdAt: Long = 0L,
    @ColumnInfo(defaultValue = "''") val uid: String = newSyncId(),
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = nowMs()
)

enum class BloodPressurePeriod(val code: String, val label: String, val defaultTime: String) {
    MORNING("morning", "晨起", "07:30"),
    NOON("noon", "午间", "13:00"),
    EVENING("evening", "睡前", "21:30"),
    OTHER("other", "随时", "16:00");

    companion object {
        fun of(code: String): BloodPressurePeriod =
            entries.firstOrNull { it.code == code } ?: OTHER

        fun suggestForHour(hour: Int): BloodPressurePeriod = when (hour) {
            in 5..10 -> MORNING
            in 11..15 -> NOON
            in 19..23 -> EVENING
            else -> OTHER
        }
    }
}

/** 血压分级（参考《中国高血压防治指南》成人静息诊室/家庭血压常见标准） */
enum class BloodPressureLevel(val label: String, val shortLabel: String) {
    LOW("偏低", "偏低"),
    NORMAL("正常", "正常"),
    ELEVATED("正常高值", "高值"),
    STAGE1("轻度偏高", "偏高"),
    STAGE2("明显偏高", "过高");

    companion object {
        fun classify(systolic: Int, diastolic: Int): BloodPressureLevel = when {
            systolic < 90 || diastolic < 60 -> LOW
            systolic >= 160 || diastolic >= 100 -> STAGE2
            systolic >= 140 || diastolic >= 90 -> STAGE1
            systolic >= 120 || diastolic >= 80 -> ELEVATED
            else -> NORMAL
        }
    }
}
