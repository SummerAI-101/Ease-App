package com.healthdiary.app.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.data.entity.NoteEntity
import com.healthdiary.app.data.entity.SleepRecordEntity
import com.healthdiary.app.ui.components.EaseCard
import com.healthdiary.app.ui.components.EaseCompactText as Text
import com.healthdiary.app.ui.components.EaseIcon as Icon
import com.healthdiary.app.ui.components.MetricValue
import com.healthdiary.app.ui.components.weightProgress
import com.healthdiary.app.ui.icons.EaseGlyph
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.ui.theme.LocalDarkTheme
import com.healthdiary.app.ui.theme.WallpaperRole
import com.healthdiary.app.util.AgendaEntry
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format
import kotlin.math.abs

/** 双列小卡紧凑比例（约 3:2），避免卡片过高、内部留白空洞。 */
internal val SquareWidgetAspectRatio = 1.48f

/** 通用紧凑双列小卡骨架：上图标标题+轻箭头 + 中核心大字/细进度条 + 下轻说明，紧凑利落无空洞。 */
@Composable
internal fun HomeSquareTile(
    label: String,
    value: String,
    unit: String,
    hint: String,
    icon: EaseGlyph,
    tint: Color,
    modifier: Modifier = Modifier,
    progress: Float? = null,
    themedIcon: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    EaseCard(
        modifier = modifier.aspectRatio(SquareWidgetAspectRatio),
        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 10.dp),
        onClick = onClick,
        wallpaperRole = WallpaperRole.GLASS
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(tint.copy(alpha = 0.13f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (themedIcon == null) Icon(icon, null, tint = tint, modifier = Modifier.size(14.dp))
                    else themedIcon()
                }
                Spacer(Modifier.width(7.dp))
                Text(
                    label,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    EaseIcons.ChevronRight,
                    null,
                    modifier = Modifier.size(13.dp),
                    tint = colors.outline.copy(alpha = 0.65f)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                MetricValue(value, unit)
                if (progress != null) {
                    HomeMetricProgress(label, progress, tint = tint)
                }
            }

            Text(
                hint,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** 通用横条宽卡骨架：左图标+标题与说明 + 右核心数值（可选下方细进度条），清爽省高度。 */
@Composable
internal fun HomeWideStatCard(
    label: String,
    value: String,
    unit: String,
    hint: String,
    icon: EaseGlyph,
    tint: Color,
    modifier: Modifier = Modifier,
    progress: Float? = null,
    themedIcon: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    EaseCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 13.dp),
        onClick = onClick,
        wallpaperRole = WallpaperRole.GLASS
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(tint.copy(alpha = 0.11f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (themedIcon == null) Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
                    else themedIcon()
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                    Text(hint, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        value,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = colors.onSurface
                    )
                    if (unit.isNotBlank()) {
                        Text(
                            unit,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }
                }
            }
            if (progress != null) {
                HomeMetricProgress(label, progress, tint = tint)
            }
        }
    }
}

/** 能量概览 — 方形紧凑版。 */
@Composable
internal fun HomeEnergySquareCard(
    needsProfile: Boolean,
    intake: Float,
    target: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val remaining = target - intake
    val over = remaining < 0f && target > 0f
    val accent = if (over) colors.error else HomeWidgetId.ENERGY.accent(dark)
    val progress = if (!needsProfile && target > 0f) (intake / target).coerceIn(0f, 1f) else null
    HomeSquareTile(
        label = "饮食热量",
        value = if (needsProfile) "待设置" else Format.kcal(abs(remaining)),
        unit = if (needsProfile) "" else "kcal",
        hint = when {
            needsProfile -> "完善资料开启目标"
            over -> "已超出目标"
            else -> "已摄入 ${Format.kcal(intake)} kcal"
        },
        icon = EaseIcons.Bolt,
        tint = accent,
        modifier = modifier,
        progress = progress,
        onClick = onClick
    )
}

/** 减重进度 — 方形紧凑版。 */
@Composable
internal fun HomeWeightProgressSquareCard(
    initialWeight: Float,
    currentWeight: Float,
    targetWeight: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val accent = HomeWidgetId.WEIGHT_PROGRESS.accent(LocalDarkTheme.current)
    val hasData = initialWeight > 0f && currentWeight > 0f && targetWeight > 0f
    val prog = if (hasData) weightProgress(initialWeight, currentWeight, targetWeight) else 0f
    val delta = if (hasData) initialWeight - currentWeight else 0f
    val pctText = if (!hasData) "—" else Format.num(prog.coerceIn(0f, 1f) * 100f, 0)
    HomeSquareTile(
        label = "减重进度",
        value = pctText,
        unit = if (hasData) "%" else "",
        hint = when {
            !hasData -> "去设置目标体重"
            delta > 0.05f -> "已减 ${Format.weight(delta)} · 目标 ${Format.weight(targetWeight)}"
            else -> "目标 ${Format.weight(targetWeight)} kg"
        },
        icon = EaseIcons.Flag,
        tint = accent,
        modifier = modifier,
        progress = if (hasData) prog else null,
        onClick = onClick
    )
}

/** 本月收支卡片（支持方形 / 横条）。 */
@Composable
internal fun HomeExpenseWidgetCard(
    monthExpense: Double,
    expenseCount: Int,
    size: HomeCardSize,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val accent = HomeWidgetId.EXPENSES.accent(LocalDarkTheme.current)
    val valueText = if (monthExpense <= 0.0) "0" else Format.money(monthExpense)
    val hintText = if (expenseCount > 0) "本月共 $expenseCount 笔支出" else "记一笔日常开销"
    if (size == HomeCardSize.SQUARE) {
        HomeSquareTile(
            label = "收支账本",
            value = "¥$valueText",
            unit = "",
            hint = hintText,
            icon = EaseIcons.Wallet,
            tint = accent,
            modifier = modifier,
            onClick = onClick
        )
    } else {
        HomeWideStatCard(
            label = "收支账本",
            value = "¥$valueText",
            unit = "",
            hint = hintText,
            icon = EaseIcons.Wallet,
            tint = accent,
            modifier = modifier,
            onClick = onClick
        )
    }
}

/** 最近睡眠卡片（支持方形 / 横条）。 */
@Composable
internal fun HomeSleepWidgetCard(
    latestSleep: SleepRecordEntity?,
    size: HomeCardSize,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val accent = HomeWidgetId.SLEEP.accent(LocalDarkTheme.current)
    val hours = latestSleep?.let { Format.num(it.durationMinutes / 60f, 1) } ?: "—"
    val hintText = latestSleep?.let { "${it.sleepTime}–${it.wakeTime} · ${DateUtils.display(it.date)}" } ?: "去记录睡眠作息"
    val progress = latestSleep?.let { (it.durationMinutes / 480f).coerceIn(0f, 1f) }
    if (size == HomeCardSize.SQUARE) {
        HomeSquareTile(
            label = "睡眠",
            value = hours,
            unit = if (latestSleep != null) "h" else "",
            hint = hintText,
            icon = EaseIcons.Bedtime,
            tint = accent,
            modifier = modifier,
            progress = progress,
            onClick = onClick
        )
    } else {
        HomeWideStatCard(
            label = "睡眠",
            value = hours,
            unit = if (latestSleep != null) "小时" else "",
            hint = hintText,
            icon = EaseIcons.Bedtime,
            tint = accent,
            modifier = modifier,
            progress = progress,
            onClick = onClick
        )
    }
}

/** 今日运动卡片（支持方形 / 横条）。 */
@Composable
internal fun HomeWorkoutWidgetCard(
    workoutKcal: Float,
    workoutGoal: Int,
    size: HomeCardSize,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val accent = HomeWidgetId.WORKOUT.accent(LocalDarkTheme.current)
    val valueText = if (workoutKcal > 0f) Format.kcal(workoutKcal) else "0"
    val hintText = if (workoutGoal > 0) "目标 $workoutGoal kcal" else "去记录今日运动"
    val progress = if (workoutGoal > 0) (workoutKcal / workoutGoal).coerceIn(0f, 1f) else null
    if (size == HomeCardSize.SQUARE) {
        HomeSquareTile(
            label = "运动",
            value = valueText,
            unit = "kcal",
            hint = hintText,
            icon = EaseIcons.DirectionsRun,
            tint = accent,
            modifier = modifier,
            progress = progress,
            onClick = onClick
        )
    } else {
        HomeWideStatCard(
            label = "运动",
            value = valueText,
            unit = "kcal",
            hint = hintText,
            icon = EaseIcons.DirectionsRun,
            tint = accent,
            modifier = modifier,
            progress = progress,
            onClick = onClick
        )
    }
}

/** 打卡连击卡片（支持方形 / 横条）。 */
@Composable
internal fun HomeCheckinWidgetCard(
    totalDays: Int,
    streakDays: Int,
    size: HomeCardSize,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val accent = HomeWidgetId.CHECKIN.accent(LocalDarkTheme.current)
    val hintText = if (totalDays > 0) "累计坚持 $totalDays 天" else "记录今天开启连击"
    if (size == HomeCardSize.SQUARE) {
        HomeSquareTile(
            label = "打卡连击",
            value = streakDays.toString(),
            unit = "天",
            hint = hintText,
            icon = EaseIcons.LocalFireDepartment,
            tint = accent,
            modifier = modifier,
            onClick = onClick
        )
    } else {
        HomeWideStatCard(
            label = "打卡连击",
            value = streakDays.toString(),
            unit = "天连续",
            hint = hintText,
            icon = EaseIcons.LocalFireDepartment,
            tint = accent,
            modifier = modifier,
            onClick = onClick
        )
    }
}

/** 最近笔记卡片（支持方形 / 横条）。 */
@Composable
internal fun HomeNotesWidgetCard(
    latestNote: NoteEntity?,
    size: HomeCardSize,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val accent = HomeWidgetId.NOTES.accent(LocalDarkTheme.current)
    val snippet = latestNote?.content?.trim()?.replace('\n', ' ')?.takeIf { it.isNotBlank() } ?: "写下今天的想法或小事"
    val dateHint = latestNote?.let { DateUtils.display(it.date) } ?: "随手记"
    if (size == HomeCardSize.SQUARE) {
        EaseCard(
            modifier = modifier.aspectRatio(SquareWidgetAspectRatio),
            contentPadding = PaddingValues(horizontal = 13.dp, vertical = 10.dp),
            onClick = onClick,
            wallpaperRole = WallpaperRole.GLASS
        ) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Box(
                        Modifier.size(24.dp).clip(RoundedCornerShape(7.dp)).background(accent.copy(alpha = 0.13f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(EaseIcons.AllNotes, null, Modifier.size(14.dp), tint = accent)
                    }
                    Text("手记笔记", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = colors.onSurface, fontWeight = FontWeight.SemiBold)
                    Icon(EaseIcons.ChevronRight, null, Modifier.size(13.dp), tint = colors.outline.copy(alpha = 0.65f))
                }
                Text(
                    snippet,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(dateHint, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
        }
    } else {
        EaseCard(
            modifier = modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 13.dp),
            onClick = onClick,
            wallpaperRole = WallpaperRole.GLASS
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.13f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(EaseIcons.AllNotes, null, Modifier.size(18.dp), tint = accent)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("手记笔记", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Text(dateHint, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                    }
                    Text(
                        snippet,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(EaseIcons.KeyboardArrowRight, null, Modifier.size(15.dp), tint = colors.outline)
            }
        }
    }
}

/** 今日小计划 — 方形紧凑版。 */
@Composable
internal fun HomeAgendaSquareCard(
    agenda: List<AgendaEntry>,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val accent = HomeWidgetId.AGENDA.accent(LocalDarkTheme.current)
    val pending = agenda.count { !it.done }
    val done = agenda.count { it.done }
    val progress = if (agenda.isNotEmpty()) done.toFloat() / agenda.size else null
    HomeSquareTile(
        label = "今日小计划",
        value = if (agenda.isEmpty()) "0" else "$done/${agenda.size}",
        unit = if (agenda.isEmpty()) "项" else "",
        hint = when {
            agenda.isEmpty() -> "去安排小计划"
            pending == 0 -> "已全部完成"
            else -> "还有 $pending 项待办"
        },
        icon = EaseIcons.CalendarToday,
        tint = accent,
        modifier = modifier,
        progress = progress,
        onClick = onClick
    )
}

/** 评估与计划 — 方形紧凑版。 */
@Composable
internal fun HomeQuickLinksSquareCard(
    modifier: Modifier = Modifier,
    onAssessment: () -> Unit,
    onReports: () -> Unit,
    onPlan: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    EaseCard(
        modifier = modifier.aspectRatio(SquareWidgetAspectRatio),
        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 9.dp),
        wallpaperRole = WallpaperRole.GLASS
    ) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            listOf(
                Triple(EaseIcons.AutoAwesome, "每日评估" to HomeWidgetId.QUICK_LINKS.accent(dark), onAssessment),
                Triple(EaseIcons.BarChart, "趋势周报" to HomeWidgetId.WATER.accent(dark), onReports),
                Triple(EaseIcons.Flag, "我的计划" to HomeWidgetId.WEIGHT.accent(dark), onPlan)
            ).forEach { (ic, meta, act) ->
                val (label, rowTint) = meta
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(rowTint.copy(alpha = if (dark) 0.12f else 0.08f))
                        .clickable(onClick = act)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(ic, null, Modifier.size(13.dp), tint = rowTint)
                    Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Medium, color = colors.onSurface, modifier = Modifier.weight(1f))
                    Icon(EaseIcons.KeyboardArrowRight, null, Modifier.size(12.dp), tint = colors.outline)
                }
            }
        }
    }
}

/** 当方形小卡数量为奇数时，右侧自动呈现优雅虚线「添个小卡」占位，点一下直达首页自定义！ */
@Composable
internal fun HomeAddSlotTile(
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = modifier
            .aspectRatio(SquareWidgetAspectRatio)
            .clip(shape)
            .background(colors.onSurface.copy(alpha = 0.024f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawRoundRect(
                color = colors.outlineVariant.copy(alpha = 0.55f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(22.dp.toPx(), 22.dp.toPx()),
                style = Stroke(
                    width = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                )
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(colors.primary.copy(alpha = 0.10f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(EaseIcons.Add, null, Modifier.size(17.dp), tint = colors.primary)
            }
            Text("自定义卡片", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        }
    }
}
