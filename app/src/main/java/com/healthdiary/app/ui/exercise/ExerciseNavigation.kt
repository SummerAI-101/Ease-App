package com.healthdiary.app.ui.exercise

import androidx.navigation.NavController
import com.healthdiary.app.ui.navigation.Routes
import kotlinx.coroutines.flow.MutableStateFlow

object ExerciseNavigation {
    val pendingDate = MutableStateFlow<String?>(null)
}

/** A normal child page: Back returns to the plan that opened it. */
fun NavController.navigateToExercisePlan() {
    navigate(Routes.EXERCISE_PLANS) { launchSingleTop = true }
}
