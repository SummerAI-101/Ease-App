package com.healthdiary.app.ui.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.diet.DietScreen
import com.healthdiary.app.ui.exercise.ExerciseScreen
import com.healthdiary.app.ui.exercise.ExercisePlansScreen

internal fun NavGraphBuilder.recordReviewRoutes(container: AppContainer, nav: NavController) {
    exclusiveComposable(nav, Routes.DIET_REVIEW) { DietScreen(container, nav, showBack = true) }
    exclusiveComposable(nav, Routes.EXERCISE_REVIEW) { ExerciseScreen(container, nav, showBack = true) }
    exclusiveComposable(nav, Routes.EXERCISE_PLANS) { ExercisePlansScreen(container, nav) }
}
