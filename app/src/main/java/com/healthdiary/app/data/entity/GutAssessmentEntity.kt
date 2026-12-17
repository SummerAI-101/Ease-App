package com.healthdiary.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 肠道健康自评结果。
 *
 * ⚠️ **纯本地数据，不参与任何 AI 识别/上传流程**——它不在 `DataDigest` 的白名单里，
 * 所以不会被发到任何 AI 服务商。新增任何「把数据发给模型」的功能时也别把它加进去。
 */
@Entity(tableName = "gut_assessment")
data class GutAssessmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val date: String,                  // yyyy-MM-dd
    val score: Int,                    // 原始总分
    val levelCode: String,             // good / fair / watch
    val createdAt: Long = 0L
)

/** 自评档位。阈值只作参考，不作医疗建议 */
data class GutLevel(val code: String, val label: String, val advice: String)

val GutLevels: List<GutLevel> = listOf(
    GutLevel("good", "状态不错", "继续保持现在的饮食与作息节奏"),
    GutLevel("fair", "还可以再调一调", "留意蔬果、全谷物与饮水量 · 作息尽量规律"),
    GutLevel("watch", "值得多留意", "几个方面都可以改善；如果不适持续，建议就医咨询。")
)

fun gutLevelOf(code: String): GutLevel = GutLevels.firstOrNull { it.code == code } ?: GutLevels[1]
