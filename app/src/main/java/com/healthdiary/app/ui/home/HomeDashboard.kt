package com.healthdiary.app.ui.home

import com.healthdiary.app.ui.components.EaseIcon as Icon
import com.healthdiary.app.ui.components.EaseCompactText as Text

import com.healthdiary.app.ui.theme.WallpaperRole

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import com.healthdiary.app.ui.icons.EaseGlyph
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.ui.components.EaseCard
import com.healthdiary.app.R
import com.healthdiary.app.ui.components.EasePrimaryButton
import com.healthdiary.app.ui.components.RollingNumber
import com.healthdiary.app.ui.components.rememberIntroFloatState
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.util.AgendaEntry
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format
import kotlin.math.abs

@Composable
private fun WorkoutEnergyRow(kcal: Float, goal: Int, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val workoutTint = HomeWidgetId.WORKOUT.accent(com.healthdiary.app.ui.theme.LocalDarkTheme.current)
    HorizontalDivider(Modifier.padding(top = 8.dp, bottom = 4.dp), color = colors.outlineVariant.copy(alpha = .35f))
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick)
            .heightIn(min = 34.dp).padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(EaseIcons.DirectionsRun, null, Modifier.size(15.dp), tint = workoutTint)
        Text(stringResource(R.string.home_workout), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium)
        val value = if (goal > 0) "${Format.kcal(kcal)} / $goal kcal"
            else if (kcal > 0f) "${Format.kcal(kcal)} kcal" else "暂无记录"
        Text(value, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        Icon(EaseIcons.ChevronRight, null, Modifier.size(14.dp), tint = colors.onSurfaceVariant)
    }
}

/** A compact live-data dashboard. Recording and detailed analysis remain separate actions. */
@Composable
fun HomeDashboard(
    state: LazyListState, date: String, loading: Boolean, needsProfile: Boolean,
    intake: Float, target: Float, gap: Float, weight: Float, initialWeight: Float, targetWeight: Float, water: Int, waterGoal: Int, meals: Int,
    agenda: List<AgendaEntry>, onDate: (String) -> Unit, onSetup: () -> Unit,
    onFood: () -> Unit, onWater: () -> Unit, onExercise: () -> Unit, onWeight: () -> Unit,
    onWeightDetail: () -> Unit, onWaterDetail: () -> Unit, onCalorieDetail: () -> Unit,
    onAgenda: () -> Unit, onAgendaEntry: (AgendaEntry) -> Unit, onAgendaToggle: (AgendaEntry) -> Unit, onChat: () -> Unit,
    actionClearance: androidx.compose.ui.unit.Dp = 0.dp,
    careMessage: String? = null,
    showAgenda: Boolean = true, showWeightProgress: Boolean = true,
    weightRecords: List<com.healthdiary.app.data.entity.BodyRecordEntity> = emptyList(),
    dayProgress: (String) -> Float? = { null },
    workoutKcal: Float = 0f,
    workoutGoal: Int = 0,
    onWorkoutDetail: () -> Unit = onExercise,
    layoutSlots: List<HomeWidgetSlot> = defaultHomeLayout(showWeightProgress, showAgenda),
    monthExpense: Double = 0.0,
    expenseCount: Int = 0,
    latestSleep: com.healthdiary.app.data.entity.SleepRecordEntity? = null,
    latestNote: com.healthdiary.app.data.entity.NoteEntity? = null,
    checkinStats: Pair<Int, Int> = 0 to 0,
    onExpenses: () -> Unit = {},
    onSleep: () -> Unit = {},
    onNotes: () -> Unit = {},
    onAssessment: () -> Unit = {},
    onReports: () -> Unit = {},
    onPlan: () -> Unit = {},
    onCustomize: (() -> Unit)? = null,
    footer: @Composable () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val latestWeighIn = remember(weightRecords, date) {
        weightRecords.filter { it.date <= date && it.weightKg > 0f }
            .maxWithOrNull(compareBy({ it.date }, { it.timeHhmm.orEmpty() }, { it.id }))
    }
    val today = date == DateUtils.today()
    val shownWeight = latestWeighIn?.weightKg ?: weight.takeIf { today && it > 0f }
    val weightGoalProgress = shownWeight?.takeIf { initialWeight > 0f && targetWeight > 0f && initialWeight != targetWeight }
        ?.let { (it - initialWeight) / (targetWeight - initialWeight) }
    val hasWeightJourney = weight > 0f && initialWeight > 0f && targetWeight > 0f
    val weightHint = when {
        latestWeighIn != null -> "称重 ${DateUtils.display(latestWeighIn.date)}"
        shownWeight != null -> "档案体重"
        else -> "去记录体重"
    }
    val weightLabel = if (today) stringResource(R.string.home_weight_today) else "体重"
    val waterLabel = if (today) "今日饮水" else "当日饮水"
    val waterProgress = waterGoal.takeIf { it > 0 }?.let { water.toFloat() / it }

    val packedRows = remember(layoutSlots, hasWeightJourney) {
        packHomeRows(layoutSlots) { id ->
            id != HomeWidgetId.WEIGHT_PROGRESS || hasWeightJourney
        }
    }

    @Composable
    fun RenderSlot(slot: HomeWidgetSlot, modifier: Modifier) {
        val isSquare = slot.size == HomeCardSize.SQUARE
        when (slot.widget) {
            HomeWidgetId.ENERGY -> if (isSquare) {
                HomeEnergySquareCard(
                    needsProfile = needsProfile,
                    intake = intake,
                    target = target,
                    modifier = modifier,
                    onClick = if (needsProfile) onSetup else onCalorieDetail
                )
            } else if (needsProfile) {
                EaseCard(modifier = modifier, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
                    Text("先了解你 · 再一起记录", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Text("完善身体资料后 即可生成专属每日能量目标", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    Spacer(Modifier.height(12.dp))
                    EasePrimaryButton("完善个人资料", onSetup, Modifier.fillMaxWidth())
                    WorkoutEnergyRow(workoutKcal, workoutGoal, onWorkoutDetail)
                }
            } else {
                HomeEnergyCard(
                    date, today, intake, target, gap, workoutKcal, workoutGoal,
                    onCalorieDetail, onWorkoutDetail
                )
            }

            HomeWidgetId.WEIGHT -> {
                val weightTint = HomeWidgetId.WEIGHT.accent(com.healthdiary.app.ui.theme.LocalDarkTheme.current)
                if (isSquare) {
                    HomeSquareTile(
                        label = weightLabel,
                        value = shownWeight?.let { Format.weight(it) } ?: "—",
                        unit = "kg",
                        hint = weightHint,
                        icon = EaseIcons.MonitorWeight,
                        tint = weightTint,
                        modifier = modifier,
                        progress = weightGoalProgress,
                        onClick = onWeightDetail
                    )
                } else {
                    HomeWideStatCard(
                        label = weightLabel,
                        value = shownWeight?.let { Format.weight(it) } ?: "—",
                        unit = "kg",
                        hint = weightHint,
                        icon = EaseIcons.MonitorWeight,
                        tint = weightTint,
                        modifier = modifier,
                        progress = weightGoalProgress,
                        onClick = onWeightDetail
                    )
                }
            }

            HomeWidgetId.WATER -> {
                val waterTint = HomeWidgetId.WATER.accent(com.healthdiary.app.ui.theme.LocalDarkTheme.current)
                if (isSquare) {
                    HomeSquareTile(
                        label = waterLabel,
                        value = water.toString(),
                        unit = "ml",
                        hint = "目标 $waterGoal ml",
                        icon = EaseIcons.WaterDrop,
                        tint = waterTint,
                        modifier = modifier,
                        progress = waterProgress,
                        onClick = onWaterDetail
                    )
                } else {
                    HomeWideStatCard(
                        label = waterLabel,
                        value = water.toString(),
                        unit = "ml",
                        hint = "目标 $waterGoal ml",
                        icon = EaseIcons.WaterDrop,
                        tint = waterTint,
                        modifier = modifier,
                        progress = waterProgress,
                        onClick = onWaterDetail
                    )
                }
            }

            HomeWidgetId.EXPENSES -> HomeExpenseWidgetCard(
                monthExpense = monthExpense,
                expenseCount = expenseCount,
                size = slot.size,
                modifier = modifier,
                onClick = onExpenses
            )

            HomeWidgetId.SLEEP -> HomeSleepWidgetCard(
                latestSleep = latestSleep,
                size = slot.size,
                modifier = modifier,
                onClick = onSleep
            )

            HomeWidgetId.WEIGHT_PROGRESS -> if (isSquare) {
                HomeWeightProgressSquareCard(
                    initialWeight = initialWeight,
                    currentWeight = weight,
                    targetWeight = targetWeight,
                    modifier = modifier,
                    onClick = onWeightDetail
                )
            } else {
                WeightProgressCard(
                    initialWeight, weight, targetWeight,
                    modifier = modifier,
                    onClickCurrent = onWeightDetail,
                    weightRecords = weightRecords,
                    showProgress = true
                )
            }

            HomeWidgetId.WORKOUT -> HomeWorkoutWidgetCard(
                workoutKcal = workoutKcal,
                workoutGoal = workoutGoal,
                size = slot.size,
                modifier = modifier,
                onClick = onWorkoutDetail
            )

            HomeWidgetId.CHECKIN -> HomeCheckinWidgetCard(
                totalDays = checkinStats.first,
                streakDays = checkinStats.second,
                size = slot.size,
                modifier = modifier,
                onClick = onAssessment
            )

            HomeWidgetId.NOTES -> HomeNotesWidgetCard(
                latestNote = latestNote,
                size = slot.size,
                modifier = modifier,
                onClick = onNotes
            )

            HomeWidgetId.AGENDA -> if (isSquare) {
                HomeAgendaSquareCard(agenda = agenda, modifier = modifier, onClick = onAgenda)
            } else {
                HomeAgendaWideCard(date = date, agenda = agenda, onOpen = onAgenda, onOpenEntry = onAgendaEntry, onToggle = onAgendaToggle)
            }

            HomeWidgetId.QUICK_LINKS -> if (isSquare) {
                HomeQuickLinksSquareCard(
                    modifier = modifier,
                    onAssessment = onAssessment,
                    onReports = onReports,
                    onPlan = onPlan
                )
            } else {
                footer()
            }
        }
    }

    HomeScrollLayout(
        state, date, onDate, onChat,
        horizontalPadding = 18.dp,
        dayProgress = dayProgress
    ) { topInset, dateStrip ->
    LazyColumn(
        state = state, modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 18.dp, end = 18.dp, top = topInset,
            bottom = actionClearance + 22.dp + com.healthdiary.app.ui.components.LocalBottomGlassOverlap.current
        ),
        verticalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        item(key = HomeDateItemKey) { dateStrip() }
        if (!loading && careMessage != null) item(key = "xiaoyi-care") {
            EaseCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
                Text("小易来找你啦", style = MaterialTheme.typography.titleSmall)
                Text(careMessage, modifier = Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall)
                androidx.compose.material3.TextButton(onClick = onChat, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)) { Text("和小易说说") }
            }
        }
        if (!loading) {
            packedRows.forEach { row ->
                val itemKey = if (row is HomeLayoutRow.Wide && row.slot.widget == HomeWidgetId.AGENDA) {
                    com.healthdiary.app.ui.navigation.HomeFocus.AGENDA_KEY
                } else {
                    row.key
                }
                item(key = itemKey) {
                    when (row) {
                        is HomeLayoutRow.Wide -> RenderSlot(row.slot, Modifier.fillMaxWidth())
                        is HomeLayoutRow.PairRow -> Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            RenderSlot(row.left, Modifier.weight(1f))
                            if (row.right != null) {
                                RenderSlot(row.right, Modifier.weight(1f))
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
            if (onCustomize != null) {
                item(key = "home-customize-pill") {
                    Box(Modifier.fillMaxWidth().padding(top = 4.dp), contentAlignment = Alignment.Center) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(colors.onSurface.copy(alpha = 0.045f))
                                .clickable(onClick = onCustomize)
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(EaseIcons.Tune, null, Modifier.size(14.dp), tint = colors.onSurfaceVariant)
                            Text("自定义首页卡片", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HomeEnergyCard(
    date: String,
    today: Boolean,
    intake: Float,
    target: Float,
    gap: Float,
    workoutKcal: Float,
    workoutGoal: Int,
    onCalorieDetail: () -> Unit,
    onWorkoutDetail: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val remaining = target - intake
    val overTarget = remaining < 0f
    val accent = if (overTarget) colors.error else colors.primary
    val fraction = if (target > 0f) (intake / target).coerceIn(0f, 1f) else null
    EaseCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 8.dp),
        onClick = onCalorieDetail,
        wallpaperRole = WallpaperRole.GLASS
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(EaseIcons.Bolt, null, Modifier.size(15.dp), tint = accent)
            Text(
                "能量概览",
                Modifier.weight(1f),
                style = typography.labelMedium,
                color = colors.onSurfaceVariant,
                fontWeight = FontWeight.Medium
            )
            if (target > 0f) {
                val statusLabel = when {
                    overTarget -> "略超目标"
                    intake <= 0f -> "待开启"
                    (intake / target) >= 0.85f -> "接近目标"
                    else -> "节奏正好"
                }
                Text(
                    statusLabel,
                    style = typography.labelSmall,
                    color = accent,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(accent.copy(alpha = .09f))
                        .padding(horizontal = 8.dp, vertical = 2.5.dp)
                )
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val label = when {
                    overTarget -> "已超出目标"
                    today -> "今天还可摄入"
                    else -> "当天还可摄入"
                }
                Text(
                    label,
                    style = typography.labelSmall,
                    color = if (overTarget) accent else colors.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.Bottom
                ) {
                    RollingNumber(
                        value = abs(remaining).toDouble(),
                        identity = date,
                        formatter = { Format.kcal(it.toFloat()) },
                        modifier = Modifier.alignByBaseline(),
                        style = typography.displaySmall.copy(
                            fontSize = 36.sp,
                            lineHeight = 40.sp,
                            letterSpacing = (-1.1).sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (overTarget) accent else colors.onSurface,
                        compact = true,
                        animateOnEnter = true
                    )
                    Text(
                        "kcal",
                        Modifier.alignByBaseline(),
                        style = typography.labelMedium,
                        color = colors.onSurfaceVariant,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            IntakeProgressRing(fraction, date, accent, overTarget)
        }
        HorizontalDivider(color = colors.outlineVariant.copy(alpha = .32f))
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 9.dp, bottom = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            DashboardStat("已摄入", Format.kcal(intake), Modifier.weight(1f))
            Box(Modifier.width(1.dp).height(20.dp).background(colors.outlineVariant.copy(alpha = .38f)))
            DashboardStat("目标摄入", Format.kcal(target), Modifier.weight(1f), alignCenter = true)
            Box(Modifier.width(1.dp).height(20.dp).background(colors.outlineVariant.copy(alpha = .38f)))
            DashboardStat(
                "实际缺口",
                Format.kcal(gap),
                Modifier.weight(1f),
                alignEnd = true,
                valueColor = if (gap >= 0f) colors.primary else colors.error
            )
        }
        WorkoutEnergyRow(workoutKcal, workoutGoal, onWorkoutDetail)
    }
}

@Composable
private fun IntakeProgressRing(progress: Float?, date: String, accent: Color, overTarget: Boolean = false) {
    val shown = rememberIntroFloatState(progress ?: 0f, date, animateOnEnter = true)
    val surfaceColor = MaterialTheme.colorScheme.surface
    val highlight = if (overTarget) Color(0xFFFF8A65) else accent.copy(
        red = (accent.red * 0.72f + 0.28f).coerceAtMost(1f),
        green = (accent.green * 0.85f + 0.15f).coerceAtMost(1f),
        blue = (accent.blue * 0.90f + 0.10f).coerceAtMost(1f)
    )
    Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val stroke = 6.dp.toPx()
            val diameter = size.minDimension - stroke
            val arcSize = Size(diameter, diameter)
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = diameter / 2f
            val style = Stroke(stroke, cap = StrokeCap.Round)

            // Soft inner backdrop plate for depth
            drawCircle(
                color = accent.copy(alpha = .055f),
                radius = radius - stroke * 0.65f,
                center = center
            )
            // Track arc (270 deg horseshoe)
            drawArc(
                color = accent.copy(alpha = .13f),
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = style
            )
            val frac = shown.value.coerceIn(0f, 1f)
            val sweep = frac * 270f
            if (sweep > 0.5f) {
                val gradient = Brush.linearGradient(
                    colors = listOf(highlight, accent),
                    start = Offset(0f, size.height),
                    end = Offset(size.width, 0f)
                )
                drawArc(
                    brush = gradient,
                    startAngle = 135f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = style
                )
                // Crisp specular dot at the active tip
                val endRad = (135.0 + sweep) * PI / 180.0
                val tip = Offset(
                    x = center.x + (radius * cos(endRad)).toFloat(),
                    y = center.y + (radius * sin(endRad)).toFloat()
                )
                drawCircle(color = surfaceColor, radius = stroke * 0.24f, center = tip)
            }
        }
        Column(
            Modifier.semantics(mergeDescendants = true) {},
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                progress?.let { Format.num(it * 100f, 0) + "%" } ?: "—",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = accent
            )
            Text(
                if (overTarget) "已超标" else "已摄入",
                fontSize = 9.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DashboardStat(
    label: String,
    value: String,
    modifier: Modifier,
    alignCenter: Boolean = false,
    alignEnd: Boolean = false,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    val align = when {
        alignCenter -> Alignment.CenterHorizontally
        alignEnd -> Alignment.End
        else -> Alignment.Start
    }
    Column(modifier, horizontalAlignment = align, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = valueColor
        )
    }
}

private val HomeMetricStroke = 3.dp
private val HomeMetricInset = 2.dp

@Composable
internal fun HomeMetricProgress(
    label: String,
    progress: Float?,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary
) {
    val fraction = progress?.coerceIn(0f, 1f) ?: 0f
    androidx.compose.foundation.Canvas(modifier.fillMaxWidth().height(12.dp).semantics {
        contentDescription = if (progress == null) "$label 尚未设置目标" else "$label 目标进度 ${(fraction * 100).toInt()}%"
    }) {
        val stroke = HomeMetricStroke.toPx()
        val inset = HomeMetricInset.toPx()
        val start = androidx.compose.ui.geometry.Offset(inset, size.height / 2)
        val end = androidx.compose.ui.geometry.Offset(size.width - inset, size.height / 2)
        drawLine(tint.copy(alpha = .13f), start, end, stroke, androidx.compose.ui.graphics.StrokeCap.Round)
        if (fraction > 0f) drawLine(tint, start,
            androidx.compose.ui.geometry.Offset(start.x + (end.x - start.x) * fraction, end.y),
            stroke, androidx.compose.ui.graphics.StrokeCap.Round)
    }
}


