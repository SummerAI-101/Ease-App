package com.healthdiary.app.ui.assessment

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.BodyMetrics
import com.healthdiary.app.data.HealthRepository
import com.healthdiary.app.data.entity.ExerciseRecordEntity
import com.healthdiary.app.data.entity.FoodRecordEntity
import com.healthdiary.app.data.mealplan.observeDailyDiet
import com.healthdiary.app.util.DateUtils
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class DailyAssessmentViewModel(container: AppContainer) : ViewModel() {

    private val repo: HealthRepository = container.repository

    private val today = DateUtils.today()

    val dailyDiet = container.observeDailyDiet(today)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val deficitTarget = container.energy.deficitTarget
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val metrics: StateFlow<BodyMetrics> =
        repo.currentMetrics.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BodyMetrics(0f, 0f))

    val todayFoods: StateFlow<List<FoodRecordEntity>> =
        repo.foodRecordDao.observeByDate(today).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val waterTotal: StateFlow<Int?> = repo.waterDao.observeTotalByDate(today).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val todayExercises: StateFlow<List<ExerciseRecordEntity>> =
        repo.exerciseDao.observeByDate(today).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
}
