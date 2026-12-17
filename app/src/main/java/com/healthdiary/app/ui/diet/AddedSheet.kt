@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.healthdiary.app.ui.diet

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.healthdiary.app.R
import com.healthdiary.app.ui.components.*
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.util.Format
import com.healthdiary.app.util.MealType

@Composable
internal fun AddedSheet(
    mealType: String,
    onMealChange: (String) -> Unit,
    adds: Map<String, List<SessionAdd>>,
    onResize: (key: String, add: SessionAdd, newGrams: Float) -> Unit,
    onDelete: (key: String, add: SessionAdd) -> Unit,
    onDone: () -> Unit,
    onDismiss: () -> Unit
) {
    val rows = adds.entries.flatMap { (id, entries) -> entries.map { id to it } }
    val colors = MaterialTheme.colorScheme
    val swipe = remember(mealType) { RecordSwipeState() }
    var editing by remember { mutableStateOf<Pair<String, SessionAdd>?>(null) }
    AppBottomSheet(onDismiss = onDismiss, scrollable = true) {
        SheetHeader("已选食物", onDismiss)
        Column(SheetBodyPadding.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MealType.all.forEach { meal ->
                    AppChip(MealType.label(meal), meal == mealType, { onMealChange(meal) }, style = ChipStyle.Solid)
                }
            }
            if (rows.isEmpty()) {
                EaseText("这一餐暂无本次添加的食物", Modifier.padding(vertical = 14.dp),
                    style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
            rows.forEach { (id, add) ->
                key(add.id) {
                    RecordSwipeRow(add.id.toString(), swipe, { onDelete(id, add) }) {
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.surfaceContainerLow)
                                .clickable { swipe.revealedKey = null; editing = id to add }.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FoodSticker(add.imagePath, seed = add.name.hashCode().toLong(), foodName = add.name,
                                category = add.category, maxWidth = 36.dp, maxHeight = 36.dp)
                            Column(Modifier.weight(1f)) {
                                EaseText(add.name, style = MaterialTheme.typography.titleSmall)
                                EaseText("${Format.grams(add.grams)} g", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                            }
                            EaseText("${Format.kcal(add.kcal)} kcal", style = MaterialTheme.typography.labelLarge, color = colors.primary)
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                EaseText("${rows.size} 项食物", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                EaseText(stringResource(R.string.added_total, Format.kcal(QuickAddSession.totalKcal(adds))),
                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }
            EasePrimaryButton(stringResource(R.string.add_summary_done), onDone, Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
        }
    }

    editing?.let { (id, add) ->
        key(add.id) {
            EditFoodWeightSheet(add.name, add.grams, onApply = { onResize(id, add, it) }, onDismiss = { editing = null })
        }
    }
}
