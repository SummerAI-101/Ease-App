package com.healthdiary.app.ui.stool

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.StoolRecordEntity
import com.healthdiary.app.util.DateUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class StoolCalendarViewModel(container: AppContainer) : ViewModel() {
    private val repo = container.repository

    private val _monthAnchor = MutableStateFlow(DateUtils.startOfMonth())
    val monthAnchor: StateFlow<String> = _monthAnchor.asStateFlow()

    /** 选中查看的日期；null = 没有选中任何一天（详情区收起） */
    private val _selectedDate = MutableStateFlow<String?>(null)
    val selectedDate: StateFlow<String?> = _selectedDate.asStateFlow()

    /** 当月「哪天有记录、各几条」，日历上打点用 */
    val dayCounts: StateFlow<Map<String, Int>> =
        _monthAnchor
            .flatMapLatest { m ->
                repo.stoolDao.observeDayCounts(
                    m,
                    DateUtils.addDays(m, DateUtils.daysInMonth(m) - 1)
                )
            }
            .map { list -> list.associate { it.date to it.count } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    /** 选中日的记录。没选日期时直接给空列表，不用起一个 Room flow */
    val selectedRecords: StateFlow<List<StoolRecordEntity>> =
        _selectedDate
            .flatMapLatest { d ->
                if (d == null) flowOf(emptyList()) else repo.stoolDao.observeByDate(d)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 根据实际排便记录自动推算的肠道健康测评（无记录则为 null） */
    val gutAnalysis: StateFlow<GutHealthAnalysis?> =
        repo.stoolDao.observeAll()
            .map { analyzeGutHealth(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** 换月：顺手清掉选中日（它多半已经不在这个月里了） */
    fun setMonth(anchor: String) {
        _monthAnchor.value = anchor
        _selectedDate.value = null
    }

    /** 再点一次同一天 = 收起 */
    fun toggleDate(date: String) {
        _selectedDate.value = if (_selectedDate.value == date) null else date
    }

    // 走仓库：删除要留下同步墓碑，直接调 DAO 云端不会知道
    fun delete(record: StoolRecordEntity) {
        if (!repo.canEditRecords()) return
        viewModelScope.launch { repo.deleteStool(record) }
    }
}
