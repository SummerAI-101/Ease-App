@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.healthdiary.app.ui.exercise

import com.healthdiary.app.ui.theme.LocalMemberSkin
import com.healthdiary.app.ui.theme.SkinHeading
import com.healthdiary.app.ui.theme.exerciseArt
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.ExerciseRecordEntity
import com.healthdiary.app.data.entity.ExerciseTemplateEntity
import com.healthdiary.app.ui.components.*
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.util.Calculations
import com.healthdiary.app.util.CustomIntensityLevels
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format
import com.healthdiary.app.util.isDailyActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val DefaultWorkoutMinutes = 30f

private val popularExerciseOrder = listOf(
    "跑步机爬坡", "原地超慢跑（低强度）", "原地超慢跑（中强度）", "原地超慢跑（高强度）",
    "呼啦圈", "慢速跳绳（低于 100 次/分钟）", "中速跳绳（100–120 次/分钟）", "快速跳绳（120–160 次/分钟）",
    "散步", "走路通勤", "爬楼梯（走）", "爬楼梯（跑）", "椭圆机", "深蹲", "普拉提", "羽毛球",
    "平板支撑", "仰卧起坐", "快走", "慢跑", "骑行", "力量训练", "游泳", "跳绳", "瑜伽"
).withIndex().associate { it.value to it.index }

private val exerciseGroups = linkedMapOf(
    "步行" to listOf("散步", "步行", "快走", "走路", "徒步", "爬山"),
    "跑步" to listOf("跑步", "慢跑"),
    "骑行" to listOf("骑行", "骑车", "自行车"),
    "球类" to listOf("球"),
    "水上运动" to listOf("游泳", "划船", "水上"),
    "健身综合" to listOf("训练", "力量", "普拉提", "深蹲", "平板支撑", "仰卧起坐", "呼啦圈"),
    "有氧器械" to listOf("跑步机", "椭圆机", "楼梯", "跳绳"),
    "舞蹈跳操" to listOf("舞", "操"),
    "武术传统" to listOf("拳", "太极", "武术"),
    "柔韧拉伸" to listOf("拉伸", "瑜伽"),
    "其它运动" to emptyList()
)

private fun exerciseCategory(name: String): String =
    exerciseGroups.entries.firstOrNull { (_, keywords) -> keywords.any(name::contains) }?.key ?: "其它运动"

@Composable
internal fun ExerciseCatalogScreen(container: AppContainer, date: String, onBack: () -> Unit) {
    val vm: ExerciseViewModel = viewModel { ExerciseViewModel(container) }
    val templates by vm.templates.collectAsStateWithLifecycle()
    val metrics by vm.metrics.collectAsStateWithLifecycle()
    val records by vm.records.collectAsStateWithLifecycle()
    val readOnly by container.readOnly.collectAsStateWithLifecycle()
    LaunchedEffect(date) { vm.setDate(date) }
    val repo = container.repository
    val weight = metrics.weightKg.takeIf { it > 0f } ?: 60f
    val focus = LocalFocusManager.current
    val keyboardVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    var category by rememberSaveable { mutableStateOf("热门") }
    var query by rememberSaveable { mutableStateOf("") }
    var selected by remember { mutableStateOf<ExerciseTemplateEntity?>(null) }
    var custom by rememberSaveable { mutableStateOf(false) }
    var daily by rememberSaveable { mutableStateOf(false) }
    var review by rememberSaveable { mutableStateOf(false) }
    var addedUids by rememberSaveable(date) { mutableStateOf(arrayListOf<String>()) }
    val added = records.filter { it.uid in addedUids }
    var busy by remember { mutableStateOf(false) }
    BackHandler(enabled = busy) {}

    fun saveWorkout(template: ExerciseTemplateEntity, minutes: Float, kcal: Float, distance: Float? = null, fromEditor: Boolean = false) {
        if (busy || readOnly) return
        busy = true
        scope.launch {
            try {
                val record = ExerciseRecordEntity(date = date, exerciseName = template.name,
                    minutes = minutes, kcal = kcal, distanceKm = distance)
                repo.recordExercise(record)
                addedUids = ArrayList(addedUids + record.uid)
                if (fromEditor) selected = null
                performRecordHaptic(context)
                EaseToast.showSuccess(if (fromEditor) "已添加运动" else "已添加 ${template.name} · ${Format.num(minutes)} 分钟")
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                EaseToast.showError(if (fromEditor) "保存失败，填写内容已保留" else "添加失败，请重试")
            } finally {
                busy = false
            }
        }
    }

    val filtered = remember(templates, query, category) {
        val q = query.trim()
        when {
            q.isNotEmpty() -> templates.filter { it.name.contains(q, ignoreCase = true) }
            category == "自定义" -> templates.filter { it.isCustom }
            category == "热门" -> templates.filterNot { it.isCustom }
                .sortedBy { popularExerciseOrder[it.name] ?: Int.MAX_VALUE }
            else -> templates.filter { !it.isCustom && exerciseCategory(it.name) == category }
        }
    }

    var searchOpen by rememberSaveable { mutableStateOf(false) }
    val searchFocus = remember { FocusRequester() }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(searchOpen) {
        if (searchOpen) runCatching { searchFocus.requestFocus() }
    }

    SubPageGlassScroll(
        title = "添加运动",
        onBack = { if (!busy) onBack() },
        listState = listState,
        actions = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                TextButton(enabled = !readOnly, onClick = { focus.clearFocus(); daily = true }) { EaseText("日常活动") }
                EaseToolbarButton(
                    icon = if (searchOpen) EaseIcons.Close else EaseIcons.Search,
                    description = if (searchOpen) "收起搜索" else "搜索运动",
                    onClick = {
                        if (searchOpen) {
                            query = ""
                            focus.clearFocus()
                            searchOpen = false
                        } else {
                            searchOpen = true
                        }
                    }
                )
            }
        }
    ) { topInset ->
        Column(Modifier.fillMaxSize().background(colors.surface).imePadding()) {
            val searchShown = searchOpen || query.isNotEmpty()
            androidx.compose.animation.AnimatedVisibility(
                visible = searchShown,
                enter = androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn(),
                exit = androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut()
            ) {
                Column(Modifier.fillMaxWidth().background(colors.surface).padding(top = topInset)) {
                    AppTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = "搜索运动名称",
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .focusRequester(searchFocus),
                        leadingIcon = EaseIcons.Search,
                        trailing = {
                            if (query.isNotEmpty()) {
                                androidx.compose.material3.IconButton(onClick = { query = "" }) {
                                    EaseIcon(EaseIcons.Close, "清空搜索")
                                }
                            }
                        }
                    )
                    Spacer(Modifier.height(6.dp))
                    HorizontalDivider(thickness = 0.5.dp, color = colors.outlineVariant.copy(alpha = 0.45f))
                }
            }
            Row(Modifier.weight(1f).fillMaxWidth().background(colors.surface)) {
                RecordCategoryRail(
                    labels = listOf("热门", "自定义") + exerciseGroups.keys,
                    selected = category.takeIf { query.isBlank() },
                    onSelect = {
                        category = it
                        query = ""
                        focus.clearFocus()
                    },
                    modifier = Modifier.fillMaxHeight(),
                    topPadding = if (searchShown) 0.dp else topInset
                )
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxHeight().background(colors.surface),
                    contentPadding = PaddingValues(
                        start = 10.dp,
                        end = 10.dp,
                        top = if (searchShown) 8.dp else topInset,
                        bottom = 12.dp
                    )
                ) {
                item {
                    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
                        EaseText(
                            if (query.isNotBlank()) "搜索结果" else when (category) {
                                "热门" -> "热门运动"
                                "自定义" -> "自定义运动"
                                else -> category
                            },
                            Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold
                        )
                        if (category == "自定义" && query.isBlank()) {
                            TextButton(enabled = !readOnly, onClick = { focus.clearFocus(); custom = true }) { EaseText("新建") }
                        }
                    }
                }
                if (filtered.isEmpty()) {
                    item { EmptyState(EaseIcons.FitnessCenter, if (category == "自定义" && query.isBlank())
                        "暂无自定义运动" else "暂无匹配的运动") }
                }
                items(filtered, key = { it.id }) { exercise ->
                    val kcal = Calculations.exerciseKcal(exercise.met, weight, DefaultWorkoutMinutes)
                    val editable = !readOnly && !busy
                    ExerciseCatalogRow(
                        exercise.name, "${Format.kcal(kcal)} kcal / ${Format.num(DefaultWorkoutMinutes)} 分钟",
                        checked = added.any { it.exerciseName == exercise.name },
                        enabled = editable,
                        onEdit = { focus.clearFocus(); selected = exercise },
                        onQuickAdd = { saveWorkout(exercise, DefaultWorkoutMinutes, kcal) }
                    )
                    HorizontalDivider(Modifier.padding(start = 44.dp), thickness = 0.5.dp, color = colors.outlineVariant)
                }
            }
        }
            if (!keyboardVisible) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(colors.surface)
                        .navigationBarsPadding()
                ) {
                    HorizontalDivider(thickness = 0.5.dp, color = colors.outlineVariant.copy(alpha = 0.45f))
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable(enabled = added.isNotEmpty()) {
                                focus.clearFocus()
                                review = true
                            }.padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconBadge(EaseIcons.FitnessCenter, colors.primary, size = 34.dp, corner = 10.dp)
                            Column {
                                EaseText("已添加运动", style = MaterialTheme.typography.labelLarge)
                                EaseText("${added.size} 项 · ${Format.kcal(added.sumOf { it.kcal.toDouble() }.toFloat())} kcal",
                                    style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                            }
                        }
                        EasePrimaryButton("完成", onBack, enabled = !busy)
                    }
                }
            }
        }
    }

    selected?.let { template ->
        ExerciseAmountSheet(template, date, weight, busy,
            onSave = { minutes, kcal, distance -> saveWorkout(template, minutes, kcal, distance, fromEditor = true) },
            onDismiss = { if (!busy) selected = null })
    }
    if (custom) {
        CustomExerciseSheet(busy, onSave = { label, met ->
            if (!busy && !readOnly) {
                busy = true
                scope.launch {
                    try {
                        val template = ExerciseTemplateEntity(name = label, met = met, isCustom = true)
                        val id = repo.exerciseDao.insertTemplate(template)
                        custom = false
                        selected = template.copy(id = id)
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (_: Exception) {
                        EaseToast.showError("自定义运动保存失败")
                    } finally {
                        busy = false
                    }
                }
            }
        }, onDismiss = { if (!busy) custom = false })
    }
    if (daily) {
        val existing = records.filter { it.date == date && it.isDailyActivity }
        DailyActivitySheet(existing.firstOrNull(), { steps, kcal ->
            vm.saveDaily(date, existing, steps, kcal)
            daily = false
        }, onDismiss = { daily = false })
    }
    if (review) {
        ExerciseCatalogReview(added, date, canDelete = !readOnly && !busy, onDelete = { record ->
            if (!busy) {
                busy = true
                scope.launch {
                    try {
                        repo.deleteExercise(record)
                        addedUids = ArrayList(addedUids - record.uid)
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (_: Exception) {
                        EaseToast.showError("删除失败 请重试")
                    } finally {
                        busy = false
                    }
                }
            }
        }, onDone = { if (!busy) onBack() }, onDismiss = { if (!busy) review = false })
    }
}

@Composable
private fun ExerciseCatalogRow(
    name: String,
    detail: String,
    checked: Boolean = false,
    enabled: Boolean = true,
    onEdit: (() -> Unit)? = null,
    onQuickAdd: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val icon = when (exerciseCategory(name)) {
        "步行" -> EaseIcons.DirectionsWalk
        "跑步" -> EaseIcons.DirectionsRun
        "有氧器械" -> EaseIcons.ActivityCapture
        else -> EaseIcons.FitnessCenter
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).heightIn(min = 60.dp).clip(RoundedCornerShape(10.dp))
                .then(if (onEdit != null) Modifier.clickable(enabled = enabled, role = Role.Button,
                    onClickLabel = "编辑运动", onClick = onEdit) else Modifier)
                .padding(horizontal = 3.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically
        ) {
            IconBadge(icon, colors.primary, size = 34.dp, corner = 10.dp, iconSize = 17.dp)
            Column(Modifier.weight(1f)) {
                EaseText(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                EaseText(detail, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
        }
        if (onQuickAdd != null) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(10.dp))
                .clickable(enabled = enabled, role = Role.Button, onClick = onQuickAdd),
                contentAlignment = Alignment.Center) {
                Box(Modifier.size(29.dp).clip(RoundedCornerShape(9.dp))
                    .background(colors.primary.copy(alpha = .11f)), contentAlignment = Alignment.Center) {
                    EaseIcon(if (checked) EaseIcons.Check else EaseIcons.Add, "直接添加 $name", Modifier.size(16.dp), tint = colors.primary)
                }
            }
        }
    }
}

@Composable
private fun ExerciseAmountSheet(
    template: ExerciseTemplateEntity,
    date: String,
    weight: Float,
    busy: Boolean,
    onSave: (Float, Float, Float?) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val view = LocalView.current
    var duration by rememberSaveable(template.id) { mutableStateOf(Format.num(DefaultWorkoutMinutes)) }
    var energy by rememberSaveable(template.id) { mutableStateOf("") }
    var distance by rememberSaveable(template.id) { mutableStateOf("") }
    var seconds by rememberSaveable(template.id) { mutableStateOf(false) }
    var manual by rememberSaveable(template.id) { mutableStateOf(false) }
    var field by rememberSaveable(template.id) { mutableStateOf(ExerciseNumberField.Duration) }
    var replace by remember { mutableStateOf(true) }
    val time = (recordNumberValue(duration) ?: 0f) / if (seconds) 60f else 1f
    val estimated = Calculations.exerciseKcal(template.met, weight, time)
    val kcal = if (manual) recordNumberValue(energy) else estimated
    val km = recordNumberValue(distance)?.takeIf { it > 0f }
    val canSave = !busy && recordNumberComplete(duration) && time > 0f && kcal != null &&
        kcal.isFinite() && kcal >= 0f && (!manual || recordNumberComplete(energy)) &&
        (distance.isBlank() || (recordNumberComplete(distance) && km != null))
    AppBottomSheet(onDismiss, scrollable = true, dismissOnClickOutside = !busy, dismissOnBackPress = !busy) {
        Row(SheetBodyPadding.fillMaxWidth().padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SkinHeading(Modifier.weight(1f), LocalMemberSkin.current?.exerciseArt(template.name)) { title ->
                EaseText("记录运动", title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            EaseText(DateUtils.display(date), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        }
        Column(SheetBodyPadding.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp))
                .background(lerp(colors.surface, colors.primary, .075f)).padding(11.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                IconBadge(EaseIcons.FitnessCenter, colors.primary, size = 38.dp, corner = 12.dp)
                Column(Modifier.weight(1f)) {
                    EaseText(template.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    EaseText(if (manual) "实际消耗" else "预计消耗",
                        style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.End) {
                    EaseText(Format.kcal(kcal ?: 0f), fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = colors.primary)
                    EaseText("千卡", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                }
            }
            EaseSegmentedTabs(listOf("按时长计算", "手动输入"), if (manual) 1 else 0, { index ->
                if (manual != (index == 1)) performSelectionTick(view)
                manual = index == 1
                field = if (manual) ExerciseNumberField.Energy else ExerciseNumberField.Duration
                replace = true
            })
            ExerciseAmountField("时长", duration.ifEmpty { "0" }, field == ExerciseNumberField.Duration,
                onSelect = { field = ExerciseNumberField.Duration; replace = true }) {
                EaseSegmentedTabs(listOf("分钟", "秒"), if (seconds) 1 else 0, { index ->
                    seconds = index == 1
                    field = ExerciseNumberField.Duration
                    replace = true
                }, Modifier.width(105.dp))
            }
            if (manual) {
                ExerciseAmountField("热量", energy.ifBlank { "请输入" }, field == ExerciseNumberField.Energy,
                    onSelect = { field = ExerciseNumberField.Energy; replace = true }) {
                    EaseText("千卡", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                }
            }
            ExerciseAmountField("距离", distance.ifBlank { "选填" }, field == ExerciseNumberField.Distance,
                onSelect = { field = ExerciseNumberField.Distance; replace = true }) {
                EaseText("公里", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            }
            RecordNumberPad(if (busy) "保存中" else "添加",
                onPrimary = { kcal?.let { onSave(time, it, km) } }, primaryEnabled = canSave) { key ->
                val value = when (field) {
                    ExerciseNumberField.Duration -> duration
                    ExerciseNumberField.Energy -> energy
                    ExerciseNumberField.Distance -> distance
                }
                val preserveSeed = key in listOf("⌫", "+", "-")
                val next = editRecordNumber(if (replace && !preserveSeed) "" else value, key)
                when (field) {
                    ExerciseNumberField.Duration -> duration = next
                    ExerciseNumberField.Energy -> energy = next
                    ExerciseNumberField.Distance -> distance = next
                }
                replace = false
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun ExerciseAmountField(label: String, value: String, active: Boolean, onSelect: () -> Unit,
                                trailing: @Composable RowScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    val tint = lerp(colors.surface, colors.primary, if (active) .10f else .035f)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(RoundedCornerShape(11.dp)).background(tint)
            .clickable(role = Role.Button, onClick = onSelect).padding(start = 11.dp, end = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        EaseText(label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
        EaseText(value.replace('-', '−'), style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold, color = if (active) colors.primary else colors.onSurface)
        trailing()
    }
}

private enum class ExerciseNumberField { Duration, Energy, Distance }

@Composable
private fun CustomExerciseSheet(busy: Boolean, onSave: (String, Float) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var intensity by rememberSaveable { mutableIntStateOf(1) }
    AppBottomSheet(onDismiss, scrollable = true, dismissOnClickOutside = !busy, dismissOnBackPress = !busy) {
        SheetHeader("新建运动", onDismiss)
        Column(SheetBodyPadding.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            AppTextField(name, { name = it.take(50) }, "运动名称", Modifier.fillMaxWidth(), leadingIcon = EaseIcons.EditNote)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CustomIntensityLevels.forEachIndexed { index, level ->
                    AppChip(level.first, intensity == index, { intensity = index })
                }
            }
            EasePrimaryButton("保存并记录", { onSave(name.trim(), CustomIntensityLevels[intensity].second) },
                Modifier.fillMaxWidth(), enabled = name.isNotBlank() && !busy)
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun ExerciseCatalogReview(
    records: List<ExerciseRecordEntity>,
    date: String,
    canDelete: Boolean,
    onDelete: (ExerciseRecordEntity) -> Unit,
    onDone: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val swipe = remember { RecordSwipeState() }
    AppBottomSheet(onDismiss, scrollable = true) {
        SheetHeader("已添加运动", onDismiss)
        Column(SheetBodyPadding.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            EaseText(DateUtils.display(date), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            records.forEach { record ->
                key(record.uid) {
                    val row: @Composable () -> Unit = {
                        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.surfaceContainerLow).padding(horizontal = 8.dp)) {
                            ExerciseCatalogRow(record.exerciseName, buildString {
                                append("${Format.num(record.minutes, 1)} 分钟 · ${Format.kcal(record.kcal)} kcal")
                                record.distanceKm?.let { append(" · ${Format.num(it, 2)} 公里") }
                            })
                        }
                    }
                    if (canDelete) RecordSwipeRow(record.uid, swipe, { onDelete(record) }, row) else row()
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                EaseText("${records.size} 项运动", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                EaseText("总计 ${Format.kcal(records.sumOf { it.kcal.toDouble() }.toFloat())} kcal",
                    style = MaterialTheme.typography.titleSmall)
            }
            EasePrimaryButton("完成", onDone, Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
        }
    }
}
