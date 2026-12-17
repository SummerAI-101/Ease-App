package com.healthdiary.app.ui.stool

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.StoolRecordEntity
import com.healthdiary.app.data.entity.stoolColorOf
import com.healthdiary.app.util.DateUtils
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/** 根据实际排便记录自动生成的肠道健康测评摘要 */
data class GutHealthAnalysis(
    val score: Int,
    val levelLabel: String,
    val summary: String,
    val advice: String,
    val windowLabel: String,
    val totalCount: Int,
    val recordedDays: Int,
    val idealShapeCount: Int,
    val hardShapeCount: Int,
    val looseShapeCount: Int,
    val normalColorCount: Int,
    val alertColorLabels: List<String>,
    val avgPerWeek: Float
) {
    val idealShapePercent: Int get() = if (totalCount == 0) 0 else (idealShapeCount * 100f / totalCount).roundToInt()
    val hardShapePercent: Int get() = if (totalCount == 0) 0 else (hardShapeCount * 100f / totalCount).roundToInt()
    val looseShapePercent: Int get() = if (totalCount == 0) 0 else (looseShapeCount * 100f / totalCount).roundToInt()
    val normalColorPercent: Int get() = if (totalCount == 0) 0 else (normalColorCount * 100f / totalCount).roundToInt()
}

/**
 * 纯本地根据排便记录计算肠道健康状态：
 * - 无记录时返回 null（界面显示“无”）；
 * - 优先分析近 30 天记录，若近 30 天无记录但历史有记录则回退到全部历史记录。
 */
internal fun analyzeGutHealth(
    allRecords: List<StoolRecordEntity>,
    todayIso: String = DateUtils.today()
): GutHealthAnalysis? {
    if (allRecords.isEmpty()) return null

    val today = runCatching { LocalDate.parse(todayIso) }.getOrElse { LocalDate.now() }
    val since30 = today.minusDays(29).toString()
    val recent = allRecords.filter { it.date >= since30 }
    val target = if (recent.isNotEmpty()) recent else allRecords
    val windowLabel = if (recent.isNotEmpty()) "近 30 天" else "全部历史记录"

    val total = target.size
    val distinctDates = target.mapNotNull { runCatching { LocalDate.parse(it.date) }.getOrNull() }.distinct().sorted()
    val recordedDays = distinctDates.size

    val idealCount = target.count { it.shapeCode == "s3" || it.shapeCode == "s4" }
    val hardCount = target.count { it.shapeCode == "s1" || it.shapeCode == "s2" }
    val looseCount = target.count { it.shapeCode == "s5" || it.shapeCode == "s6" || it.shapeCode == "s7" }
    val wateryCount = target.count { it.shapeCode == "s6" || it.shapeCode == "s7" }

    val normalColorCount = target.count { stoolColorOf(it.colorCode)?.normal == true }
    val alertColors = target
        .filter { it.colorCode in setOf("red", "black", "pale") }
        .mapNotNull { stoolColorOf(it.colorCode)?.label }
        .distinct()

    val spanDays = if (distinctDates.size >= 2) {
        (ChronoUnit.DAYS.between(distinctDates.first(), distinctDates.last()).toInt() + 1).coerceIn(7, 30)
    } else 7
    val avgPerWeek = total * 7f / spanDays

    // 综合分：形态（50分）+ 颜色（25分）+ 频率稳定（25分）
    val idealRatio = idealCount.toFloat() / total
    val shapeScore = (idealRatio * 50f + (total - idealCount - wateryCount - hardCount).coerceAtLeast(0) * 20f / total)
        .coerceIn(0f, 50f)

    val colorRatio = normalColorCount.toFloat() / total
    var colorScore = colorRatio * 25f
    if (alertColors.isNotEmpty()) colorScore = (colorScore - 10f).coerceAtLeast(0f)

    val freqScore = when {
        avgPerWeek in 3f..14f -> 25f
        avgPerWeek in 2f..3f || avgPerWeek in 14f..21f -> 18f
        else -> 11f
    }

    val finalScore = (shapeScore + colorScore + freqScore).roundToInt().coerceIn(0, 100)

    val levelLabel = when {
        alertColors.isNotEmpty() -> "建议留意颜色异常"
        finalScore >= 80 -> "状态良好"
        finalScore >= 60 -> "总体平稳"
        else -> "需多留意"
    }

    val summary = when {
        alertColors.isNotEmpty() ->
            "记录中出现过${alertColors.joinToString("、")}色，若排除食物或药物染色，建议及时咨询医生。"
        idealRatio >= 0.65f && colorRatio >= 0.8f ->
            "形态多为理想的 3–4 型，颜色平稳，肠道节律整体不错。"
        hardCount > looseCount && hardCount * 2 >= total ->
            "近期偏硬（1–2 型）记录较多，可能与饮水偏少或膳食纤维不足有关。"
        wateryCount * 2 >= total ->
            "近期偏稀（6–7 型）记录较多，建议注意饮食清淡与水分电解质补充。"
        else ->
            "肠道状态存在一定波动，继续记录有助于更准确观察变化规律。"
    }

    val advice = buildList {
        if (alertColors.isNotEmpty()) {
            add("出现${alertColors.joinToString("、")}色便便时，若非火龙果、铁剂、动物血等饮食因素且反复出现，请尽早就医。")
        }
        if (hardCount > 0 && hardCount * 3 >= total) {
            add("每天保证充足饮水，适当增加燕麦、绿叶蔬菜、水果等膳食纤维与轻度活动。")
        }
        if (wateryCount > 0 && wateryCount * 3 >= total) {
            add("减少生冷油腻与刺激性饮食，注意补水；如持续腹泻或伴腹痛请及时就医。")
        }
        if (avgPerWeek < 3f && recordedDays >= 2) {
            add("记录频次偏低，试着养成固定如厕习惯并保持规律作息。")
        }
        if (isEmpty()) {
            add("继续保持规律饮食、充足饮水与适度运动，你的肠道节律表现很稳。")
        }
    }.joinToString(" ")

    return GutHealthAnalysis(
        score = finalScore,
        levelLabel = levelLabel,
        summary = summary,
        advice = advice,
        windowLabel = windowLabel,
        totalCount = total,
        recordedDays = recordedDays,
        idealShapeCount = idealCount,
        hardShapeCount = hardCount,
        looseShapeCount = looseCount,
        normalColorCount = normalColorCount,
        alertColorLabels = alertColors,
        avgPerWeek = avgPerWeek
    )
}

/**
 * 肠道健康测评 ViewModel：完全由本地排便记录实时驱动，无需手动填写问卷。
 */
class GutAssessmentViewModel(container: AppContainer) : ViewModel() {
    val analysis: StateFlow<GutHealthAnalysis?> =
        container.repository.stoolDao.observeAll()
            .map { records -> analyzeGutHealth(records) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
}
