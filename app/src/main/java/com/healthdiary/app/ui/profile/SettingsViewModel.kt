package com.healthdiary.app.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.SettingsStore
import com.healthdiary.app.ui.theme.AppTheme
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val container: AppContainer) : ViewModel() {
    private val repo = container.repository
    private val settings = container.settingsStore

    val themeMode: StateFlow<String> =
        settings.themeMode.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsStore.ThemeMode.SYSTEM)

    val themeId: StateFlow<String> =
        settings.themeId.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppTheme.DEFAULT_ID)

    val waterGoal: StateFlow<Int> =
        settings.waterGoalMl.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 2000)

    val bgTexture: StateFlow<String> =
        settings.bgTexture.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "none")

    /** 「AI 建议」开关（默认开） */
    val aiAdvice: StateFlow<Boolean> =
        settings.aiAdvice.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    /** 「拍照识别」开关（默认开，与 AI 建议互相独立） */
    val photoScan: StateFlow<Boolean> =
        settings.photoScan.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)


    /** 「进入隐私模块需要验证」开关 · 亲密记录（默认关） */
    val lockIntimacy: StateFlow<Boolean> =
        settings.lockIntimacy.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    /** 周期记录的进入验证开关（默认关）。与亲密记录独立 */
    val lockPeriod: StateFlow<Boolean> =
        settings.lockPeriod.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    /** 是否让「当前在经期」参与 AI 反馈措辞（默认关，关着时零外发） */
    val periodInAi: StateFlow<Boolean> =
        settings.periodInAi.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun setThemeMode(mode: String) {
        viewModelScope.launch { settings.setThemeMode(mode) }
    }

    fun setAiAdvice(enabled: Boolean) {
        viewModelScope.launch { settings.setAiAdvice(enabled) }
    }

    fun setPhotoScan(enabled: Boolean) {
        viewModelScope.launch { settings.setPhotoScan(enabled) }
    }

    fun setLockIntimacy(enabled: Boolean) {
        viewModelScope.launch { settings.setLockIntimacy(enabled) }
    }

    fun setLockPeriod(enabled: Boolean) {
        viewModelScope.launch { settings.setLockPeriod(enabled) }
    }

    fun setPeriodInAi(enabled: Boolean) {
        viewModelScope.launch { settings.setPeriodInAi(enabled) }
    }

    /** 液态玻璃主题的实时模糊开关（关掉 = 降级成半透明叠加，省 GPU） */
    val glassBlur: StateFlow<Boolean> =
        settings.glassBlur.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    fun setGlassBlur(enabled: Boolean) {
        viewModelScope.launch { settings.setGlassBlur(enabled) }
    }

    fun setThemeId(id: String) {
        viewModelScope.launch {
            settings.setThemeId(id)
        }
    }

    fun setWaterGoal(ml: Int) {
        viewModelScope.launch { settings.setWaterGoal(ml) }
    }

    fun setBgTexture(id: String) {
        viewModelScope.launch { settings.setBgTexture(id) }
    }

    fun resetAllData() {
        viewModelScope.launch { repo.clearAllData() }
    }
}
