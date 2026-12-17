package com.healthdiary.app.ui.components


import com.healthdiary.app.ui.components.EaseText as Text

import com.healthdiary.app.ui.theme.wallpaperTextProtection

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.healthdiary.app.ui.icons.EaseGlyph
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.ui.icons.EaseIcons

/** Sizes and hierarchy match the approved browser prototype's section-head/list-row. */
@Composable
fun DesignSection(title: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    if (com.healthdiary.app.ui.theme.LocalOpenWallpaper.current && !com.healthdiary.app.ui.theme.LocalWallpaperGroup.current) {
        com.healthdiary.app.ui.theme.OpenWallpaperRegion(modifier) { DesignSection(title, Modifier, action) }
        return
    }
    Row(modifier.wallpaperTextProtection().fillMaxWidth().padding(top = 18.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        action?.invoke()
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun DesignRow(icon: EaseGlyph, title: String, detail: String = "", value: String? = null,
              modifier: Modifier = Modifier, danger: Boolean = false, onLongClick: (() -> Unit)? = null,
              iconTint: Color = Color.Unspecified, onClick: () -> Unit) {
    if (com.healthdiary.app.ui.theme.LocalOpenWallpaper.current && !com.healthdiary.app.ui.theme.LocalWallpaperGroup.current) {
        com.healthdiary.app.ui.theme.OpenWallpaperRegion(modifier) {
            DesignRow(icon, title, detail, value, Modifier, danger, onLongClick, iconTint, onClick)
        }
        return
    }
    val colors = MaterialTheme.colorScheme
    val tap = if (onLongClick != null) Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick) else Modifier.clickable(onClick = onClick)
    Row(modifier.wallpaperTextProtection().fillMaxWidth().heightIn(min = 62.dp).then(tap).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val hasTint = iconTint != Color.Unspecified
        val badgeColor = if (hasTint) iconTint.copy(alpha = .14f) else colors.primaryContainer
        Box(Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).then(if (com.healthdiary.app.ui.theme.LocalOpenWallpaper.current) Modifier else Modifier.background(badgeColor)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = if (hasTint) iconTint else if (danger) colors.error else colors.primary, modifier = Modifier.size(18.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = if (danger) colors.error else colors.onSurface)
            if (detail.isNotBlank()) Text(com.healthdiary.app.util.AppCopy.notice(detail), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, modifier = Modifier.padding(top = 5.dp))
        }
        value?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant) }
        Icon(EaseIcons.KeyboardArrowRight, null, tint = colors.outline, modifier = Modifier.size(15.dp))
    }
}

@Composable
fun DesignToggle(title: String, detail: String = "", checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.wallpaperTextProtection().fillMaxWidth().heightIn(min = 62.dp).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            if (detail.isNotBlank()) Text(com.healthdiary.app.util.AppCopy.notice(detail), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 5.dp))
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun DesignNotice(title: String, body: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = .55f)).padding(16.dp)) {
        Text(title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Text(com.healthdiary.app.util.AppCopy.notice(body), fontSize = 10.sp, lineHeight = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
fun DesignSegments(
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val colors = MaterialTheme.colorScheme
    val custom = com.healthdiary.app.ui.theme.LocalCustomWallpaper.current != null
    Row(modifier.wallpaperTextProtection().fillMaxWidth().clip(RoundedCornerShape(11.dp))
        .background(if (custom) Color.Transparent else colors.surfaceVariant)
        .padding(3.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        labels.forEachIndexed { index, label ->
            Box(Modifier.weight(1f).heightIn(min = 40.dp).fillMaxHeight().clip(RoundedCornerShape(8.dp))
                .background(if (index == selected) colors.surface else colors.surface.copy(alpha = 0f))
                .clickable(enabled = enabled) { onSelect(index) }, contentAlignment = Alignment.Center) {
                Text(label, style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 3.dp), textAlign = TextAlign.Center,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                    color = if (index == selected) colors.primary else colors.onSurfaceVariant)
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun DesignDateField(
    date: String, onDateChange: (String) -> Unit, modifier: Modifier = Modifier,
    title: String = "记录日期", onTodayClick: (() -> Unit)? = null
) {
    var open by remember { mutableStateOf(false) }
    Column(modifier) {
        DesignRow(EaseIcons.CalendarToday, title, com.healthdiary.app.util.DateUtils.display(date)) { open = true }
    }
    if (open) {
        var month by remember { mutableStateOf(com.healthdiary.app.util.DateUtils.startOfMonth(date)) }
        AppBottomSheet(onDismiss = { open = false }, scrollable = true) {
            SheetHeader("选择日期", { open = false })
            Column(Modifier.padding(horizontal = 20.dp)) {
                MonthCalendar(monthAnchor = month, onMonthChange = { month = it }, selectedDate = date,
                    onSelectDate = { onDateChange(it); open = false }, hasRecord = { false },
                    accent = MaterialTheme.colorScheme.primary, enter = remember { androidx.compose.runtime.mutableFloatStateOf(1f) })
                TextButton({ onTodayClick?.invoke() ?: onDateChange(com.healthdiary.app.util.DateUtils.today()); open = false }) { Text("回到今天") }
            }
        }
    }
}
