package com.healthdiary.app.ui.diet

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.data.entity.FoodRecordEntity
import com.healthdiary.app.data.nutrition.RecordedNutrition
import com.healthdiary.app.data.nutrition.source.decodeBooheeNutrients
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.FoodSticker
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format
import com.healthdiary.app.util.MealType

@Composable
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
internal fun FoodStickerDetails(record: FoodRecordEntity,
                               onDismiss: () -> Unit, onEdit: () -> Unit) {
    val tip = remember(record) { savedMealTip(record) }
    val nutrients = remember(record.booheeNutrientsJson) { decodeBooheeNutrients(record.booheeNutrientsJson) }
    val timeText = remember(record.date, record.mealType, record.createdAt) {
        listOf(
            DateUtils.display(record.date),
            MealType.label(record.mealType),
            DateUtils.hhmm(record.createdAt).takeIf { record.createdAt > 0L }
        ).filterNotNull().joinToString(" · ")
    }
    AppBottomSheet(onDismiss = onDismiss, scrollable = true) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 标题 + 左上角时间（紧贴饮食详情下方） + 右侧编辑按钮
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        "饮食详情",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        timeText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(
                    onClick = onEdit,
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                    modifier = Modifier.height(36.dp)
                ) {
                    Text("编辑", style = MaterialTheme.typography.labelLarge)
                }
            }
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier.fillMaxWidth().heightIn(min = 84.dp, max = 128.dp),
                contentAlignment = Alignment.Center
            ) {
                FoodSticker(
                    record.imagePath,
                    seed = record.id,
                    foodName = record.foodName,
                    maxWidth = 196.dp,
                    maxHeight = 124.dp,
                    tallMaxHeight = 124.dp
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                record.foodName,
                fontSize = 19.sp,
                lineHeight = 25.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "${Format.grams(record.grams)} g",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                )
                record.price?.let { price ->
                    Text(
                        "¥${Format.money(price)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(50))
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            val portion = RecordedNutrition(record.kcal, record.protein, record.carb, record.fat)
            MealNutritionPanel(portion, filled = true, extraNutrients = {
                SavedFoodExtraNutrition(nutrients, record.grams)
            })
            tip?.let {
                Spacer(Modifier.height(10.dp))
                MealTipsCard(it, compact = true)
            }
        }
    }
}

@Composable
internal fun MealMacroRow(nutrition: RecordedNutrition, modifier: Modifier = Modifier, prominent: Boolean = false) {
    FoodNutrientRow(listOf(
        "碳水" to "${Format.grams(nutrition.carb)} g",
        "蛋白质" to "${Format.grams(nutrition.protein)} g",
        "脂肪" to "${Format.grams(nutrition.fat)} g"
    ), modifier, prominent)
}
