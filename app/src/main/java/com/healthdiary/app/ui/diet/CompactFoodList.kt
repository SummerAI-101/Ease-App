package com.healthdiary.app.ui.diet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.healthdiary.app.data.entity.FoodRecordEntity
import com.healthdiary.app.ui.collage.editablePosterRule

@Composable
internal fun CompactFoodList(
    foods: List<FoodRecordEntity>,
    ink: Color,
    arrows: Boolean,
    label: @Composable (FoodRecordEntity) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        foods.forEachIndexed { index, food ->
            key(food.id) {
                if (index > 0) {
                    Box(Modifier.fillMaxWidth().height(.5.dp).editablePosterRule(ink.copy(alpha = .18f)))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DishSlot(food, 42.dp, 42.dp, null)
                    if (arrows) FoodPointer("food-${food.id}", ink, Modifier.height(14.dp).weight(.13f))
                    Box(Modifier.weight(1f)) { label(food) }
                }
            }
        }
    }
}
