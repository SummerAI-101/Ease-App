@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.healthdiary.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.components.EaseText as Text

/** General adult guidance, separate from the per-food nutrition lookup sources. */
@Composable
fun WhoNutritionReferenceSheet(onDismiss: () -> Unit) {
    AppBottomSheet(onDismiss = onDismiss, scrollable = true) {
        SheetHeader("WHO 营养参考", onDismiss)
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("世界卫生组织 · 成人膳食建议", style = MaterialTheme.typography.titleMedium)
            Text("按全天饮食理解以下建议 结合食物种类、份量与个人需要搭配",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            WhoGuidanceRow("蔬菜和水果", "每天至少 400 g", "多样搭配，也可选择不额外加糖或高盐的冷冻、罐装蔬果。")
            WhoGuidanceRow("膳食纤维", "每天至少 25 g", "主要来自全谷物、豆类、蔬菜和水果。")
            WhoGuidanceRow("食盐与钠", "食盐每天少于 5 g", "相当于钠少于 2000 mg；也包括酱料和加工食品中的盐。")
            WhoGuidanceRow("游离糖", "少于全天能量的 10%", "进一步降至 5% 或更低可能有额外益处。包括添加糖及蜂蜜、糖浆、果汁中的糖，不等于总碳水。")
            WhoGuidanceRow("脂肪的选择", "饱和脂肪不超过能量的 10%", "反式脂肪不超过 1%；优先选择不饱和脂肪，避免工业生产的反式脂肪。")
            HorizontalDivider()
            Text("官方来源", style = MaterialTheme.typography.titleSmall)
            Text("WHO《健康饮食》（2026-01-26）与《减少钠摄入》（2026-05-11） 核对日期 2026-10-24",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun WhoGuidanceRow(title: String, target: String, detail: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(target, style = MaterialTheme.typography.titleSmall)
        Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
