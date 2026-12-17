package com.healthdiary.app.ui.agenda

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.agendaFlow
import com.healthdiary.app.util.AgendaEntry
import com.healthdiary.app.util.DateUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn

/**
 * 首页「今日行程」**自己的**那一天的行程。
 *
 * ## 为什么要单独一个 ViewModel
 *
 * 首页整体有一个「正在看哪一天」的日期（`HomeViewModel.date`），它同时驱动
 * 今日摄入、热量缺口、三餐、减重进度…… 而「今日行程」这一块需要能**单独翻到别的日子**
 * ——用户想看看昨天做了什么，但不该因此把首页上所有数字都换成昨天的。
 *
 * 所以这一块的数据源必须和首页那份**分开**：这里有自己的 `_date`，
 * 只喂给自己那条 `agendaFlow`。首页的日期一个字节都没动。
 *
 * ⚠️ 用的是**全 App 同一份** [agendaFlow] —— 完成状态、补插、活跃项过滤
 * 都走那一套，所以「在别处勾掉一条，这里也会跟着变」这件事照样成立。
 */
class AgendaDayViewModel(container: AppContainer) : ViewModel() {

    private val _date = MutableStateFlow(DateUtils.today())

    /** 这一块正在看哪一天。默认今天 */
    val date: StateFlow<String> = _date.asStateFlow()

    val entries: StateFlow<List<AgendaEntry>> =
        agendaFlow(container.repository, container.settingsStore, _date)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setDate(d: String) {
        _date.value = d
    }
}
