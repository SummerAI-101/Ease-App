package com.healthdiary.app.ui.intimacy

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.IntimacyRecordEntity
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

/**
 * 亲密记录的月历主页。
 *
 * ⚠️ 这个模块的数据**不进任何 AI 通路**：`DataDigest` 是手写白名单，
 * 里面没有 `intimacyDao`，加新功能时也别往里加。
 */
class IntimacyCalendarViewModel(container: AppContainer) : ViewModel() {
    private val repo = container.repository

    private val _monthAnchor = MutableStateFlow(DateUtils.startOfMonth())
    val monthAnchor: StateFlow<String> = _monthAnchor.asStateFlow()

    private val _selectedDate = MutableStateFlow<String?>(null)
    val selectedDate: StateFlow<String?> = _selectedDate.asStateFlow()

    /** 当月「哪天有记录、各几条」 */
    val dayCounts: StateFlow<Map<String, Int>> =
        _monthAnchor
            .flatMapLatest { m ->
                repo.intimacyDao.observeDayCounts(
                    m,
                    DateUtils.addDays(m, DateUtils.daysInMonth(m) - 1)
                )
            }
            .map { list -> list.associate { it.date to it.count } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val selectedRecords: StateFlow<List<IntimacyRecordEntity>> =
        _selectedDate
            .flatMapLatest { d ->
                if (d == null) flowOf(emptyList()) else repo.intimacyDao.observeByDate(d)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setMonth(anchor: String) {
        _monthAnchor.value = anchor
        _selectedDate.value = null
    }

    fun toggleDate(date: String) {
        _selectedDate.value = if (_selectedDate.value == date) null else date
    }

    fun update(record: IntimacyRecordEntity, photoChanged: Boolean, photo: ByteArray?, onResult: (Boolean) -> Unit) {
        if (!repo.canEditRecords()) { onResult(false); return }
        viewModelScope.launch {
            try { repo.updateIntimacy(record, photoChanged, photo); onResult(true) }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { onResult(false) }
        }
    }

    fun delete(record: IntimacyRecordEntity) {
        if (!repo.canEditRecords()) return
        // 走仓库而不是直接 intimacyDao.delete：删除要留下同步墓碑（同喝水页的注释）
        viewModelScope.launch { repo.deleteIntimacy(record) }
    }
}
