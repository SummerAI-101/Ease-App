package com.healthdiary.app.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.healthdiary.app.data.sync.newSyncId
import com.healthdiary.app.data.sync.nowMs

/**
 * 血糖记录：一次一条（支持一天多次、覆盖 9 个标准测量时段）。
 */
@Entity(
    tableName = "blood_sugar_record",
    indices = [Index(value = ["date"])]
)
data class BloodSugarRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    /** 测量日期 yyyy-MM-dd */
    val date: String,
    /** 测量时刻 HH:mm */
    val timeHhmm: String,
    /** 测量时段代号，见 [BloodSugarSlot.code] */
    val slotCode: String,
    /** 血糖值（mmol/L，保留一位小数展示） */
    val valueMmol: Float,
    /** 可选备注（如进食内容、运动/用药情况） */
    val note: String = "",
    val createdAt: Long = 0L,
    @ColumnInfo(defaultValue = "''") val uid: String = newSyncId(),
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = nowMs()
)

/** 血糖目标分组：对应「餐前|空腹」「餐后2小时|随机」「凌晨|睡前」三档目标 */
enum class BloodSugarTargetGroup(val label: String) {
    FASTING("餐前 | 空腹"),
    POST_MEAL("餐后 2 小时 | 随机"),
    NIGHT("凌晨 | 睡前")
}

/** 9 个标准血糖测量时段（与月表 9 列严格一一对应） */
enum class BloodSugarSlot(
    val code: String,
    val label: String,
    val shortHeader: String,
    val defaultTime: String,
    val targetGroup: BloodSugarTargetGroup
) {
    DAWN("dawn", "凌晨", "凌晨", "02:30", BloodSugarTargetGroup.NIGHT),
    BREAKFAST_FASTING("bf_fasting", "早餐空腹", "空腹", "07:30", BloodSugarTargetGroup.FASTING),
    BREAKFAST_AFTER("bf_after", "早餐后", "后", "10:00", BloodSugarTargetGroup.POST_MEAL),
    LUNCH_BEFORE("lunch_before", "午餐前", "前", "11:45", BloodSugarTargetGroup.FASTING),
    LUNCH_AFTER("lunch_after", "午餐后", "后", "14:00", BloodSugarTargetGroup.POST_MEAL),
    DINNER_BEFORE("dinner_before", "晚餐前", "前", "17:45", BloodSugarTargetGroup.FASTING),
    DINNER_AFTER("dinner_after", "晚餐后", "后", "20:00", BloodSugarTargetGroup.POST_MEAL),
    BEDTIME("bedtime", "睡前", "睡前", "22:30", BloodSugarTargetGroup.NIGHT),
    RANDOM("random", "随机", "随机", "15:30", BloodSugarTargetGroup.POST_MEAL);

    companion object {
        fun of(code: String): BloodSugarSlot = entries.firstOrNull { it.code == code } ?: RANDOM

        /** 根据当前小时智能推荐默认时段 */
        fun suggestForHour(hour: Int): BloodSugarSlot = when (hour) {
            in 0..4 -> DAWN
            in 5..8 -> BREAKFAST_FASTING
            in 9..10 -> BREAKFAST_AFTER
            11 -> LUNCH_BEFORE
            in 12..14 -> LUNCH_AFTER
            in 15..16 -> RANDOM
            in 17..18 -> DINNER_BEFORE
            in 19..21 -> DINNER_AFTER
            else -> BEDTIME
        }
    }
}

/** 三组血糖目标范围（单位 mmol/L） */
data class BloodSugarTargets(
    val fastingMin: Float = 4.4f,
    val fastingMax: Float = 7.0f,
    val postMealMin: Float = 4.4f,
    val postMealMax: Float = 10.0f,
    val nightMin: Float = 4.4f,
    val nightMax: Float = 10.0f
) {
    fun rangeFor(slot: BloodSugarSlot): Pair<Float, Float> = when (slot.targetGroup) {
        BloodSugarTargetGroup.FASTING -> fastingMin to fastingMax
        BloodSugarTargetGroup.POST_MEAL -> postMealMin to postMealMax
        BloodSugarTargetGroup.NIGHT -> nightMin to nightMax
    }

    fun evaluate(valueMmol: Float, slot: BloodSugarSlot): BloodSugarStatus {
        val (min, max) = rangeFor(slot)
        return when {
            valueMmol < min -> BloodSugarStatus.LOW
            valueMmol > max -> BloodSugarStatus.HIGH
            else -> BloodSugarStatus.NORMAL
        }
    }
}

enum class BloodSugarStatus(val label: String) {
    LOW("偏低"),
    NORMAL("正常"),
    HIGH("偏高")
}
