package com.healthdiary.app.ui.diet

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.healthdiary.app.R
import com.healthdiary.app.data.FoodUnit
import com.healthdiary.app.data.FoodUnitSpec
import com.healthdiary.app.data.FoodUnitStore
import com.healthdiary.app.data.FoodUnits
import com.healthdiary.app.data.entity.FoodEntity
import com.healthdiary.app.data.gramsApproxText
import com.healthdiary.app.data.oneServingText
import com.healthdiary.app.data.servingsApproxText
import com.healthdiary.app.ui.components.FoodSticker
import com.healthdiary.app.ui.components.EaseIcon
import com.healthdiary.app.ui.components.performSelectionTick
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.util.MealType
import com.healthdiary.app.ui.components.RecordNumberPad
import com.healthdiary.app.ui.components.RecordWeightRuler
import com.healthdiary.app.ui.components.SheetHeader
import com.healthdiary.app.ui.components.editRecordNumber
import com.healthdiary.app.ui.components.recordNumberComplete
import com.healthdiary.app.ui.components.recordNumberValue
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.EaseAlertDialog
import com.healthdiary.app.ui.components.EaseFilterChip
import com.healthdiary.app.ui.components.EasePrimaryButton
import com.healthdiary.app.ui.components.Stepper
import com.healthdiary.app.util.Format

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QuantitySheet(
    food: FoodEntity,
    mealType: String,
    onMealChange: (String) -> Unit,
    grams: Float,
    onGramsChange: (Float) -> Unit,
    onConfirm: (price: Double?, category: String?) -> Unit,
    onDismiss: () -> Unit,
    servingGrams: Float = 0f,
    servingLabel: String = "",
    referenceNote: Boolean = false,
    averagePrice: Double? = null,
    referenceSource: String? = null,
    imagePath: String? = null,
    saving: Boolean = false,
    extraNutrition: @Composable () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val overrides by FoodUnitStore.overrides.collectAsStateWithLifecycle()
    val spec = FoodUnits.specFor(overrides, food.name, servingLabel, servingGrams)
    var inServings by remember(food.name) { mutableStateOf(false) }
    var editingUnit by remember(food.name) { mutableStateOf(false) }
    var priceText by remember(food.name) { mutableStateOf("") }
    var spendOpen by remember(food.name) { mutableStateOf(false) }
    var mealMenuOpen by remember { mutableStateOf(false) }
    var expenseCategory by remember(food.name) { mutableStateOf<String?>(null) }
    val category = expenseCategory ?: defaultExpenseCategory(mealType, food.category)
    val kcal = food.kcalPer100g * grams / 100f
    val price = priceText.trim().trimEnd('.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 }
    val factor = if (inServings && spec != null) spec.gramsPerServing else 1f
    val unit = if (inServings && spec != null) stringResource(spec.unit.labelRes) else "克"

    AppBottomSheet(onDismiss = onDismiss, scrollable = true, dismissOnBackPress = !saving, dismissOnClickOutside = !saving) {
        Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 14.dp, bottom = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("记录份量", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Box {
                QuantityHeaderAction(MealType.label(mealType), EaseIcons.ExpandMore, enabled = !saving) { mealMenuOpen = true }
                com.healthdiary.app.ui.components.EaseGlassDropdownMenu(expanded = mealMenuOpen, onDismissRequest = { mealMenuOpen = false }) {
                    MealType.all.forEach { meal ->
                        DropdownMenuItem(text = { Text(MealType.label(meal)) }, onClick = {
                            onMealChange(meal)
                            mealMenuOpen = false
                        })
                    }
                }
            }
            QuantityHeaderAction(if (spendOpen) "收起" else "更多", if (spendOpen) EaseIcons.Remove else EaseIcons.Add,
                enabled = !saving, iconFirst = true) { spendOpen = !spendOpen }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(androidx.compose.ui.graphics.lerp(colors.surface, colors.primary, .07f)).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    FoodSticker(imagePath, seed = food.name.hashCode().toLong(), foodName = food.name,
                        category = food.category, maxWidth = 38.dp, maxHeight = 38.dp)
                    Column(Modifier.weight(1f)) {
                        Text(food.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text("每 100 克 ${Format.kcal(food.kcalPer100g)} 千卡",
                            style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(Format.kcal(kcal), fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = colors.primary)
                        Text("千卡", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                    }
                }
                HorizontalDivider(color = colors.outlineVariant)
                FoodNutrientRow(
                    listOf("碳水" to food.carbPer100g, "蛋白质" to food.proteinPer100g, "脂肪" to food.fatPer100g)
                        .map { (label, value) -> label to "${Format.grams(value * grams / 100f)} g" }
                )
                extraNutrition()
            }
            if (spendOpen && spec != null) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (inServings) gramsApproxText(context, grams) else servingsApproxText(context, spec, grams),
                        Modifier.weight(1f).clickable { editingUnit = true }.padding(vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant
                    )
                    TextButton(onClick = { inServings = !inServings }) {
                        Text(stringResource(if (inServings) R.string.qty_switch_to_grams else R.string.qty_switch_to_servings))
                    }
                }
            }
            if (spendOpen) {
                PriceInput(priceText, { priceText = it }, category, { expenseCategory = it },
                    label = stringResource(R.string.qty_spend_label), categoryLabel = stringResource(R.string.qty_category))
            }
            if (spendOpen && shouldShowSpendHint(price, kcal, averagePrice)) {
                Text(stringResource(R.string.qty_spend_hint, Format.money(price!!), Format.kcal(kcal)),
                    style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
            if (spendOpen) {
                if (referenceNote) Text(stringResource(R.string.qty_reference_note),
                    style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                if (!referenceSource.isNullOrBlank()) Text(referenceSource,
                    style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
            key(inServings, factor) {
                PortionEntry(grams / factor, unit, allowRuler = !inServings,
                    primaryLabel = "保存",
                    enabled = !saving,
                    onSave = { onConfirm(price, category) },
                    onValueChange = { onGramsChange(it * factor) })
            }
            Spacer(Modifier.height(6.dp))
        }
    }
    if (editingUnit && spec != null) {
        UnitEditDialog(spec, { FoodUnitStore.save(context, food.name, it); editingUnit = false }, { editingUnit = false })
    }
}

@Composable
private fun QuantityHeaderAction(
    label: String,
    icon: com.healthdiary.app.ui.icons.EaseGlyph,
    enabled: Boolean = true,
    iconFirst: Boolean = false,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val ink = if (enabled) colors.primary else colors.onSurfaceVariant
    Row(
        Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (iconFirst) EaseIcon(icon, null, Modifier.size(14.dp), tint = ink)
        Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, color = ink)
        if (!iconFirst) EaseIcon(icon, null, Modifier.size(14.dp), tint = ink)
    }
}

@Composable
internal fun PortionEntry(
    initial: Float,
    unit: String,
    allowRuler: Boolean = true,
    primaryLabel: String = "保存",
    enabled: Boolean = true,
    onSave: () -> Unit,
    onValueChange: (Float) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    fun number(value: Float) = value.toBigDecimal().stripTrailingZeros().toPlainString()
    var numberText by remember { mutableStateOf(number(initial)) }
    var sliding by remember { mutableStateOf(allowRuler) }
    val view = LocalView.current
    var replace by remember { mutableStateOf(true) }
    var rulerMax by remember { mutableFloatStateOf(maxOf(2000f, initial)) }
    val value = recordNumberValue(numberText) ?: 0f
    val canSave = enabled && value > 0f && recordNumberComplete(numberText)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Box(Modifier.fillMaxWidth().heightIn(min = 45.dp), contentAlignment = Alignment.Center) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(numberText.ifEmpty { "0" }.replace('-', '−'), Modifier.alignByBaseline(),
                    fontSize = if (numberText.length > 10) 22.sp else 33.sp, maxLines = 1,
                    fontWeight = FontWeight.SemiBold, color = colors.primary)
                Text(unit, Modifier.alignByBaseline(), style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
            }
            if (sliding) {
                Box(Modifier.align(Alignment.CenterEnd)) {
                    QuantityHeaderAction("键盘", EaseIcons.EditNote, iconFirst = true) {
                        performSelectionTick(view)
                        sliding = false
                        replace = true
                    }
                }
            }
        }
        if (sliding) {
            RecordWeightRuler(value, maxGrams = rulerMax) { next ->
                numberText = number(next)
                replace = true
                onValueChange(next)
            }
            EasePrimaryButton(primaryLabel, onSave, Modifier.fillMaxWidth(), enabled = canSave)
        } else {
            RecordNumberPad(primaryLabel, onSave, canSave, onRuler = if (allowRuler) ({
                val next = value.coerceAtLeast(1f)
                rulerMax = maxOf(rulerMax, next)
                numberText = number(next)
                onValueChange(next)
                performSelectionTick(view)
                sliding = true
            }) else null) { key ->
                val preserveSeed = key in listOf("⌫", "+", "-")
                numberText = editRecordNumber(if (replace && !preserveSeed) "" else numberText, key)
                replace = false
                onValueChange((recordNumberValue(numberText) ?: 0f).coerceAtLeast(0f))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditFoodWeightSheet(name: String, initialGrams: Float, onApply: (Float) -> Unit, onDismiss: () -> Unit) {
    var grams by remember { mutableFloatStateOf(initialGrams) }
    AppBottomSheet(onDismiss, scrollable = true) {
        SheetHeader("修改克数", onDismiss)
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(name, style = MaterialTheme.typography.titleSmall)
            PortionEntry(initialGrams, "克", onSave = { onApply(grams); onDismiss() }) { grams = it }
            Spacer(Modifier.height(8.dp))
        }
    }
}

/**
 * 「单位与每份重量」的小弹窗。
 *
 * 存在的理由：单位是**估出来的**，而估算的误差恰恰集中在每份多少克上 ——
 * 火腿肠小根 40g、大根能到 70g；馒头有 80g 的小馒头也有一两一个的。
 * 写死不给人改，等于让用户为我们的估算背锅。
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun UnitEditDialog(
    initial: FoodUnitSpec,
    onSave: (FoodUnitSpec) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var unit by remember { mutableStateOf(initial.unit) }
    var grams by remember { mutableStateOf(initial.gramsPerServing) }

    EaseAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.unit_edit_title), style = MaterialTheme.typography.titleMedium) },
        text = {
            Column {
                Text(
                    stringResource(R.string.unit_edit_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline
                )
                Spacer(Modifier.height(12.dp))
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FoodUnit.PICKABLE.forEach { u ->
                        EaseFilterChip(
                            selected = u == unit,
                            onClick = { unit = u },
                            label = { Text(stringResource(u.labelRes)) }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.unit_edit_grams),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Stepper(
                        value = grams,
                        onValueChange = { grams = it },
                        step = 5f,
                        min = 5f,
                        max = 1000f,
                        suffix = "g"
                    )
                }
                Spacer(Modifier.height(8.dp))
                // 改完长什么样，这里先看一眼
                Text(
                    oneServingText(context, FoodUnitSpec(unit, grams)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(FoodUnitSpec(unit, grams)) }) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}
