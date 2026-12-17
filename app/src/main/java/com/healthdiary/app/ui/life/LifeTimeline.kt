package com.healthdiary.app.ui.life

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.components.*
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.EaseIcon as Icon
import com.healthdiary.app.ui.icons.EaseIcons
import java.time.LocalTime
import com.healthdiary.app.ui.theme.InputFieldShape

internal data class LifeTimelineEntry(val id: String, val time: String, val moment: LifeMoment? = null, val source: LifeSource? = null)
internal fun timelineEntries(moments: List<LifeMoment>, sources: List<LifeSource>): List<LifeTimelineEntry> =
    (moments.map { LifeTimelineEntry(it.id, it.time.ifBlank { recordedLifeTime(it.created, it.date) }, moment = it) } +
        sources.map { LifeTimelineEntry(it.id, it.time, source = it) }).sortedWith(compareBy<LifeTimelineEntry> { it.time.ifBlank { "99:99" } }.thenBy { it.moment?.created ?: 0L }.thenBy { it.id })

@Composable
internal fun LifeTimelineCard(entry: LifeTimelineEntry, store: LifeStore, open: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.width(46.dp).padding(top = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(entry.time.ifBlank { "未记时" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(10.dp)); Box(Modifier.size(6.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = .5f), CircleShape))
        }
        Box(Modifier.weight(1f)) { EaseCard(modifier = Modifier.fillMaxWidth(), onClick = open) {
            val moment = entry.moment
            if (moment != null) {
                if (moment.photos.size == 1) LifePhoto(moment.photos.first(), store, Modifier.fillMaxWidth().aspectRatio(1.5f))
                else if (moment.photos.size > 1) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    moment.photos.forEach { LifePhoto(it, store, Modifier.width(180.dp).height(128.dp)) }
                }
                if (moment.state.isNotBlank()) Text(moment.state, Modifier.padding(top = if (moment.photos.isEmpty()) 0.dp else 10.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                if (moment.text.isNotBlank()) Text(moment.text, Modifier.padding(top = if (moment.photos.isEmpty() && moment.state.isBlank()) 0.dp else 8.dp), style = MaterialTheme.typography.bodyLarge, maxLines = 4, overflow = TextOverflow.Ellipsis)
            } else entry.source?.let { source ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(36.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = .08f), androidx.compose.foundation.shape.RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                        Icon(when (source.kind) { "food" -> EaseIcons.Restaurant; "exercise" -> if (source.text.contains("跑") || source.text.contains("步")) EaseIcons.DirectionsRun else EaseIcons.FitnessCenter; else -> EaseIcons.CalendarToday }, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                    }
                    Text(source.text, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Icon(EaseIcons.KeyboardArrowRight, "查看", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } }
    }
}

@Composable
internal fun LifeTimePicker(initial: String, dismiss: () -> Unit, choose: (String) -> Unit) {
    com.healthdiary.app.ui.agenda.TimePickerSheet(
        initial = initial,
        onConfirm = choose,
        onDismiss = dismiss
    )
}
