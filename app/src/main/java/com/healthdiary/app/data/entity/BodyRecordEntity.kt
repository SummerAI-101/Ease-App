package com.healthdiary.app.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.healthdiary.app.data.sync.newSyncId
import com.healthdiary.app.data.sync.nowMs

/** 身体数据记录：体重必填，腰围/体脂率可选；体成分（脂肪量/骨量/水分/蛋白质 kg、皮下脂肪%/内脏脂肪）为体测识别/手动录入的可选值 */
@Entity(tableName = "body_record")
data class BodyRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val date: String,                  // yyyy-MM-dd
    val weightKg: Float,
    val waistCm: Float? = null,
    val bodyFatPct: Float? = null,
    val fatMassKg: Float? = null,      // 脂肪量 kg
    val boneMassKg: Float? = null,     // 骨量 kg
    val waterKg: Float? = null,        // 体水分量 kg
    val proteinKg: Float? = null,      // 蛋白质量 kg
    val subcutFatPct: Float? = null,   // 皮下脂肪 %
    val visceralFat: Float? = null,    // 内脏脂肪（数值）

    /** 跨设备稳定标识。见 [newSyncId] 里为什么不能用自增 id */
    @ColumnInfo(defaultValue = "''") val uid: String = newSyncId(),

    /** 最后修改时刻（epoch 毫秒）。同步按它做「新的覆盖旧的」 */
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = nowMs(),
    /** 胸围（cm），旧记录未测量时为空。 */
    val chestCm: Float? = null,
    /** 本地称重时间（HH:mm）。旧记录没有时分时为空。 */
    val timeHhmm: String? = null
)

internal val bodyRecordOrder = compareBy<BodyRecordEntity>({ it.date }, { it.timeHhmm }, { it.id })

/**
 * 复制成一条**新记录**：换 uid、盖新时间戳。
 *
 * ⚠️ 身体数据的「改某天体重」本来就是**补记一条新记录**（同日取值取最新的那条，
 * 见 `HealthRepository.weightByDate`），所以这里必须换 uid——
 * 沿用旧 uid 的话，那条修正记录在同步时会顶掉原来那条，另一台设备看不到任何变化。
 */
fun BodyRecordEntity.asNewRecord(): BodyRecordEntity =
    copy(id = 0L, uid = newSyncId(), updatedAt = nowMs())
