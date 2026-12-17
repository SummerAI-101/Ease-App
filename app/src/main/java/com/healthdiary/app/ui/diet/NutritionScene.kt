package com.healthdiary.app.ui.diet

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.R
import com.healthdiary.app.data.entity.FoodRecordEntity
import com.healthdiary.app.ui.components.EaseIcon
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.RollingNumber
import com.healthdiary.app.ui.components.rememberIntroFloatState
import com.healthdiary.app.ui.icons.EaseGlyph
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.ui.theme.ActivityGreenDark
import com.healthdiary.app.ui.theme.ActivityGreenLight
import com.healthdiary.app.ui.theme.ActivityPurpleDark
import com.healthdiary.app.ui.theme.ActivityPurpleLight
import com.healthdiary.app.ui.theme.LocalCustomWallpaper
import com.healthdiary.app.ui.theme.LocalDarkTheme
import com.healthdiary.app.ui.theme.wallpaperSurface
import com.healthdiary.app.util.Calculations
import com.healthdiary.app.util.Format
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class MacroTab { CARB, PROTEIN, FAT }

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NutritionScene(
    intake: Float,
    target: Float?,
    carbG: Float,
    proteinG: Float,
    fatG: Float,
    date: String,
    recipeMacroGoals: Triple<Float, Float, Float>?,
    records: List<FoodRecordEntity> = emptyList(),
    onCalorieDetail: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val haptic = LocalHapticFeedback.current
    val targetKcal = target?.takeIf { it.isFinite() && it > 0f }
    val (proteinGoal, carbGoal, fatGoal) = recipeMacroGoals ?: Calculations.macroGoals(targetKcal ?: 0f)
    val remaining = targetKcal?.minus(intake)
    val calorieInk = if ((remaining ?: 0f) < 0f) colors.error else colors.primary
    val carbColor = if (dark) androidx.compose.ui.graphics.Color(0xFF94C7FF) else androidx.compose.ui.graphics.Color(0xFF286BAD)
    val intakeBar = when {
        (remaining ?: 0f) < 0f -> colors.error
        dark -> androidx.compose.ui.graphics.Color(0xFFFFB582)
        else -> androidx.compose.ui.graphics.Color(0xFFD07836)
    }
    val proteinInk = lerp(if (dark) ActivityGreenDark else ActivityGreenLight, colors.onSurface, .18f)
    val fatInk = lerp(if (dark) ActivityPurpleDark else ActivityPurpleLight, colors.onSurface, .18f)
    val shape = RoundedCornerShape(20.dp)

    val sources = remember(records) {
        MacroTab.values().associateWith { tab ->
            val totals = mutableMapOf<String, Float>()
            for (food in records) {
                val grams = when (tab) {
                    MacroTab.CARB -> food.carb
                    MacroTab.PROTEIN -> food.protein
                    MacroTab.FAT -> food.fat
                }
                if (grams > .2f) totals[food.foodName] = (totals[food.foodName] ?: 0f) + grams
            }
            totals.entries.sortedByDescending { it.value }.take(3)
        }
    }
    var selectedMacroName by rememberSaveable(date) { mutableStateOf<String?>(null) }
    val selectedMacro = selectedMacroName?.let { runCatching { MacroTab.valueOf(it) }.getOrNull() }

    val headerInteraction = remember { MutableInteractionSource() }
    val headerPressed by headerInteraction.collectIsPressedAsState()
    val headerScale by animateFloatAsState(
        targetValue = if (headerPressed) 0.985f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 540f),
        label = "dietHeaderScale"
    )
    val calorieRatio = if (targetKcal != null && targetKcal > 0f) (intake / targetKcal).coerceIn(0f, 1f) else 0f
    val calorieProgress = rememberIntroFloatState(calorieRatio, date, animateOnEnter = true)

    Column(
        Modifier
            .fillMaxWidth()
            .wallpaperSurface(shape)
            .clip(shape)
            .then(if (LocalCustomWallpaper.current == null) Modifier.background(colors.surface) else Modifier)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        // 1. 「已摄入 / 热量目标」顶栏（与首页「今天还可摄入」完全一致的入场与变化滚动数字动效）
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { scaleX = headerScale; scaleY = headerScale }
                .clip(RoundedCornerShape(14.dp))
                .then(
                    if (onCalorieDetail != null) {
                        Modifier.clickable(
                            interactionSource = headerInteraction,
                            indication = null,
                            role = Role.Button
                        ) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCalorieDetail()
                        }
                    } else Modifier
                )
                .padding(horizontal = 2.dp, vertical = 2.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            stringResource(R.string.home_eaten),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant
                        )
                        if (targetKcal != null && targetKcal > 0f) {
                            val pct = ((intake / targetKcal) * 100f).roundToInt()
                            Text(
                                "$pct%",
                                style = MaterialTheme.typography.labelSmall,
                                color = calorieInk,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(calorieInk.copy(alpha = 0.10f))
                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        RollingNumber(
                            value = intake.toDouble(),
                            identity = date,
                            formatter = { Format.kcal(it.toFloat()) },
                            modifier = Modifier.alignByBaseline(),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = colors.onSurface,
                            compact = true,
                            animateOnEnter = true
                        )
                        Text(
                            "kcal",
                            Modifier.alignByBaseline(),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
                Column(
                    Modifier.weight(1f),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (targetKcal != null && remaining != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                stringResource(R.string.diet_calorie_goal, Format.kcal(targetKcal)),
                                style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant
                            )
                            if (onCalorieDetail != null) {
                                EaseIcon(
                                    EaseIcons.ChevronRight, null, Modifier.size(14.dp),
                                    tint = colors.onSurfaceVariant.copy(alpha = 0.65f)
                                )
                            }
                        }
                        Text(
                            stringResource(
                                if (remaining < 0f) R.string.diet_calorie_over else R.string.diet_calorie_remaining,
                                Format.kcal(abs(remaining))
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = calorieInk
                        )
                    } else {
                        Text(
                            stringResource(R.string.diet_nutrition_goals_unavailable),
                            style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant
                        )
                    }
                }
            }
            // 细长动态热量进度条
            if (targetKcal != null && targetKcal > 0f) {
                Canvas(
                    Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clearAndSetSemantics {}
                ) {
                    val ends = CornerRadius(size.height / 2f)
                    drawRoundRect(intakeBar.copy(alpha = 0.13f), cornerRadius = ends)
                    if (calorieProgress.value > 0f) {
                        drawRoundRect(
                            intakeBar,
                            size = Size(size.width * calorieProgress.value, size.height),
                            cornerRadius = ends
                        )
                    }
                }
            }
        }

        // 2. 可点选展开明细的三大营养素块（碳水 / 蛋白质 / 脂肪）
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val separateRows = maxWidth < 246.dp || LocalDensity.current.fontScale > 1.35f
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
                maxItemsInEachRow = if (separateRows) 1 else 3
            ) {
                MacroMetric(
                    label = R.string.diet_carbs,
                    icon = EaseIcons.Carb,
                    grams = carbG,
                    goal = carbGoal,
                    ink = carbColor,
                    date = date,
                    selected = selectedMacro == MacroTab.CARB,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedMacroName = if (selectedMacro == MacroTab.CARB) null else MacroTab.CARB.name
                    },
                    modifier = Modifier.weight(1f)
                )
                MacroMetric(
                    label = R.string.diet_protein,
                    icon = EaseIcons.Protein,
                    grams = proteinG,
                    goal = proteinGoal,
                    ink = proteinInk,
                    date = date,
                    selected = selectedMacro == MacroTab.PROTEIN,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedMacroName = if (selectedMacro == MacroTab.PROTEIN) null else MacroTab.PROTEIN.name
                    },
                    modifier = Modifier.weight(1f)
                )
                MacroMetric(
                    label = R.string.diet_fat,
                    icon = EaseIcons.CookingOil,
                    grams = fatG,
                    goal = fatGoal,
                    ink = fatInk,
                    date = date,
                    selected = selectedMacro == MacroTab.FAT,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedMacroName = if (selectedMacro == MacroTab.FAT) null else MacroTab.FAT.name
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 3. 点选营养素后流畅展开的内联详情（热量占比 + 距离目标 + 今日主要来源食物）
        // Keep the outgoing content until its fade completes without animating list height.
        AnimatedContent(
            targetState = selectedMacro,
            transitionSpec = { (fadeIn(tween(130)) togetherWith fadeOut(tween(85))).using(null) },
            label = "macroDetails"
        ) { tab ->
            if (tab != null) MacroBreakdownDrawer(
                tab, carbG, carbGoal, proteinG, proteinGoal, fatG, fatGoal,
                carbColor, proteinInk, fatInk, sources.getValue(tab)
            )
        }
    }
}

@Composable
private fun MacroMetric(
    label: Int,
    icon: EaseGlyph,
    grams: Float,
    goal: Float,
    ink: Color,
    date: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 560f),
        label = "macroTileScale"
    )
    val bgColor by animateColorAsState(
        targetValue = ink.copy(alpha = if (selected) 0.145f else 0.07f),
        animationSpec = tween(200),
        label = "macroTileBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) ink.copy(alpha = 0.48f) else Color.Transparent,
        animationSpec = tween(200),
        label = "macroTileBorder"
    )
    val amount = grams.takeIf { it.isFinite() && it > 0f } ?: 0f
    val hasGoal = goal.isFinite() && goal > 0f
    val ratio = if (hasGoal) (amount / goal).takeIf { it.isFinite() } ?: 0f else 0f
    val progress = rememberIntroFloatState(ratio.coerceIn(0f, 1f), date, animateOnEnter = true)
    val percent = if (hasGoal) "${Format.num(ratio * 100f)}%" else "—"
    val goalGrams = if (hasGoal) Format.grams(goal) else "—"
    val tileShape = RoundedCornerShape(13.dp)

    Column(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(tileShape)
            .background(bgColor, tileShape)
            .border(1.dp, borderColor, tileShape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            EaseIcon(icon, null, Modifier.size(13.dp), tint = ink)
            Text(
                stringResource(label), Modifier.weight(1f), style = MaterialTheme.typography.labelSmall,
                color = if (selected) colors.onSurface else colors.onSurfaceVariant,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1
            )
            Text(
                percent, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold,
                color = if (hasGoal) ink else colors.onSurfaceVariant, maxLines = 1
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                Format.grams(amount),
                Modifier.alignByBaseline(),
                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Text(
                "/ $goalGrams g", Modifier.alignByBaseline(),
                style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant,
                maxLines = 1
            )
        }
        if (hasGoal) {
            Canvas(Modifier.fillMaxWidth().height(3.dp).clearAndSetSemantics {}) {
                val ends = CornerRadius(size.height / 2f)
                drawRoundRect(ink.copy(alpha = .16f), cornerRadius = ends)
                if (progress.value > 0f) drawRoundRect(ink, size = Size(size.width * progress.value, size.height), cornerRadius = ends)
            }
        }
    }
}

@Composable
private fun MacroBreakdownDrawer(
    tab: MacroTab,
    carbG: Float,
    carbGoal: Float,
    proteinG: Float,
    proteinGoal: Float,
    fatG: Float,
    fatGoal: Float,
    carbInk: Color,
    proteinInk: Color,
    fatInk: Color,
    contributors: List<Map.Entry<String, Float>>
) {
    val colors = MaterialTheme.colorScheme
    val (name, grams, goal, kcalFactor, ink) = when (tab) {
        MacroTab.CARB -> listOf("碳水化合物", carbG, carbGoal, 4f, carbInk)
        MacroTab.PROTEIN -> listOf("蛋白质", proteinG, proteinGoal, 4f, proteinInk)
        MacroTab.FAT -> listOf("脂肪", fatG, fatGoal, 9f, fatInk)
    }
    val macroName = name as String
    val amount = (grams as Float).coerceAtLeast(0f)
    val goalVal = (goal as Float).coerceAtLeast(0f)
    val factor = kcalFactor as Float
    val accent = ink as Color

    val macroKcal = amount * factor
    val totalMacroKcal = (carbG.coerceAtLeast(0f) * 4f + proteinG.coerceAtLeast(0f) * 4f + fatG.coerceAtLeast(0f) * 9f).coerceAtLeast(1f)
    val sharePct = if (amount > 0f) ((macroKcal / totalMacroKcal) * 100f).roundToInt() else 0

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(accent.copy(alpha = 0.06f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(accent))
                Text(
                    "$macroName · 约 ${Format.kcal(macroKcal)} kcal（占 $sharePct%）",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurface,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (goalVal > 0f) {
                val diff = goalVal - amount
                Text(
                    if (diff >= 0.5f) "还差 ${Format.grams(diff)}g"
                    else if (diff <= -0.5f) "超出 ${Format.grams(abs(diff))}g"
                    else "刚好达标",
                    fontSize = 11.sp,
                    color = accent,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        if (contributors.isNotEmpty()) {
            HorizontalDivider(thickness = 0.5.dp, color = accent.copy(alpha = 0.16f))
            val topVal = contributors.first().value.coerceAtLeast(0.1f)
            contributors.forEach { (foodName, value) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        foodName,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        Modifier
                            .width(68.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.14f))
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth((value / topVal).coerceIn(0.08f, 1f))
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                    }
                    Text(
                        "${Format.grams(value)}g",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = colors.onSurface,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        } else {
            Text(
                "暂无${macroName}来源记录",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
        }
    }
}
