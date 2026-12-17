package com.healthdiary.app.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.healthdiary.app.data.sync.newSyncId
import com.healthdiary.app.data.sync.nowMs
import org.json.JSONArray
import org.json.JSONObject

/**
 * 体检报告与化验单档案：支持拍照/选图存底、小易 AI 提取结构化指标并跨年对比趋势。
 */
@Entity(
    tableName = "medical_exam_record",
    indices = [Index(value = ["date"])]
)
data class MedicalExamRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    /** 检查日期 yyyy-MM-dd */
    val date: String,
    /** 报告名称（如「2026 年度体检」「肝肾功+血脂」） */
    val title: String,
    /** 机构 / 医院 */
    val hospital: String = "",
    /** 报告分类：general / blood / imaging / specialty */
    val category: String = MedicalExamCategory.GENERAL.code,
    /** 本地照片文件名（存于 filesDir/exam_photos/，可空） */
    val imagePath: String = "",
    /** 小易摘要或个人结论 */
    val summary: String = "",
    /** 结构化指标 JSON 数组，见 [MedicalExamItem] */
    val itemsJson: String = "[]",
    /** 异常项数量（偏高/偏低） */
    val abnormalCount: Int = 0,
    /** 备注 */
    val note: String = "",
    val createdAt: Long = 0L,
    @ColumnInfo(defaultValue = "''") val uid: String = newSyncId(),
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = nowMs()
)

enum class MedicalExamCategory(val code: String, val label: String) {
    GENERAL("general", "综合体检"),
    BLOOD("blood", "血检生化"),
    IMAGING("imaging", "影像超声"),
    SPECIALTY("specialty", "专项复查");

    companion object {
        fun of(code: String): MedicalExamCategory =
            entries.firstOrNull { it.code == code } ?: GENERAL
    }
}

enum class ExamIndicatorFlag(val code: String, val label: String) {
    NORMAL("normal", "正常"),
    HIGH("high", "偏高"),
    LOW("low", "偏低"),
    ATTENTION("attention", "需关注");

    companion object {
        fun of(code: String?): ExamIndicatorFlag = when (code?.trim()?.lowercase()) {
            "high", "up", "↑", "偏高", "阳性" -> HIGH
            "low", "down", "↓", "偏低" -> LOW
            "attention", "abnormal", "异常", "需关注" -> ATTENTION
            else -> NORMAL
        }
    }
}

data class MedicalExamItem(
    val name: String,
    val value: String,
    val unit: String = "",
    val refRange: String = "",
    val flag: ExamIndicatorFlag = ExamIndicatorFlag.NORMAL
) {
    val numericValue: Double?
        get() = Regex("""-?\d+(?:\.\d+)?""").find(value)?.value?.toDoubleOrNull()

    val isAbnormal: Boolean
        get() = flag != ExamIndicatorFlag.NORMAL
}

object MedicalExamCodec {
    fun encode(items: List<MedicalExamItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            if (item.name.isBlank()) return@forEach
            arr.put(
                JSONObject().apply {
                    put("name", item.name.trim())
                    put("value", item.value.trim())
                    put("unit", item.unit.trim())
                    put("refRange", item.refRange.trim())
                    put("flag", item.flag.code)
                }
            )
        }
        return arr.toString()
    }

    fun decode(json: String?): List<MedicalExamItem> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val name = obj.optString("name").trim()
                    if (name.isEmpty()) continue
                    add(
                        MedicalExamItem(
                            name = name,
                            value = obj.optString("value").trim(),
                            unit = obj.optString("unit").trim(),
                            refRange = obj.optString("refRange").trim(),
                            flag = ExamIndicatorFlag.of(obj.optString("flag"))
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
