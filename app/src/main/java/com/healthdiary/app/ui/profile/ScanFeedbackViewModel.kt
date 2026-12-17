package com.healthdiary.app.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 一个食物名的反馈汇总 */
data class ScanFeedbackGroup(
    val name: String,
    val count: Int,
    /** 原因 → 次数 */
    val reasons: Map<String, Int>,
    /** 曾命中过的库内条目（用于区分「库里没有」还是「认错了条目」） */
    val matchedName: String?,
    /** 出错时用过的模型 */
    val models: List<String>
)

class ScanFeedbackViewModel(private val container: AppContainer) : ViewModel() {

    private val repo = container.repository

    private val _all = MutableStateFlow(emptyList<com.healthdiary.app.data.entity.ScanFeedbackEntity>())

    val total: StateFlow<Int> = _all.map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    /** 按「识别出的名字」分组，出错多的排前面 */
    val groups: StateFlow<List<ScanFeedbackGroup>> = _all
        .map { list ->
            list.groupBy { it.recognizedName.trim() }
                .mapNotNull { (name, rows) ->
                    if (name.isEmpty()) return@mapNotNull null
                    ScanFeedbackGroup(
                        name = name,
                        count = rows.size,
                        reasons = rows.groupingBy { it.reason }.eachCount(),
                        matchedName = rows.firstNotNullOfOrNull { it.matchedName?.takeIf { m -> m.isNotBlank() } },
                        models = rows.mapNotNull { it.model?.takeIf { m -> m.isNotBlank() } }.distinct()
                    )
                }
                .sortedWith(compareByDescending<ScanFeedbackGroup> { it.count }.thenBy { it.name })
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            runCatching { repo.scanFeedbackDao.observeAll().collect { _all.value = it } }
        }
    }

    fun clearAll() {
        viewModelScope.launch { runCatching { repo.scanFeedbackDao.clearAll() } }
    }
}
