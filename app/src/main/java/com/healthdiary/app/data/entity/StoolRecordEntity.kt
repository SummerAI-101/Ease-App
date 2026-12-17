package com.healthdiary.app.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.healthdiary.app.data.sync.newSyncId
import com.healthdiary.app.data.sync.nowMs

/**
 * 便便记录：一次一条。
 *
 * 颜色/形态存**代号字符串**而不是 Kotlin `enum`——本项目全库没有 `@TypeConverter`，
 * 实体里放 enum 会直接编译不过（同 `mealType` / `source` 的既有做法）。
 * 代号到文案/颜色的映射在下方，属 UI 层，改配色不需要动库。
 */
@Entity(tableName = "stool_record")
data class StoolRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val date: String,                  // yyyy-MM-dd
    val colorCode: String,             // StoolColors 里的 code
    val shapeCode: String,             // StoolShapes 里的 code
    val timeHhmm: String,              // HH:mm「便于何时」
    val createdAt: Long = 0L,

    /** 跨设备稳定标识。见 [newSyncId] 里为什么不能用自增 id */
    @ColumnInfo(defaultValue = "''") val uid: String = newSyncId(),

    /** 最后修改时刻（epoch 毫秒）。同步按它做「新的覆盖旧的」 */
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = nowMs()
)

/** 复制成一条**新记录**：换 uid、盖新时间戳。别用裸 `copy(id = 0)`，理由见 [WaterLogEntity] */
fun StoolRecordEntity.asNewRecord(): StoolRecordEntity =
    copy(id = 0L, uid = newSyncId(), updatedAt = nowMs())

/** 便便颜色选项。`normal` = 是否属常见正常范围（用于给温和提示，不做诊断） */
data class StoolColorOption(
    val code: String,
    val label: String,
    val color: Long,
    val normal: Boolean
)

/**
 * 颜色从深到浅排列，**相邻的都是棕色系**——所以每颗色点在选择器里都要
 * 带 1dp 浅灰描边，否则深棕/棕/浅棕三颗会糊成一片分不出来。
 */
val StoolColors: List<StoolColorOption> = listOf(
    StoolColorOption("dark_brown", "深棕", 0xFF5D4037, true),
    StoolColorOption("brown", "棕", 0xFF8D6E63, true),
    StoolColorOption("light_brown", "浅棕", 0xFFBCAAA4, true),
    StoolColorOption("yellow", "黄", 0xFFD4A93E, false),
    StoolColorOption("green", "绿", 0xFF6B9E5A, false),
    StoolColorOption("pale", "灰白", 0xFFCFC7BB, false),
    StoolColorOption("black", "黑", 0xFF37474F, false),
    StoolColorOption("red", "红", 0xFFB4453C, false)
)

fun stoolColorOf(code: String): StoolColorOption? = StoolColors.firstOrNull { it.code == code }

/** 便便形态选项（布里斯托大便分类法 1~7 型） */
data class StoolShapeOption(
    val code: String,
    val label: String,
    val hint: String
)

val StoolShapes: List<StoolShapeOption> = listOf(
    StoolShapeOption("s1", "1 型", "一颗颗硬球 · 很难排出"),
    StoolShapeOption("s2", "2 型", "香肠状 · 表面凹凸"),
    StoolShapeOption("s3", "3 型", "香肠状 · 表面有裂痕"),
    StoolShapeOption("s4", "4 型", "光滑柔软的长条"),
    StoolShapeOption("s5", "5 型", "柔软的半固体块 · 边缘清晰"),
    StoolShapeOption("s6", "6 型", "蓬松状 · 边缘不规则"),
    StoolShapeOption("s7", "7 型", "水状 · 没有固体块")
)

fun stoolShapeOf(code: String): StoolShapeOption? = StoolShapes.firstOrNull { it.code == code }

/** 3~4 型是常见理想范围；两端的温和提示只作参考，不作医疗建议 */
fun stoolShapeHint(code: String): String? = when (code) {
    "s1", "s2" -> "偏硬 · 可以留意饮水量与膳食纤维"
    "s6", "s7" -> "偏稀 · 注意补水；持续的话建议就医"
    else -> null
}
