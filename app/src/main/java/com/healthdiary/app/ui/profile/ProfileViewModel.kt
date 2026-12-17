package com.healthdiary.app.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.BodyMetrics
import com.healthdiary.app.data.HealthRepository
import com.healthdiary.app.data.entity.ProfileEntity
import com.healthdiary.app.data.mealplan.observeDailyDiet
import com.healthdiary.app.data.regularCheckinProgress
import kotlinx.coroutines.flow.map
import com.healthdiary.app.util.DateUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ProfileViewModel(private val container: AppContainer) : ViewModel() {

    private val repo: HealthRepository = container.repository
    private val settingsStore = container.settingsStore

    val recentNotes = repo.noteDao.observeRecent(2)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val profile: StateFlow<ProfileEntity?> =
        repo.profileDao.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** 当前身高/体重（最新记录优先，其次档案基线） */
    val metrics: StateFlow<BodyMetrics> =
        repo.currentMetrics.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BodyMetrics(0f, 0f))

    internal val dailyDiet = container.observeDailyDiet(DateUtils.today())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    internal suspend fun saveActivityKcalGoal(kcal: Int) {
        repo.requireEditableRecords()
        settingsStore.setActivityKcalGoal(kcal)
    }

    internal suspend fun saveNickname(name: String, colorId: String) {
        repo.requireEditableRecords()
        settingsStore.setNicknameAppearance(name, colorId)
    }

    val streak: StateFlow<Int> = container.checkinProgress.map { it.current }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val todayLogged: StateFlow<Boolean> = repo.checkinDao.observeByDate(DateUtils.today())
        .map { it?.hasLogged == true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    /** 打卡后的即时提示文案（如「第 5 天，继续保持」） */
    private val _checkInMessage = MutableStateFlow<String?>(null)
    val checkInMessage: StateFlow<String?> = _checkInMessage.asStateFlow()

    /** 手动今日打卡：不要求先记饮食，重复点击幂等 */
    fun checkInToday() {
        if (!repo.canEditRecords()) return
        viewModelScope.launch {
            try {
                repo.checkInToday(DateUtils.today())
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                com.healthdiary.app.ui.components.EaseToast.showError("签到未保存 请重试")
                return@launch
            }
            val days = settingsStore.accountAchievements.first()
                .regularCheckinProgress(repo.checkinDao.getAll(), DateUtils.today()).current
            _checkInMessage.value = "签到成功 · 第 $days 天"
        }
    }

    fun clearCheckInMessage() {
        _checkInMessage.value = null
    }

    /**
     * 保存档案。身高/体重不写为永久固定值：
     * 与当前记录不同时由仓库写为当日身高/体重记录，计算时始终取最新记录。
     */
    fun save(age: Int, gender: String, targetKg: Float, activityLevel: Int, deficit: Int,
             heightCm: Float, weightKg: Float, onResult: (Boolean) -> Unit = {}) {
        if (!repo.canEditRecords()) {
            onResult(false)
            return
        }
        val existing = profile.value
        viewModelScope.launch {
            try {
            repo.saveProfileWithMetrics(
                ProfileEntity(
                    id = 1,
                    heightCm = heightCm,
                    weightKg = weightKg,
                    age = age,
                    gender = gender,
                    targetWeightKg = targetKg,
                    activityLevel = activityLevel,
                    dailyDeficit = deficit,
                    createdAt = existing?.createdAt ?: DateUtils.nowMillis()
                ),
                enteredHeightCm = heightCm,
                enteredWeightKg = weightKg
            )
            onResult(true)
            } catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
            catch (error: Exception) { onResult(false) }
        }
    }


}
