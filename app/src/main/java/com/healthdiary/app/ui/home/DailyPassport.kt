package com.healthdiary.app.ui.home

import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.components.EaseCard
import com.healthdiary.app.ui.icons.EaseIcons

/** Collect a daily record, not a prescribed health target. Every stamp comes from real data. */
@Composable
fun DailyPassport(completed: List<Boolean>, onRecord: (Int) -> Unit, onBadges: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    EaseCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("这一页的记录小印章", style = MaterialTheme.typography.titleSmall)
                Text("${completed.count { it }} / 4 枚 · 按自己的节奏慢慢来", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            }
            TextButton(onClick = onBadges) { Text("徽章 ›", style = MaterialTheme.typography.labelMedium) }
        }
        Spacer(Modifier.height(14.dp))
        val icons = listOf(EaseIcons.Restaurant, EaseIcons.WaterDrop, EaseIcons.FitnessCenter, EaseIcons.MonitorWeight)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf("饮食", "喝水", "运动", "体重").forEachIndexed { index, label ->
                val fill by animateColorAsState(if (completed[index]) colors.primaryContainer else colors.surfaceVariant, label = "stampFill")
                val scale by animateFloatAsState(if (completed[index]) 1f else .94f, spring(dampingRatio = .75f), label = "stampScale")
                Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(fill).clickable { onRecord(index) }.padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(if (completed[index]) EaseIcons.CheckCircle else icons[index], null, tint = if (completed[index]) colors.primary else colors.onSurfaceVariant, modifier = Modifier.size(24.dp).graphicsLayer { scaleX = scale; scaleY = scale })
                    Spacer(Modifier.height(8.dp))
                    Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}
