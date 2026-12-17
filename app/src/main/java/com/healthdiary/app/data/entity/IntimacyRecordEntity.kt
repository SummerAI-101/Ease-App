package com.healthdiary.app.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.healthdiary.app.data.sync.newSyncId
import com.healthdiary.app.data.sync.nowMs

/**
 * 亲密记录：一次一条。
 *
 * ⚠️ **纯本地/隐私数据，不参与任何 AI 识别/上传流程**——它不在 `DataDigest` 的白名单里。
 *
 * 选项一律存**代号字符串**（全库无 `@TypeConverter`，实体里不能放 enum）；
 * `protection` 按既有惯例存 `Int` 而不是 `Boolean`（同 `expense_entry.isIncome`）。
 * `tags` 为逗号分隔的多选玩法/道具标签代号（自定义标签以 `custom:` 为前缀）。
 */
@Entity(tableName = "intimacy_record")
data class IntimacyRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val date: String,                  // yyyy-MM-dd
    /** 0 = 双人·未采取保护措施，1 = 双人·已采取保护措施，2 = 单人自慰 */
    val protection: Int = 0,
    val durationCode: String,          // lt5 / lt15 / m1530 / gt30 / gt60
    val feelingCode: String,           // ecstatic / good / sweet / ok / tired / bad
    /** 备注（可空；界面上默认折叠，用户想写才写） */
    val note: String? = null,
    val createdAt: Long = 0L,

    /** 跨设备稳定标识。见 [newSyncId] 里为什么不能用自增 id */
    @ColumnInfo(defaultValue = "''") val uid: String = newSyncId(),

    /** 最后修改时刻（epoch 毫秒）。同步按它做「新的覆盖旧的」 */
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = nowMs(),

    /** 多选玩法 / 道具 / 场景标签（逗号分隔代号；自定义标签以 `custom:` 开头） */
    @ColumnInfo(defaultValue = "''") val tags: String = ""
) {
    val protectionBool: Boolean get() = protection == 1
    val isSolo: Boolean get() = protection == 2
    val modeLabel: String get() = when (protection) {
        2 -> "单人自慰"
        1 -> "双人 · 已采取保护措施"
        else -> "双人 · 未采取保护措施"
    }
    val tagList: List<String> get() = parseIntimacyTags(tags)
    val tagsSummary: String get() = tagList.map(::intimacyTagLabel).filter { it.isNotBlank() }.joinToString(" · ")
}

@Entity(tableName = "intimacy_photo", foreignKeys = [androidx.room.ForeignKey(
    entity = IntimacyRecordEntity::class, parentColumns = ["id"], childColumns = ["recordId"],
    onDelete = androidx.room.ForeignKey.CASCADE
)])
data class IntimacyPhoto(@PrimaryKey val recordId: Long, val ciphertext: ByteArray)

/** 选择器用的通用选项：代号 + 文案 + emoji */
data class IntimacyOption(
    val code: String,
    val label: String,
    val emoji: String = ""
)

/** 分组标签集合：供多选面板按场景分组展示 */
data class IntimacyTagGroup(
    val title: String,
    val options: List<IntimacyOption>
)

const val INTIMACY_CUSTOM_TAG_PREFIX = "custom:"

val IntimacyModeOptions: List<IntimacyOption> = listOf(
    IntimacyOption("partner", "双人亲密", "💞"),
    IntimacyOption("solo", "单人自慰", "🌙")
)

val ProtectionOptions: List<IntimacyOption> = listOf(
    IntimacyOption("yes", "已采取", "🛡️"),
    IntimacyOption("no", "未采取", "⚠️")
)

val SoloTagGroups: List<IntimacyTagGroup> = listOf(
    IntimacyTagGroup(
        title = "男生常用",
        options = listOf(
            IntimacyOption("solo_hand", "手动 / 打飞机"),
            IntimacyOption("solo_cup", "飞机杯 / 倒模"),
            IntimacyOption("solo_prostate", "前列腺 / 后庭玩具"),
            IntimacyOption("solo_ring", "震动环 / 辅助")
        )
    ),
    IntimacyTagGroup(
        title = "女生常用",
        options = listOf(
            IntimacyOption("solo_finger", "手指抚慰"),
            IntimacyOption("solo_vibrator", "跳蛋 / 震动棒"),
            IntimacyOption("solo_suction", "吮吸玩具"),
            IntimacyOption("solo_dildo", "假阳具 / 仿真器具"),
            IntimacyOption("solo_pillow", "夹腿 / 隔物摩擦")
        )
    ),
    IntimacyTagGroup(
        title = "助兴与场景",
        options = listOf(
            IntimacyOption("solo_video", "看片助兴"),
            IntimacyOption("solo_audio", "音声 / 幻想"),
            IntimacyOption("solo_lube", "润滑液"),
            IntimacyOption("solo_shower", "浴室 / 水流")
        )
    )
)

val PartnerTagGroups: List<IntimacyTagGroup> = listOf(
    IntimacyTagGroup(
        title = "互动方式",
        options = listOf(
            IntimacyOption("duo_classic", "常规亲密"),
            IntimacyOption("duo_foreplay", "充分前戏"),
            IntimacyOption("duo_oral", "口爱"),
            IntimacyOption("duo_hand", "手指 / 互相抚慰"),
            IntimacyOption("duo_quickie", "临时兴起 / 快节奏"),
            IntimacyOption("duo_aftercare", "事后温存拥抱")
        )
    ),
    IntimacyTagGroup(
        title = "情趣与 SM",
        options = listOf(
            IntimacyOption("duo_lingerie", "情趣内衣 / 丝袜"),
            IntimacyOption("duo_roleplay", "情趣 / 角色扮演"),
            IntimacyOption("duo_bdsm", "SM / 轻度支配"),
            IntimacyOption("duo_bondage", "捆绑 / 眼罩道具"),
            IntimacyOption("duo_spank", "轻拍 / 痛感刺激"),
            IntimacyOption("duo_toys", "情趣玩具助兴")
        )
    ),
    IntimacyTagGroup(
        title = "氛围与场景",
        options = listOf(
            IntimacyOption("duo_massage", "精油按摩 / 挑逗"),
            IntimacyOption("duo_shower", "浴室 / 鸳鸯浴"),
            IntimacyOption("duo_lube", "润滑液"),
            IntimacyOption("duo_ambient", "氛围灯光 / 音乐")
        )
    )
)

val AllIntimacyTagOptions: List<IntimacyOption> =
    (SoloTagGroups + PartnerTagGroups).flatMap { it.options }

private val IntimacyTagLabelMap: Map<String, String> =
    AllIntimacyTagOptions.associate { it.code to it.label }

fun parseIntimacyTags(raw: String?): List<String> =
    raw.orEmpty()
        .split(',')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()

fun encodeIntimacyTags(tags: Collection<String>): String =
    tags.map { it.trim().replace(',', ' ') }
        .filter { it.isNotEmpty() }
        .distinct()
        .joinToString(",")

fun intimacyTagLabel(code: String): String = when {
    code.startsWith(INTIMACY_CUSTOM_TAG_PREFIX) -> code.removePrefix(INTIMACY_CUSTOM_TAG_PREFIX).trim()
    else -> IntimacyTagLabelMap[code] ?: code
}

val DurationOptions: List<IntimacyOption> = listOf(
    IntimacyOption("lt5", "5 分钟内"),
    IntimacyOption("lt15", "5-15 分钟"),
    IntimacyOption("m1530", "15-30 分钟"),
    IntimacyOption("gt30", "30-60 分钟"),
    IntimacyOption("gt60", "1 小时以上")
)

val FeelingOptions: List<IntimacyOption> = listOf(
    IntimacyOption("ecstatic", "超满足", "🔥"),
    IntimacyOption("good", "舒畅放松", "😊"),
    IntimacyOption("sweet", "甜蜜依恋", "💗"),
    IntimacyOption("ok", "一般般", "😐"),
    IntimacyOption("tired", "有点累", "😮‍💨"),
    IntimacyOption("bad", "略有不适", "😣")
)

fun intimacyOptionLabel(options: List<IntimacyOption>, code: String): String =
    options.firstOrNull { it.code == code }?.label ?: "—"

/** 复制成一条**新记录**：换 uid、盖新时间戳。别用裸 `copy(id = 0)` */
fun IntimacyRecordEntity.asNewRecord(): IntimacyRecordEntity = copy(id = 0L, uid = newSyncId(), updatedAt = nowMs())
