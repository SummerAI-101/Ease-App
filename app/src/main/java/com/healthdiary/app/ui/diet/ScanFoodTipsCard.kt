@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.healthdiary.app.ui.diet

import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.SheetHeader
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.icons.EaseIcons

@Composable
internal fun ScanFoodTipsCard(items: List<ScanItem>, state: ScanFoodTipsState) {
    val currentKey = foodTipsKey(items)
    val tips = if (state.key == currentKey) state.tips else remember(items) { localMealFoodTips(items) }
    tips.singleOrNull()?.let { MealTipsCard(it, state.key == currentKey && state.generating) }
}

@Composable
internal fun MealTipsCard(tip: ScanFoodTip, generating: Boolean = false, compact: Boolean = false) {
    var reference by remember { mutableStateOf<ScanFoodTip?>(null) }
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth()
            .background(colors.primary.copy(alpha = .06f), RoundedCornerShape(18.dp))
            .padding(start = 16.dp, end = 12.dp, top = 11.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(EaseIcons.AutoAwesome, null, Modifier.size(16.dp), tint = colors.primary)
            Spacer(Modifier.width(6.dp))
            Text(
                "饮食建议",
                style = MaterialTheme.typography.titleSmall,
                color = colors.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (generating) Text("生成中…", style = MaterialTheme.typography.labelSmall, color = colors.primary)
            if (compact) {
                TextButton(
                    onClick = { reference = tip },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.height(28.dp)
                ) { Text("查看依据", style = MaterialTheme.typography.labelSmall) }
            } else {
                IconButton(onClick = { reference = tip }, modifier = Modifier.size(32.dp)) {
                    Icon(EaseIcons.Info, "WHO 建议依据", Modifier.size(17.dp), tint = colors.onSurfaceVariant)
                }
            }
        }
        Text(
            tip.advice,
            style = MaterialTheme.typography.bodyMedium,
            color = if (compact) colors.onSurfaceVariant else colors.onSurface,
            modifier = Modifier.padding(end = 4.dp)
        )
    }
    reference?.let { tip ->
        val uri = LocalUriHandler.current
        AppBottomSheet(onDismiss = { reference = null }, scrollable = true) {
            SheetHeader("WHO 建议依据", { reference = null })
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(tip.name, style = MaterialTheme.typography.titleMedium)
                Text(tip.principle.title, style = MaterialTheme.typography.titleSmall, color = colors.primary)
                Text(tip.principle.guidance, style = MaterialTheme.typography.bodyLarge)
                Text("这是成人全天的一般膳食原则 用于理解搭配与做法；这份食物的营养数据来自当前识别与记录估算",
                    style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                HorizontalDivider(color = colors.outlineVariant)
                Text("WHO《健康饮食》 · 2026-01-26", style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant)
                TextButton(onClick = { uri.openUri(WHO_HEALTHY_DIET_URL) }) { Text("查看 WHO 官方原文") }
            }
        }
    }
}
