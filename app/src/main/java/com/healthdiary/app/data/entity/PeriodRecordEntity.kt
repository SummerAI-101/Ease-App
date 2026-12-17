package com.healthdiary.app.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 周期记录：**一天一条**。
 *
 * ## 为什么是「一天一条」而不是「一段一条（起止对）」
 *
 * 「经期」不是存出来的，是由**连续日期分组**推导出来的（见 `util/period/PeriodPredictor`）。
 * 这样建模与交互 1:1 对应：点一下某天 = 插一行，再点 = 删一行。
 * 删掉一段的中间某天，这一段自动劈成两段，**零修复逻辑**——
 * 起止对建模则要做「合并 / 拆分 / 重叠」判断，那才是 bug 的温床。
 *
 * ## 隐私
 *
 * ⚠️ **本地专属数据**：这一张表刻意**没有** `uid` / `updatedAt` 列，
 * 也**不在** `SyncModule` 里 —— 即永不上传云端，走的是 `gut_assessment` 的同一条路。
 * 见 `SyncScope` 里「账号作用域 ≠ 参与同步」的说明。
 * 它同样**不在** `DataDigest` 的 AI 白名单里（AI 只会知道一个「是否在经期」的布尔位，
 * 且还要用户在设置里主动开启）。
 *
 * 选项一律存**代号字符串**（全库无 `@TypeConverter`，实体里不能放 enum）。
 */
@Entity(
    tableName = "period_record",
    indices = [Index(value = ["date"], unique = true)]
)
data class PeriodRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val date: String,                  // yyyy-MM-dd
    /**
     * 经量代号：`""` / `light` / `medium` / `heavy`。
     *
     * **空串是合法值**，表示「只标了这天是经期，还没填量」——日历上点一下就是这个状态。
     * 刻意不像 `intimacy_record` 那样预设一个默认档位：预设 `medium` 会让用户
     * 「随手点了一下」被当成「一次真实的中度记录」，统计出来的是编造的数字。
     */
    val flowCode: String = "",
    /**
     * 经血颜色代号，`""` = 未填。
     *
     * ⚠️ 与 `flowCode` 不同：这两列是 **v30 给老表 ALTER 加出来的**，
     * 所以必须带 `@ColumnInfo(defaultValue = "''")`（新建表才禁止写 DEFAULT）。
     */
    @ColumnInfo(defaultValue = "''") val colorCode: String = "",
    /**
     * 痛经程度代号，`""` = 未填。
     *
     * 与「症状」里的「痛经」标签是**两件事**：那个是「有/无」，这个是「多重」。
     * 两个都留是有意的——有人只想勾一下，有人愿意标程度。
     */
    @ColumnInfo(defaultValue = "''") val crampCode: String = "",
    /** 心情代号，可空。可空列**不带** NOT NULL / DEFAULT（新建表写 DEFAULT 会让 Room 校验失败） */
    val moodCode: String? = null,
    /** 备注，可空 */
    val note: String? = null,
    /** 由 Repository 在写入时盖章；`0` = 老数据没有时间 */
    val createdAt: Long = 0L
)

/** 经量选项。`drops` = 选择器里画几颗血滴（轻/中/重三档，用户需求里的「血滴数量表示档位」） */
data class PeriodFlowOption(
    val code: String,
    val label: String,
    val drops: Int
)

val PeriodFlowOptions: List<PeriodFlowOption> = listOf(
    PeriodFlowOption("light", "轻度", 1),
    PeriodFlowOption("medium", "中度", 2),
    PeriodFlowOption("heavy", "重度", 3)
)

fun periodFlowOf(code: String): PeriodFlowOption? = PeriodFlowOptions.firstOrNull { it.code == code }

/** 经量文案；空串或未知代号一律回 `"—"`（不编造档位） */
fun periodFlowLabel(code: String): String = periodFlowOf(code)?.label ?: "—"

/**
 * 心情选项：代号 + 文案 + emoji。
 *
 * 结构同 `IntimacyOption`，但**刻意不复用**——两个模块的选项集合会各自演化，
 * 共用一个类型只会造成无谓的跨模块耦合（改亲密记录的心情选项不该波及周期记录）。
 */
data class PeriodMoodOption(
    val code: String,
    val label: String,
    val emoji: String
)

val PeriodMoodOptions: List<PeriodMoodOption> = listOf(
    PeriodMoodOption("happy", "愉悦", "😊"),
    PeriodMoodOption("calm", "平静", "😌"),
    PeriodMoodOption("low", "低落", "😔"),
    PeriodMoodOption("irritable", "烦躁", "😤"),
    PeriodMoodOption("tired", "疲惫", "😪")
)

fun periodMoodOf(code: String?): PeriodMoodOption? =
    code?.let { c -> PeriodMoodOptions.firstOrNull { it.code == c } }

/**
 * 经血颜色。
 *
 * 只收录**临床上有区分意义的几档**，不做成调色板：颜色本身不是诊断依据，
 * 但「一直是暗棕/发黑」这类持续异常值得提醒就医——所以颜色选项旁边会有
 * 一句克制的说明，而不是让用户对着五个色块猜。
 */
data class PeriodColorOption(
    val code: String,
    val label: String,
    val color: Long
)

val PeriodColorOptions: List<PeriodColorOption> = listOf(
    PeriodColorOption("bright_red", "鲜红", 0xFFE04B4F),
    PeriodColorOption("dark_red", "深红", 0xFF9E2B2F),
    PeriodColorOption("brown", "暗棕", 0xFF7A5240),
    PeriodColorOption("pink", "粉红", 0xFFEFA3B5)
)

fun periodColorOf(code: String?): PeriodColorOption? =
    code?.let { c -> PeriodColorOptions.firstOrNull { it.code == c } }

/**
 * 痛经程度。
 *
 * 与症状标签里的「痛经」是两件事：那个是「有没有」，这个是「有多重」。
 * 四档而不是三档：加了一个「无」，好让「我特意填了：这次不痛」和
 * 「我根本没填」区分得开——统计时这两者含义完全不同。
 */
data class PeriodCrampOption(
    val code: String,
    val label: String,
    val emoji: String
)

val PeriodCrampOptions: List<PeriodCrampOption> = listOf(
    PeriodCrampOption("none", "无", "🙂"),
    PeriodCrampOption("mild", "轻微", "😐"),
    PeriodCrampOption("moderate", "明显", "😣"),
    PeriodCrampOption("severe", "严重", "😖")
)

fun periodCrampOf(code: String?): PeriodCrampOption? =
    code?.let { c -> PeriodCrampOptions.firstOrNull { it.code == c } }
