package com.healthdiary.app.ui.recipes

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.mealplan.*
import com.healthdiary.app.ui.components.AppTextField
import com.healthdiary.app.ui.components.EaseCard
import com.healthdiary.app.ui.components.EaseFilterChip
import com.healthdiary.app.ui.components.EaseIcon as Icon
import com.healthdiary.app.ui.components.EasePrimaryButton
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format
import com.healthdiary.app.util.MealType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

private val mealLabels = mapOf(
    MealType.BREAKFAST to "早餐", MealType.LUNCH to "午餐", MealType.DINNER to "晚餐", MealType.SNACK to "加餐"
)

@Composable
internal fun CustomMealPlanScreen(container: AppContainer, navController: NavController) {
    val colors = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val readOnly by container.readOnly.collectAsStateWithLifecycle()
    val catalog by produceState<MealPlanCatalog?>(null, container) {
        value = withContext(Dispatchers.IO) { MealPlanCatalogLoader.load(container.appContext) }
    }
    var page by rememberSaveable { mutableIntStateOf(0) }
    var days by rememberSaveable { mutableIntStateOf(7) }
    var currentDay by rememberSaveable { mutableIntStateOf(0) }
    var preferences by rememberSaveable { mutableStateOf(arrayListOf(MenuPreference.BALANCED.name)) }
    var restrictions by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var otherRestrictions by rememberSaveable { mutableStateOf("") }
    var useHistory by rememberSaveable { mutableStateOf(false) }
    var menuName by rememberSaveable { mutableStateOf("") }
    var history by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var selected by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var options by remember { mutableStateOf<Map<String, List<CustomMealChoice>>>(emptyMap()) }
    val draftId = rememberSaveable { "custom-" + UUID.randomUUID().toString() }
    val name = menuName.trim().ifBlank { "我的${days}天食谱" }
    val currentCatalog = catalog
    val draft = remember(currentCatalog, selected, name) {
        if (selected.isEmpty()) null else currentCatalog?.buildCustomMealPlan(SavedCustomMenu(draftId, name, selected))
    }

    suspend fun makeOptions(c: MealPlanCatalog, records: List<String>): Map<String, List<CustomMealChoice>> =
        withContext(Dispatchers.Default) {
            c.customMealOptions(preferences.map(MenuPreference::valueOf).toSet(),
                restrictions.map(MenuRestriction::valueOf).toSet(),
                otherRestrictions.split(Regex("[,，、；;\\s]+")).filter(String::isNotBlank), records)
        }
    LaunchedEffect(page, currentCatalog) {
        if (page == 3 && options.isEmpty() && currentCatalog != null) options = makeOptions(currentCatalog, history)
    }

    fun back() {
        if (busy) return
        focus.clearFocus()
        error = null
        if (page == 0) navController.popBackStack() else page--
    }
    BackHandler { back() }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        SubTopBar("自定食谱", onBack = ::back)
        CustomMenuSteps(page, Modifier.padding(start = 17.dp, end = 17.dp, bottom = 5.dp))
        key(page) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 17.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val heading = listOf("你想怎么吃？", "要避开哪些食材？", "这份食谱怎么安排？", name)[page]
                Text(heading, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                when (page) {
                    0 -> {
                        Text("可以选几种适合你平时的吃法", style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant)
                        MenuChoiceGrid(MenuPreference.entries, label = { it.label }, selected = { it.name in preferences }) {
                            preferences = toggle(preferences, it.name)
                        }
                        EaseCard(modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                            Text("计划天数", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(3, 7, 14).forEach { period ->
                                    EaseFilterChip(days == period, { days = period },
                                        { Text("${period} 天", Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
                                        modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                    1 -> {
                        Text("把过敏或不吃的食材选出来", style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant)
                        MenuChoiceGrid(MenuRestriction.entries, label = { it.label }, selected = { it.name in restrictions }) {
                            restrictions = toggle(restrictions, it.name)
                        }
                        EaseCard(contentPadding = PaddingValues(14.dp)) {
                            Text("还有其他忌口？", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            AppTextField(otherRestrictions, { otherRestrictions = it.take(100) }, "例如香菜、洋葱",
                                Modifier.fillMaxWidth().padding(top = 7.dp))
                        }
                    }
                    2 -> {
                        MenuChoiceTile("按已选偏好来", !useHistory, Modifier.fillMaxWidth(),
                            detail = "按刚才选的口味和忌口排菜单") { useHistory = false }
                        MenuChoiceTile("参考我的饮食记录", useHistory, Modifier.fillMaxWidth(),
                            detail = "结合近 7 天记过的食物挑选菜单") { useHistory = true }
                        EaseCard(contentPadding = PaddingValues(14.dp)) {
                            Text("食谱名称", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
                            AppTextField(menuName, { menuName = it.take(32) }, "我的${days}天食谱",
                                Modifier.fillMaxWidth().padding(top = 7.dp))
                        }
                    }
                    else -> {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            (0 until days).forEach { day ->
                                EaseFilterChip(day == currentDay, { currentDay = day }, { Text("第${day + 1}天") })
                            }
                        }
                        draft?.dayList?.getOrNull(currentDay)?.let { day ->
                            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp))
                                .background(colors.primaryContainer).padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("第 ${currentDay + 1} 天 · 四餐", color = colors.onPrimaryContainer,
                                    style = MaterialTheme.typography.titleSmall)
                                Text("约 ${Format.kcalGrouped(day.totals.kcal)} 大卡", color = colors.onPrimaryContainer,
                                    style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            }
                            day.meals.forEachIndexed { slot, meal ->
                                val candidates = options[meal.type].orEmpty()
                                EaseCard(contentPadding = PaddingValues(horizontal = 13.dp, vertical = 9.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp))
                                            .background(colors.secondaryContainer), contentAlignment = Alignment.Center) {
                                            Icon(EaseIcons.Restaurant, null, Modifier.size(17.dp), tint = colors.onSecondaryContainer)
                                        }
                                        Column(Modifier.weight(1f)) {
                                            Text(mealLabels[meal.type].orEmpty(), color = colors.primary,
                                                style = MaterialTheme.typography.labelMedium)
                                            Text(meal.name, Modifier.padding(top = 3.dp), style = MaterialTheme.typography.titleSmall)
                                            Text("${Format.kcalGrouped(meal.kcal)} 大卡", Modifier.padding(top = 3.dp),
                                                color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                                        }
                                        TextButton(enabled = candidates.size > 1, onClick = {
                                            val index = currentDay * 4 + slot
                                            val match = candidates.indexOfFirst { it.key == selected[index] }
                                            selected = ArrayList(selected).apply {
                                                this[index] = candidates[(match + 1) % candidates.size].key
                                            }
                                        }) { Text("换餐") }
                                    }
                                }
                            }
                        }
                    }
                }
                error?.let { Text(it, color = colors.error, style = MaterialTheme.typography.bodyMedium) }
            }
        }

        val buttonLabel = when {
            busy -> "处理中"
            page == 3 -> "保存食谱"
            page == 2 -> "生成菜单"
            else -> "下一步"
        }
        EasePrimaryButton(buttonLabel, onClick = {
            focus.clearFocus()
            error = null
            if (page < 2) {
                page++
            } else if (page == 2 && currentCatalog != null) {
                busy = true
                scope.launch {
                    try {
                        val today = DateUtils.today()
                        val recent = if (useHistory) container.repository.foodRecordDao
                            .byRange(DateUtils.addDays(today, -6), today).map { it.foodName } else emptyList()
                        val candidates = makeOptions(currentCatalog, recent)
                        if (customMealTypes.any { candidates[it].isNullOrEmpty() }) {
                            error = "当前条件下凑不齐四餐 请返回调整偏好或忌口"
                        } else {
                            history = ArrayList(recent.distinct().take(50))
                            options = candidates
                            selected = ArrayList((0 until days).flatMap { day ->
                                customMealTypes.map { type ->
                                    val rows = candidates.getValue(type)
                                    rows[(day * 3) % rows.size].key
                                }
                            })
                            currentDay = 0
                            page = 3
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        error = "菜单生成失败 请重试"
                    } finally {
                        busy = false
                    }
                }
            } else if (page == 3 && draft != null) {
                busy = true
                scope.launch {
                    try {
                        check(!container.readOnly.value)
                        val settings = container.settingsStore
                        val identity = checkNotNull(settings.paymentLedgerIdentity.first())
                        settings.addCustomMealPlan(identity, SavedCustomMenu(draftId, name, selected).encode())
                        navController.navigate(Routes.mealPlanDetail(draftId)) {
                            popUpTo(Routes.CUSTOM_MEAL_PLAN) { inclusive = true }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        error = "食谱保存失败 请重试"
                    } finally {
                        busy = false
                    }
                }
            }
        }, modifier = Modifier.fillMaxWidth().padding(horizontal = 17.dp, vertical = 10.dp),
            enabled = !busy && !readOnly && (page != 2 || currentCatalog != null) && (page != 3 || draft != null))
    }
}

@Composable
private fun CustomMenuSteps(page: Int, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        listOf("偏好", "忌口", "设置", "预览").forEachIndexed { index, step ->
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(4.dp))
                    .background(if (index <= page) colors.primary else colors.outlineVariant))
                Text(step, style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (index == page) FontWeight.Bold else FontWeight.Normal,
                    color = if (index == page) colors.primary else colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun <T> MenuChoiceGrid(choices: List<T>, label: (T) -> String, selected: (T) -> Boolean, onToggle: (T) -> Unit) {
    EaseCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(7.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            choices.forEach { item ->
                MenuChoiceTile(label(item), selected(item), Modifier.fillMaxWidth()) { onToggle(item) }
            }
        }
    }
}

@Composable
private fun MenuChoiceTile(label: String, selected: Boolean, modifier: Modifier, detail: String? = null, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val ink = if (selected) colors.onPrimaryContainer else colors.onSurface
    Row(modifier.heightIn(min = 49.dp).clip(RoundedCornerShape(13.dp))
        .background(if (selected) colors.primaryContainer else colors.surfaceContainerLow)
        .toggleable(selected, role = Role.Checkbox, onValueChange = { onClick() })
        .padding(horizontal = 11.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = ink,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        Icon(if (selected) EaseIcons.CheckCircle else EaseIcons.Add, null, Modifier.size(16.dp),
            tint = if (selected) colors.primary else colors.onSurfaceVariant)
    }
}

private fun toggle(current: List<String>, value: String): ArrayList<String> =
    ArrayList(if (value in current) current - value else current + value)
