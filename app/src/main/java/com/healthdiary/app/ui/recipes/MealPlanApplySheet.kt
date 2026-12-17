package com.healthdiary.app.ui.recipes

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.healthdiary.app.data.mealplan.MealPlan
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.SheetActions
import com.healthdiary.app.ui.components.SheetContentPadding
import com.healthdiary.app.ui.components.SheetGap
import com.healthdiary.app.ui.components.SheetSectionLabel
import com.healthdiary.app.ui.components.UnifiedDateBar
import com.healthdiary.app.util.DateUtils

/** Confirm the original menu and its start date. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun MealPlanApplySheet(
    plan: MealPlan,
    /** Average daily energy at the menu's listed portions. */
    kcalPerDay: Int,
    onDismiss: () -> Unit,
    onConfirm: (startDate: String) -> Unit
) {
    // 默认今天。用 rememberSaveable：转屏不该把用户挑的日期冲掉
    var startDate by rememberSaveable { mutableStateOf(DateUtils.today()) }
    val endDate = DateUtils.addDays(startDate, plan.daysCount - 1)

    AppBottomSheet(onDismiss = onDismiss, scrollable = true) {
        androidx.compose.foundation.layout.Column(SheetContentPadding) {
            Text(
                "使用「${plan.name}」",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            SheetGap(10.dp)

            Row(Modifier.fillMaxWidth()) {
                Text(
                    "共 ${plan.daysCount} 天",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "约 $kcalPerDay kcal/天",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                "${DateUtils.display(startDate)} 起 · 到 ${DateUtils.display(endDate)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline
            )

            SheetGap(12.dp)
            SheetSectionLabel("开始日期")
            UnifiedDateBar(date = startDate, onDateChange = { startDate = it })
            SheetGap(8.dp)

            Text(
                "启用期间，减脂计划和每日评估会跟随当天食谱。实际吃了什么，照常到饮食页记录。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            SheetGap(14.dp)
            SheetActions(
                confirmText = "确认套用",
                onConfirm = { onConfirm(startDate) },
                onDismiss = onDismiss
            )
        }
    }
}
