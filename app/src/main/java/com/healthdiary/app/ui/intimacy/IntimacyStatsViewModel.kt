package com.healthdiary.app.ui.intimacy

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.IntimacyRecordEntity
import com.healthdiary.app.util.DateUtils
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

internal data class IntimacyRangeRecords(val days: Int, val records: List<IntimacyRecordEntity>)

class IntimacyStatsViewModel(container: AppContainer) : ViewModel() {
    private val repo = container.repository

    /** 30 天 / 90 天 */
    private val _rangeDays = MutableStateFlow(30)
    val rangeDays: StateFlow<Int> = _rangeDays.asStateFlow()

    private val today = DateUtils.today()
    private val monthStart = DateUtils.startOfMonth(today)
    private val monthEnd = DateUtils.addDays(monthStart, DateUtils.daysInMonth(monthStart) - 1)

    @OptIn(ExperimentalCoroutinesApi::class)
    internal val rangeRecords: StateFlow<IntimacyRangeRecords?> = _rangeDays.flatMapLatest { days ->
        val start = DateUtils.addDays(today, -(days - 1))
        repo.intimacyDao.observeByRange(start, today).map { IntimacyRangeRecords(days, it) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** 本月总次数（和上面的区间无关，固定按自然月算） */
    val monthCount: StateFlow<Int> =
        repo.intimacyDao.observeCountByRange(monthStart, monthEnd)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    fun setRangeDays(days: Int) {
        _rangeDays.value = days
    }
}
