package com.healthdiary.app.ui.stool

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.StoolRecordEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 添加便便记录。
 *
 * `saving` / `saved` 是**真实状态**：由 `repo.recordStool` 这个挂起写入驱动，
 * 不是加个 `delay` 演出来的。`SaveButton` 的三态就靠这两个值——
 * 假延时会让「保存中」在写入其实已经失败时也照转不误。
 */
class StoolAddViewModel(container: AppContainer, private val date: String) : ViewModel() {
    private val repo = container.repository

    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving.asStateFlow()

    private val _saved = MutableStateFlow(false)
    val saved: StateFlow<Boolean> = _saved.asStateFlow()

    /** 写入失败时的提示（成功后由界面延时返回，不需要这个） */
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    fun save(colorCode: String, shapeCode: String, timeHhmm: String) {
        if (!repo.canEditRecords()) return
        if (_saving.value || _saved.value) return
        viewModelScope.launch {
            _saving.value = true
            val result = runCatching {
                repo.recordStool(
                    StoolRecordEntity(
                        date = date,
                        colorCode = colorCode,
                        shapeCode = shapeCode,
                        timeHhmm = timeHhmm
                    )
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
