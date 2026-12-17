package com.healthdiary.app.ui.diet

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.data.nutrition.RecordedNutrition
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.util.Format

@Composable
internal fun MealNutritionPanel(
    nutrition: RecordedNutrition?,
    modifier: Modifier = Modifier,
    onEdit: (() -> Unit)? = null,
    actionLabel: String = "编辑食物",
    complete: Boolean = true,
    filled: Boolean = false,
    extraNutrients: (@Composable () -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth()
        .then(if (filled) Modifier.background(colors.surfaceContainerLow, RoundedCornerShape(20.dp)) else Modifier)
        .padding(horizontal = if (filled) 16.dp else 0.dp, vertical = if (filled) 12.dp else 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.fillMaxWidth()) {
            Row(
                Modifier.align(Alignment.Center),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    nutrition?.let { Format.kcal(it.kcal) } ?: "—",
                    fontSize = 28.sp,
                    lineHeight = 32.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "kcal",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }
            onEdit?.let { edit ->
                TextButton(onClick = edit, modifier = Modifier.align(Alignment.CenterEnd),
                    contentPadding = PaddingValues(horizontal = 4.dp)) {
                    Text(actionLabel, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        if (!complete) Text("当前合计已知营养", style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant, modifier = Modifier.align(Alignment.CenterHorizontally))
        if (filled) HorizontalDivider(color = colors.outlineVariant.copy(alpha = .35f))
        if (nutrition != null) MealMacroRow(nutrition, prominent = true)
        else FoodNutrientRow(listOf("碳水" to "—", "蛋白质" to "—", "脂肪" to "—"), prominent = true)
        extraNutrients?.invoke()
    }
}
