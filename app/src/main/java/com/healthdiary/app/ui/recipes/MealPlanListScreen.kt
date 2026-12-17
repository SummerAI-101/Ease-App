package com.healthdiary.app.ui.recipes

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.mealplan.MealPlan
import com.healthdiary.app.ui.components.EaseFilterChip
import com.healthdiary.app.ui.components.AppTextField
import com.healthdiary.app.ui.components.EaseCard
import com.healthdiary.app.ui.components.EaseIcon as Icon
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import com.healthdiary.app.ui.components.EaseLazyRow as LazyRow
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.ui.navigation.Routes

@Composable
fun MealPlanListScreen(container: AppContainer, navController: NavController) {
    val vm: MealPlanViewModel = viewModel { MealPlanViewModel(container) }
    val plans by vm.plans.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val category by vm.category.collectAsStateWithLifecycle()
    val suggested by vm.recommendedPlan.collectAsStateWithLifecycle()
    val personal by vm.personalPlans.collectAsStateWithLifecycle()
    val featured = suggested.takeIf { query.isBlank() && category == CATEGORY_ALL }
    val visiblePersonal = personal.filter { it.name.contains(query, ignoreCase = true) }
        .takeIf { category == CATEGORY_ALL || category == CATEGORY_PERSONAL }.orEmpty()
    val routineBurn by vm.routineBurn.collectAsStateWithLifecycle()
    var searchOpen by rememberSaveable { mutableStateOf(false) }

    fun open(plan: MealPlan) {
        navController.navigate(Routes.mealPlanDetail(plan.id))
    }

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val navBottom = com.healthdiary.app.ui.components.navigationBarBottomInset()
    com.healthdiary.app.ui.components.SubPageGlassScroll(
        title = "食谱计划",
        onBack = { navController.popBackStack() },
        listState = listState,
        actions = {
            IconButton(onClick = {
                searchOpen = !searchOpen
                if (!searchOpen) vm.setQuery("")
            }) {
                Icon(if (searchOpen) EaseIcons.Close else EaseIcons.Search, if (searchOpen) "关闭搜索" else "搜索食谱")
            }
        }
    ) { topInset ->
        if (vm.catalog == null) {
            Box(Modifier.fillMaxSize().padding(top = topInset), contentAlignment = Alignment.Center) { Text("食谱数据读取失败") }
            return@SubPageGlassScroll
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topInset, bottom = 32.dp + navBottom),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (searchOpen || query.isNotEmpty()) {
                item(key = "mealplan_search") {
                    AppTextField(
                        value = query,
                        onValueChange = vm::setQuery,
                        placeholder = "搜索食谱",
                        leadingIcon = EaseIcons.Search,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                    )
                }
            }
            item(key = "mealplan_categories") {
                LazyRow(
                    contentPadding = PaddingValues(vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    items(vm.categories) { filter ->
                        EaseFilterChip(category == filter, { vm.setCategory(filter) }, label = { Text(filter) })
                    }
                }
            }
            if (category == CATEGORY_PERSONAL || category == CATEGORY_ALL && query.isBlank()) {
                item(key = "custom_plan") {
                    EaseCard(onClick = { navController.navigate(Routes.CUSTOM_MEAL_PLAN) },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(EaseIcons.EditNote, null, tint = MaterialTheme.colorScheme.primary)
                            Column(Modifier.weight(1f)) {
                                Text("自定食谱", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text("选择口味、天数 再逐天换餐", style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            if (featured != null) {
                item(key = "featured_plan") {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("为你推荐", style = MaterialTheme.typography.titleSmall)
                        MealPlanCard(featured, routineBurn) { open(featured) }
                    }
                }
            }
            if (visiblePersonal.isNotEmpty()) {
                if (category == CATEGORY_ALL && query.isBlank()) {
                    item(key = "personal_plans") { Text("我的定制", style = MaterialTheme.typography.titleSmall) }
                }
                items(visiblePersonal, key = { it.id }) { plan ->
                    MealPlanCard(plan, routineBurn) { open(plan) }
                }
            }
            if (featured != null) item(key = "other_plans") { Text("更多食谱", style = MaterialTheme.typography.titleSmall) }
            if (plans.isEmpty() && visiblePersonal.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                        Text(if (category == CATEGORY_PERSONAL && query.isBlank()) "还没有自定食谱" else "没有匹配的食谱",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            items(plans.filterNot { it.id == featured?.id }, key = { it.id }) { plan ->
                MealPlanCard(plan, routineBurn) { open(plan) }
            }
        }
    }
}

@Composable
private fun MealPlanCard(plan: MealPlan, routineBurn: Float?, onClick: () -> Unit) {
    MealPlanBanner(plan, modifier = Modifier.fillMaxWidth(),
        weightEstimate = mealPlanWeightEstimate(routineBurn, plan.avgDaily.kcal, plan.daysCount),
        onClick = onClick)
}
