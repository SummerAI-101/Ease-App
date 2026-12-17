package com.healthdiary.app.ui.agenda

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.AgendaDaySummary
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.agendaWeekFlow
import com.healthdiary.app.util.DateUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/**
 * 「本周安排」：从今天起的 7 天，每天有几件**用户自己安排**的事。
 *
 * 这一页刻意**不做日历**：月历格子上写不下「哪一天比较忙」，
 * 一列日期 + 一个条数反而一眼就能扫出来。
 *
 * 没有 `AgendaSeeder`：这一页不落库，只有用户点进某一天时才会补插那一天的自动项
 * （见 `agendaWeekFlow` 的说明——未来那些天还没被打开过，表里本来就没有它们的行）。
 */
class AgendaWeekViewModel(container: AppContainer) : ViewModel() {

    private val anchor = MutableStateFlow(DateUtils.today())

    val days: StateFlow<List<AgendaDaySummary>> =
        agendaWeekFlow(container.repository, container.settingsStore, anchor)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
}
