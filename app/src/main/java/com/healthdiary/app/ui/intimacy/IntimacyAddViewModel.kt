package com.healthdiary.app.ui.intimacy

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.IntimacyRecordEntity
import com.healthdiary.app.data.entity.encodeIntimacyTags
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 记录一次亲密行为。
 *
 * ⚠️ 数据只写本机 Room；`repo.recordIntimacy` 不参与任何 AI 流程。
 * `saving` / `saved` 由真实的挂起写入驱动，供 `SaveButton` 的三态使用。
 */
class IntimacyAddViewModel(container: AppContainer, private val date: String) : ViewModel() {
    private val repo = container.repository

    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving.asStateFlow()

    private val _saved = MutableStateFlow(false)
    val saved: StateFlow<Boolean> = _saved.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    fun save(
        protectionCode: Int,
        durationCode: String,
        feelingCode: String,
        note: String?,
        date: String = this.date,
        photo: ByteArray? = null,
        tags: Collection<String> = emptyList()
    ) {
        if (!repo.canEditRecords()) return
        if (_saving.value || _saved.value) return
        viewModelScope.launch {
            _saving.value = true
            val result = runCatching {
                repo.recordIntimacy(
                    IntimacyRecordEntity(
                        date = date,
                        // 0 = 双人未采取，1 = 双人已采取，2 = 单人自慰
                        protection = protectionCode.coerceIn(0, 2),
                        durationCode = durationCode,
                        feelingCode = feelingCode,
                        // 空备注存 null，不存空串——查询/展示时少一种要判的边界
                        note = note?.trim()?.takeIf { it.isNotEmpty() },
                        tags = encodeIntimacyTags(tags)
                    ), photo
                )
            }
            _saving.value = false
            result.onSuccess { _saved.value = true }
                .onFailure { _error.value = it.message ?: "保存失败 · 请重试" }
        }
    }

    fun dismissError() {
        _error.value = null
    }
}
