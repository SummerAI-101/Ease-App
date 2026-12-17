package com.healthdiary.app.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.agenda.iconOf
import com.healthdiary.app.ui.components.EaseCard
import com.healthdiary.app.ui.components.EaseCompactText as Text
import com.healthdiary.app.ui.components.EaseIcon as Icon
import com.healthdiary.app.ui.components.IconBadge
import com.healthdiary.app.ui.components.performSelectionTick
import com.healthdiary.app.ui.components.rememberMotionEnabled
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.ui.navigation.HomeFocus
import com.healthdiary.app.util.AgendaEntry
import com.healthdiary.app.util.AgendaKind
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.localizedCopy

internal fun LazyListScope.homeAgenda(
    date: String,
    agenda: List<AgendaEntry>,
    onOpen: () -> Unit,
    onOpenEntry: (AgendaEntry) -> Unit,
    onToggle: (AgendaEntry) -> Unit
) {
    item(key = HomeFocus.AGENDA_KEY) {
        HomeAgendaWideCard(date, agenda, onOpen, onOpenEntry, onToggle)
    }
}

@Composable
internal fun HomeAgendaWideCard(
    date: String,
    agenda: List<AgendaEntry>,
    onOpen: () -> Unit,
    onOpenEntry: (AgendaEntry) -> Unit,
    onToggle: (AgendaEntry) -> Unit
) {
    val pending = agenda.count { !it.done }
    val isToday = date == DateUtils.today()
    val colors = MaterialTheme.colorScheme
    if (agenda.isEmpty()) {
        // 无行程时收拢为单行轻巧入口，不占空荡荡的标题与大段空白
        EaseCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 15.dp, vertical = 12.dp),
            onClick = onOpen
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(EaseIcons.CalendarToday, null, Modifier.size(16.dp), tint = colors.primary)
                Text(
                    if (isToday) "今天的小计划" else "当天的小计划",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface
                )
                Text(
                    "暂无安排",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Text("去安排", style = MaterialTheme.typography.labelSmall, color = colors.primary)
                Icon(EaseIcons.KeyboardArrowRight, null, Modifier.size(15.dp), tint = colors.primary)
            }
        }
    } else {
        // 有行程时统一收进一张紧凑分组卡片，取消逐条拆分导致的页面过长
        EaseCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = 15.dp, end = 6.dp, top = 12.dp, bottom = 6.dp)
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(end = 9.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(EaseIcons.CalendarToday, null, Modifier.size(15.dp), tint = colors.primary)
                Text(
                    if (isToday) "今天的小计划" else "当天的小计划",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface
                )
                Text(
                    if (pending == 0) "已全部完成" else "$pending 项待完成",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onOpen)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("全部", style = MaterialTheme.typography.labelSmall, color = colors.primary)
                    Icon(EaseIcons.KeyboardArrowRight, null, Modifier.size(14.dp), tint = colors.primary)
                }
            }
            agenda.forEachIndexed { idx, entry ->
                if (idx > 0) {
                    HorizontalDivider(
                        modifier = Modifier.padding(end = 10.dp),
                        color = colors.outlineVariant.copy(alpha = 0.28f)
                    )
                }
                val canToggle = !entry.completedByTime &&
                    (isToday || !entry.isAuto || entry.kind != AgendaKind.CHECKIN)
                HomeAgendaRow(
                    entry = entry,
                    onOpen = { onOpenEntry(entry) },
                    onToggle = if (canToggle) ({ onToggle(entry) }) else null
                )
            }
        }
    }
}

@Composable
private fun HomeAgendaRow(entry: AgendaEntry, onOpen: () -> Unit, onToggle: (() -> Unit)?) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val view = LocalView.current
    val motion = rememberMotionEnabled()
    val strike by animateFloatAsState(
        targetValue = if (entry.done) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (!motion) 0 else if (entry.done) 260 else 190,
            delayMillis = if (motion && entry.done) 55 else 0,
            easing = FastOutSlowInEasing
        ),
        label = "agendaTitleStrike"
    )
    val titleInk by animateColorAsState(
        targetValue = if (entry.done) colors.onSurfaceVariant else colors.onSurface,
        animationSpec = tween(if (motion) 200 else 0),
        label = "agendaTitleInk"
    )
    var titleLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            Modifier
                .weight(1f)
                .clip(MaterialTheme.shapes.large)
                .clickable(onClick = onOpen)
                .padding(top = 8.dp, bottom = 8.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconBadge(iconOf(entry.kind), colors.primary, size = 30.dp, iconSize = 16.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        entry.title,
                        style = type.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = titleInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        onTextLayout = { titleLayout = it },
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .drawWithContent {
                                drawContent()
                                val layout = titleLayout ?: return@drawWithContent
                                val progress = strike
                                if (progress <= 0f) return@drawWithContent

                                for (line in 0 until layout.lineCount) {
                                    val left = layout.getLineLeft(line)
                                    val right = layout.getLineRight(line)
                                    if (right <= left) continue
                                    val rtl = layout.getParagraphDirection(layout.getLineStart(line)) == ResolvedTextDirection.Rtl
                                    val start = if (rtl) right else left
                                    val end = if (rtl) left else right
                                    val y = layout.getLineBaseline(line) -
                                        (layout.getLineBaseline(line) - layout.getLineTop(line)) * .33f
                                    drawLine(
                                        color = colors.primary,
                                        start = Offset(start, y),
                                        end = Offset(start + (end - start) * progress, y),
                                        strokeWidth = 1.3.dp.toPx(),
                                        cap = StrokeCap.Round
                                    )
                                }
                            }
                    )
                    if (entry.timeHhmm.isNotBlank()) {
                        Text(entry.timeHhmm, style = type.labelSmall, color = colors.primary)
                    }
                }
                if (entry.note.isNotBlank()) {
                    Text(
                        entry.note,
                        style = type.labelSmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        val action = localizedCopy(when {
            entry.done && onToggle != null -> "取消完成"
            entry.done -> "已完成"
            entry.isAuto && entry.kind == AgendaKind.WEIGHT -> "记录体重"
            else -> "完成"
        })
        Box(
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .semantics { contentDescription = "$action · ${entry.title}" }
                .toggleable(value = entry.done, enabled = onToggle != null, role = Role.Checkbox) {
                    if (onToggle != null) {
                        performSelectionTick(view)
                        onToggle()
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            HomeAgendaCheckmark(entry.done, motion)
        }
    }
}

@Composable
private fun HomeAgendaCheckmark(checked: Boolean, motion: Boolean) {
    val colors = MaterialTheme.colorScheme
    val progress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(if (!motion) 0 else if (checked) 220 else 170, easing = FastOutSlowInEasing),
        label = "agendaCheckmark"
    )
    val fill by animateColorAsState(
        targetValue = if (checked) colors.primary else colors.primary.copy(alpha = 0f),
        animationSpec = tween(if (!motion) 0 else if (checked) 130 else 200),
        label = "agendaCheckmarkFill"
    )
    val outline by animateColorAsState(
        targetValue = if (checked) colors.primary else colors.outline,
        animationSpec = tween(if (motion) 170 else 0),
        label = "agendaCheckmarkOutline"
    )

    Box(Modifier.size(20.dp).drawWithCache {
        val check = Path().apply {
            moveTo(size.width * .26f, size.height * .51f)
            lineTo(size.width * .43f, size.height * .67f)
            lineTo(size.width * .74f, size.height * .34f)
        }
        val measure = PathMeasure().apply { setPath(check, false) }
        val trace = Path()
        val border = 1.5.dp.toPx()
        val radius = size.minDimension / 2f - border / 2f
        val pen = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        onDrawBehind {
            drawCircle(fill, radius = radius)
            drawCircle(outline, radius = radius, style = Stroke(border))
            if (progress > 0f) {
                trace.reset()
                measure.getSegment(0f, measure.length * progress, trace)
                drawPath(trace, color = colors.onPrimary, style = pen)
            }
        }
    })
}
