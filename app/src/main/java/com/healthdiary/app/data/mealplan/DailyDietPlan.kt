package com.healthdiary.app.data.mealplan

import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.fasting.EatingWindow
import com.healthdiary.app.data.fasting.planTimes
import com.healthdiary.app.util.Calculations
import com.healthdiary.app.util.Format
import com.healthdiary.app.util.MealPlan as MealTimes
import com.healthdiary.app.util.MealSlot
import com.healthdiary.app.util.MealSlotPlan
import com.healthdiary.app.util.MealType
import com.healthdiary.app.util.PlanMealSuggestions
import com.healthdiary.app.util.recommend.RecommendPrefs
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

data class DailyDietRecipe(val id: String, val title: String, val dayIndex: Int, val totals: Macro)

data class DailyDietPlan(
    val targetKcal: Float,
    val meals: List<MealSlotPlan>,
    val mealTimes: Map<String, String>,
    val eatingWindowEnabled: Boolean,
    val recipe: DailyDietRecipe?
) {
    val macroGoals: Macro
        get() = recipe?.totals ?: Calculations.macroGoals(targetKcal).let { (protein, carb, fat) ->
            Macro(targetKcal, protein, carb, fat)
        }
}

/** The plan, assessment and profile all read the same dated diet plan. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun AppContainer.observeDailyDiet(date: String): Flow<DailyDietPlan> {
    val settings = settingsStore
    val recipe = combine(repository.mealPlanTargetDao.observe(date), settings.customMealPlans.distinctUntilChanged()) { reference, custom ->
        reference ?: return@combine null
        val plan = if (reference.planId.startsWith("custom-")) {
            val saved = savedCustomMenus(custom).firstOrNull { it.id == reference.planId }
            saved?.let { MealPlanCatalogLoader.load(appContext)?.buildCustomMealPlan(it) }
        } else {
            MealPlanCatalogLoader.findPlan(appContext, reference.planId)
        }
        plan?.let { scheduledRecipeDay(it, reference.startDate, date) }
    }.flowOn(Dispatchers.IO)
    val timeSettings = combine(
        settings.planMealTimesFlow.distinctUntilChanged(),
        settings.localOwner.distinctUntilChanged().flatMapLatest(eatingWindow::observe)
    ) { times, window -> times to window }
    val fallbackTarget = energy.observe(date).map { if (it.ready) it.targetIntake else 0f }.distinctUntilChanged()
    return combine(
        recipe,
        fallbackTarget,
        timeSettings,
        settings.planTodayFlow.distinctUntilChanged(),
        settings.recommendPrefs.distinctUntilChanged()
    ) { scheduled, fallbackKcal, (times, window), today, prefs ->
        val variant = if (today.date == date) today.mealVariant else 0
        dailyDietPlan(scheduled, fallbackKcal, times, window, variant, prefs)
    }.distinctUntilChanged()
}

internal data class ScheduledRecipeDay(val id: String, val name: String, val day: MealPlanDay)

internal fun scheduledRecipeDay(plan: MealPlan, startDate: String, date: String): ScheduledRecipeDay? {
    val dayIndex = runCatching { ChronoUnit.DAYS.between(LocalDate.parse(startDate), LocalDate.parse(date)) + 1 }
        .getOrNull() ?: return null
    val day = plan.dayList.firstOrNull { it.day.toLong() == dayIndex } ?: return null
    return ScheduledRecipeDay(plan.id, plan.name, day)
}

internal fun dailyDietPlan(
    scheduled: ScheduledRecipeDay?,
    fallbackKcal: Float,
    savedTimes: Map<String, String>,
    window: EatingWindow,
    variant: Int,
    prefs: RecommendPrefs
): DailyDietPlan {
    val times = window.planTimes(savedTimes)
    val recipe = scheduled?.let { DailyDietRecipe(it.id, "${it.name} · 第 ${it.day.day} 天", it.day.day, it.day.totals) }
    val target = recipe?.totals?.kcal ?: fallbackKcal
    val meals = scheduled?.day?.meals?.mapNotNull { meal ->
        val slot = if (meal.type == MealType.SNACK) MealSlot.BEDTIME else MealSlot.of(meal.type)
        slot?.let {
            MealSlotPlan(
                slot = it,
                time = MealTimes.timeOf(times, it),
                kcal = meal.kcal.roundToInt(),
                suggestion = meal.items.joinToString("、") { item -> "${item.food} ${Format.grams(item.grams)} g" },
                dishName = meal.name
            )
        }
    } ?: PlanMealSuggestions.meals(target, times, variant, prefs)
    val start = if (window.enabled) window.startMinute else 0
    val inTimeOrder = meals.sortedBy { meal ->
        val minutes = meal.time.substringBefore(':').toInt() * 60 + meal.time.substringAfter(':').toInt()
        Math.floorMod(minutes - start, 1440)
    }
    return DailyDietPlan(target, inTimeOrder, times, window.enabled, recipe)
}
