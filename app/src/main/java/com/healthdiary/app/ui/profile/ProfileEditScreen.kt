package com.healthdiary.app.ui.profile

import com.healthdiary.app.ui.components.EaseToolbarButton

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import com.healthdiary.app.ui.icons.EaseGlyph
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.mealplan.DailyDietPlan
import com.healthdiary.app.ui.components.AppTextField
import com.healthdiary.app.ui.components.EaseCard
import com.healthdiary.app.ui.components.EaseAlertDialog
import com.healthdiary.app.ui.components.EaseIcon as Icon
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.EaseToast
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.util.ActivityLevel
import com.healthdiary.app.util.Calculations
import com.healthdiary.app.util.Format
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun ProfileEditScreen(container: AppContainer, navController: NavController, onboarding: Boolean = false) {
    val vm: ProfileViewModel = viewModel { ProfileViewModel(container) }
    val profile by vm.profile.collectAsStateWithLifecycle()
    val metrics by vm.metrics.collectAsStateWithLifecycle()
    val dailyDiet by vm.dailyDiet.collectAsStateWithLifecycle()
    val activityGoals by container.settingsStore.activityGoals.collectAsStateWithLifecycle(initialValue = emptyList())
    val activityKcalGoal = activityGoals.firstOrNull() ?: 0
    val readOnly by container.readOnly.collectAsStateWithLifecycle()
    val savedNickname by container.settingsStore.nickname.collectAsStateWithLifecycle(initialValue = null)
    val savedColorId by container.settingsStore.nicknameColor.collectAsStateWithLifecycle(initialValue = null)
    val focus = LocalFocusManager.current

    var height by rememberSaveable { mutableStateOf("") }
    var weight by rememberSaveable { mutableStateOf("") }
    var age by rememberSaveable { mutableStateOf("") }
    var gender by rememberSaveable { mutableStateOf("") }
    var targetWeight by rememberSaveable { mutableStateOf("") }
    var activityLevel by rememberSaveable { mutableIntStateOf(ActivityLevel.LIGHT) }
    var deficit by rememberSaveable { mutableStateOf<Int?>(null) }
    var saving by remember { mutableStateOf(false) }
    var editor by rememberSaveable { mutableStateOf<String?>(null) }
    var initialized by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(profile, metrics) {
        val saved = profile
        if (!initialized) {
            if (height.isBlank()) height = (metrics.heightCm.takeIf { it > 0f } ?: saved?.heightCm ?: 0f).numberInput()
            if (weight.isBlank()) weight = (metrics.weightKg.takeIf { it > 0f } ?: saved?.weightKg ?: 0f).numberInput()
            if (saved == null) return@LaunchedEffect
            age = saved.age.takeIf { it > 0 }?.toString().orEmpty()
            gender = saved.gender.takeIf { saved.age > 0 }.orEmpty()
            targetWeight = saved.targetWeightKg.numberInput()
            activityLevel = saved.activityLevel
            deficit = saved.dailyDeficit
            initialized = true
        }
    }

    val h = height.toFloatOrNull() ?: 0f
    val w = weight.toFloatOrNull() ?: 0f
    val years = age.toIntOrNull() ?: 0
    val targetKg = targetWeight.toFloatOrNull() ?: w
    val hasBasics = h.isFinite() && w.isFinite() && h > 0 && w > 0 && years > 0 && gender in listOf("男", "女")
    val bmr = if (hasBasics) Calculations.bmr(w, h, years, gender) else 0f
    val dailyBurn = if (hasBasics) Calculations.tdee(bmr, activityLevel) else 0f
    val heightSquared = (h / 100f) * (h / 100f)
    val automaticDeficit = if (hasBasics && years >= 18 && targetKg < w &&
        w / heightSquared >= 24f && targetKg / heightSquared >= 18.5f) {
        (dailyBurn - maxOf(bmr, 1500f)).toInt().coerceIn(0, 300)
    } else 0
    val effectiveDeficit = deficit ?: automaticDeficit
    val saved = profile
    val dirty = saved == null || !saved.isComplete ||
        years != saved.age || gender != saved.gender || h.numberInput() != (metrics.heightCm.takeIf { it > 0f }
            ?: saved.heightCm).numberInput() || w.numberInput() != (metrics.weightKg.takeIf { it > 0f }
            ?: saved.weightKg).numberInput() || targetKg != saved.targetWeightKg ||
        activityLevel != saved.activityLevel || effectiveDeficit != saved.dailyDeficit
    val canSave = !readOnly && !saving && dirty && hasBasics && targetKg.isFinite() && targetKg > 0f

    fun save() {
        if (!canSave) return
        focus.clearFocus()
        saving = true
        vm.save(years, gender, targetKg, activityLevel, effectiveDeficit, h, w) { success ->
            saving = false
            if (success) {
                targetWeight = targetKg.numberInput()
                deficit = effectiveDeficit
                EaseToast.showSuccess("个人档案已保存")
            } else {
                EaseToast.showError("保存失败 请重试")
            }
        }
    }
    if (onboarding) {
        if (savedNickname != null && savedColorId != null && activityGoals.isNotEmpty()) {
            ProfileJourney(container, vm, navController, savedNickname.orEmpty(), savedColorId.orEmpty(), activityKcalGoal)
        }
        return
    }
    BackHandler(enabled = saving) { }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val navBottom = com.healthdiary.app.ui.components.navigationBarBottomInset()
    com.healthdiary.app.ui.components.SubPageGlassScroll(
        title = "个人档案",
        onBack = { if (!saving) navController.popBackStack() },
        listState = listState,
        actions = {
            EaseToolbarButton(EaseIcons.Check, "保存", ::save, enabled = canSave, emphasized = true)
        }
    ) { topInset ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().imePadding(),
            contentPadding = PaddingValues(start = 17.dp, end = 17.dp, top = topInset, bottom = 24.dp + navBottom),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "personal_basics") {
                EaseCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                    Column {
                        ProfileSectionTitle("基本资料", EaseIcons.Person)
                        Spacer(Modifier.height(6.dp))
                        ProfileValueRow("昵称", savedNickname.orEmpty(),
                            !readOnly && savedNickname != null && savedColorId != null) { editor = "昵称" }
                        ProfileValueRow("性别", gender.takeIf { it in listOf("男", "女") }?.plus("性").orEmpty(), !readOnly) { editor = "性别" }
                        ProfileValueRow("年龄", age.takeIf { it.isNotBlank() }?.plus(" 岁").orEmpty(), !readOnly) { editor = "年龄" }
                        ProfileValueRow("身高", metricLabel(h, "厘米"), !readOnly) { editor = "身高" }
                        ProfileValueRow("当前体重", metricLabel(w, "公斤"), !readOnly, divider = false) { editor = "当前体重" }
                    }
                }
            }
            item(key = "activity_and_goal") {
                EaseCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                    Column {
                        ProfileSectionTitle("体重与活动", EaseIcons.Flag)
                        Spacer(Modifier.height(6.dp))
                        ProfileValueRow("目标体重", if (targetWeight.isBlank()) "保持当前体重" else metricLabel(targetKg, "公斤"),
                            !readOnly) { editor = "目标体重" }
                        ProfileValueRow("活动水平", ActivityLevel.label(activityLevel), !readOnly) { editor = "活动水平" }
                        ProfileValueRow("每日热量缺口", deficitLabel(effectiveDeficit), !readOnly,
                            divider = false) { editor = "每日热量缺口" }
                    }
                }
            }
            item(key = "daily_goals") {
                ProfileDailyGoals(dailyDiet, activityKcalGoal, canEdit = !readOnly && activityGoals.isNotEmpty()) {
                    editor = "运动消耗目标"
                }
            }
        }
    }

    val closeEditor = { editor = null }
    when (editor.takeUnless { readOnly }) {
        "昵称" -> if (savedNickname != null && savedColorId != null) {
            ProfileNameSheet(container, savedNickname.orEmpty(), savedColorId.orEmpty(), closeEditor, vm::saveNickname)
        }
        "性别" -> ProfileChoiceSheet("性别", listOf(ProfileChoice("女", "女性"), ProfileChoice("男", "男性")),
            gender, closeEditor) { gender = it }
        "年龄" -> ProfileAgeSheet(years, closeEditor) { age = it.toString() }
        "身高" -> ProfileMetricSheet("身高", h, height = true, onDismiss = closeEditor) { height = it.numberInput() }
        "当前体重" -> ProfileMetricSheet("当前体重", w, height = false, onDismiss = closeEditor) { weight = it.numberInput() }
        "目标体重" -> ProfileMetricSheet("目标体重", targetKg, height = false, onDismiss = closeEditor) { targetWeight = it.numberInput() }
        "活动水平" -> ProfileChoiceSheet("活动水平", (1..5).map {
            ProfileChoice(it.toString(), ActivityLevel.label(it), ActivityLevel.desc(it))
        }, activityLevel.toString(), closeEditor) { activityLevel = it.toInt() }
        "每日热量缺口" -> ProfileChoiceSheet("每日热量缺口", (listOf(0, 300, 400, 500, 600, 800) + effectiveDeficit)
            .distinct().sorted().map { ProfileChoice(it.toString(), deficitLabel(it)) },
            effectiveDeficit.toString(), closeEditor) { deficit = it.toInt() }
        "运动消耗目标" -> ProfileActivityGoalEditor(activityKcalGoal, closeEditor, vm::saveActivityKcalGoal)
    }
}

@Composable
private fun ProfileDailyGoals(diet: DailyDietPlan?, activityKcal: Int, canEdit: Boolean, onEditActivity: () -> Unit) {
    val typography = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    val target = diet?.targetKcal?.takeIf { it > 0f }
    EaseCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ProfileSectionTitle("每日目标", EaseIcons.LocalFireDepartment)
            val goalShape = RoundedCornerShape(12.dp)
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DailyGoalValue("摄入目标", target?.let { "${Format.kcal(it)} kcal" } ?: "—",
                    Modifier.weight(1f).fillMaxHeight().background(colors.surfaceContainerLow, goalShape))
                DailyGoalValue("运动消耗目标", if (activityKcal > 0) "$activityKcal kcal" else "未设置",
                    Modifier.weight(1f).fillMaxHeight().clip(goalShape)
                        .background(colors.surfaceContainerLow)
                        .then(if (canEdit) Modifier.clickable(role = Role.Button,
                            onClickLabel = "修改运动消耗目标", onClick = onEditActivity) else Modifier))
            }
            if (diet != null && target != null) {
                diet.recipe?.let {
                    Text(it.title, style = typography.labelSmall, color = colors.onSurfaceVariant)
                }
                HorizontalDivider(color = colors.outlineVariant.copy(alpha = .55f))
                diet.meals.forEach { meal ->
                    val share = (meal.kcal / target * 100).roundToInt()
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(meal.label, style = typography.bodyMedium)
                        Text("${meal.kcal} kcal · $share%", style = typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                }
                HorizontalDivider(color = colors.outlineVariant.copy(alpha = .55f))
                val goals = diet.macroGoals
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("蛋白质" to goals.protein, "碳水化合物" to goals.carb, "脂肪" to goals.fat).forEach { (label, grams) ->
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(label, style = typography.labelSmall, color = colors.onSurfaceVariant)
                            Text("${Format.num(grams, 1)} g", style = typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyGoalValue(label: String, value: String, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.padding(horizontal = 11.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
            color = colors.onSurface)
    }
}

@Composable
private fun ProfileActivityGoalEditor(initialKcal: Int, onDismiss: () -> Unit, onSave: suspend (Int) -> Unit) {
    var draft by rememberSaveable { mutableStateOf(initialKcal.takeIf { it > 0 }?.toString().orEmpty()) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val kcal = if (draft.isBlank()) 0 else draft.toIntOrNull()
    EaseAlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("运动消耗目标") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("只统计专项运动 留空表示暂不设目标", style = MaterialTheme.typography.bodySmall)
                ProfileNumericField("每日运动消耗", draft, "kcal", { draft = it }, decimal = false)
            }
        },
        confirmButton = {
            TextButton(enabled = !saving && kcal != null && kcal != initialKcal, onClick = {
                val value = kcal ?: return@TextButton
                focus.clearFocus()
                saving = true
                scope.launch {
                    try {
                        onSave(value)
                        EaseToast.showSuccess("运动消耗目标已保存")
                        onDismiss()
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (_: Exception) {
                        EaseToast.showError("保存失败 请重试")
                    } finally {
                        saving = false
                    }
                }
            }) { Text("保存") }
        },
        dismissButton = { TextButton(onDismiss, enabled = !saving) { Text("取消") } }
    )
}

private fun Float.numberInput(): String = takeIf { it.isFinite() && it > 0f }?.toString()?.removeSuffix(".0").orEmpty()
private fun metricLabel(value: Float, unit: String): String = value.numberInput().takeIf { it.isNotEmpty() }
    ?.let { "$it $unit" }.orEmpty()
private fun deficitLabel(value: Int): String = if (value == 0) "不设缺口" else "$value kcal"

@Composable
private fun ProfileValueRow(label: String, value: String, editable: Boolean, divider: Boolean = true, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().heightIn(min = 45.dp).clickable(enabled = editable, onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            Text(value.ifBlank { "未填写" }, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                color = when {
                    value.isBlank() -> colors.onSurfaceVariant
                    editable -> colors.primary
                    else -> colors.onSurface
                },
                style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        }
    }
    if (divider) HorizontalDivider(color = colors.outlineVariant.copy(alpha = .55f))
}

@Composable
internal fun ProfileSectionTitle(title: String, icon: EaseGlyph) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, null, Modifier.size(17.dp), tint = MaterialTheme.colorScheme.primary)
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun ProfileNumericField(label: String, value: String, unit: String, onChange: (String) -> Unit,
                                 modifier: Modifier = Modifier, decimal: Boolean = true) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        AppTextField(value, { input -> onChange(input.filter { it.isDigit() || decimal && it == '.' }.take(7)) },
            "—", Modifier.fillMaxWidth(), suffix = unit,
            keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number))
    }
}
