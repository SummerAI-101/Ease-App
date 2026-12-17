package com.healthdiary.app.ui.period

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.dao.PeriodSymptomRow
import com.healthdiary.app.data.entity.PeriodRecordEntity
import com.healthdiary.app.data.entity.PeriodSymptomEntity
import com.healthdiary.app.util.period.CycleStats
import com.healthdiary.app.util.period.PeriodPredictor
import com.healthdiary.app.util.period.PeriodSpan
import com.healthdiary.app.util.period.PeriodTrend
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlin.math.roundToInt

/**
 * 某个症状的「周期出现率」。
 *
 * 分母刻意是**周期数**而不是记录天数：「80% 的周期里出现痛经」和
 * 「80% 的经期天里出现痛经」是两个完全不同的结论，前者才是用户想知道的。
 */
data class SymptomFrequency(
    val name: String,
    val cyclesWithSymptom: Int,
    val totalCycles: Int
) {
    val percent: Int
        get() = if (totalCycles == 0) 0 else (cyclesWithSymptom * 100.0 / totalCycles).roundToInt()
}

data class PeriodStatsUiState(
    val stats: CycleStats? = null,
    val trend: PeriodTrend = PeriodTrend.UNKNOWN,
    /** 最近几次经期，倒序（最近的在前），统计页的趋势区用它 */
    val recentSpans: List<PeriodSpan> = emptyList(),
    val symptomFrequencies: List<SymptomFrequency> = emptyList(),
    val totalRecordDays: Int = 0
)

/**
 * 周期记录的统计页。
 *
 * 所有数字都在 Kotlin 侧算好（`PeriodPredictor` 是纯函数、有单测），
 * 页面只负责显示——同项目里「聚合数字一律在本地算」的一贯做法。
 */
class PeriodStatsViewModel(container: AppContainer) : ViewModel() {
    private val repo = container.repository

    val uiState: StateFlow<PeriodStatsUiState> =
        combine(
            repo.periodRecordDao.observeAll(),
            repo.periodRecordSymptomDao.observeAllRows(),
            repo.periodSymptomDao.observeAll()
        ) { records, symptomRows, symptoms ->
            buildStats(records, symptomRows, symptoms)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PeriodStatsUiState())

    private fun buildStats(
        records: List<PeriodRecordEntity>,
        symptomRows: List<PeriodSymptomRow>,
        symptoms: List<PeriodSymptomEntity>
    ): PeriodStatsUiState {
        val dates = records.map { it.date }
        val spans = PeriodPredictor.groupIntoSpans(dates)
        val stats = PeriodPredictor.cycleStats(spans)

        // 症状频率。分母 = 段数（= 有几次经期），不是天数
        val symptomIdsByDate = symptomRows.groupBy({ it.date }, { it.symptomId })
        val nameById = symptoms.associate { it.id to it.name }
        val cyclesWithSymptom = mutableMapOf<Long, Int>()

        spans.forEach { span ->
            // 只遍历「当天有勾症状」的日期，不是整段日期——
            // 一天最多几十个键，全量日期则可能上千
            val idsInSpan = symptomIdsByDate
                .filterKeys { it >= span.start && it <= span.end }
                .values
                .flatten()
                .toSet()
            idsInSpan.forEach { id -> cyclesWithSymptom[id] = (cyclesWithSymptom[id] ?: 0) + 1 }
        }

        val frequencies = cyclesWithSymptom.entries
            .mapNotNull { (id, count) ->
                nameById[id]?.let { name ->
                    SymptomFrequency(name, count, spans.size)
                }
            }
            .sortedWith(compareByDescending<SymptomFrequency> { it.percent }.thenBy { it.name })

        return PeriodStatsUiState(
            stats = if (stats.spans.isEmpty()) null else stats,
            trend = PeriodPredictor.trendOf(stats.cycleLengths),
            recentSpans = spans.takeLast(RECENT_SPAN_COUNT).reversed(),
            symptomFrequencies = frequencies,
            totalRecordDays = dates.size
        )
    }

    private companion object {
        /** 趋势区最多列最近几次经期 */
        const val RECENT_SPAN_COUNT = 6
    }
}
