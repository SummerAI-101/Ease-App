package com.healthdiary.app.ui.diet

import com.healthdiary.app.ui.components.EaseActivityDots
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.data.entity.FoodRecordEntity
import com.healthdiary.app.data.nutrition.source.decodeBooheeNutrients
import com.healthdiary.app.ui.components.*
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.util.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import com.healthdiary.app.ui.theme.InputFieldShape

/** Edits the existing snapshot. IDs, image and sync identity are preserved on save. */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun FoodRecordEditSheet(
    record: FoodRecordEntity,
    onSave: suspend (FoodRecordEntity) -> Unit, onDismiss: () -> Unit,
                                 linkedExpense: com.healthdiary.app.data.entity.ExpenseEntryEntity? = null) {
    var name by remember(record.id) { mutableStateOf(record.foodName) }
    var date by remember(record.id) { mutableStateOf(record.date) }
    var meal by remember(record.id) { mutableStateOf(record.mealType) }
    var grams by remember(record.id) { mutableStateOf(Format.num(record.grams, 2)) }
    var kcal by remember(record.id) { mutableStateOf(Format.num(record.kcal, 2)) }
    var protein by remember(record.id) { mutableStateOf(Format.num(record.protein, 2)) }
    var carb by remember(record.id) { mutableStateOf(Format.num(record.carb, 2)) }
    var fat by remember(record.id) { mutableStateOf(Format.num(record.fat, 2)) }
    var basisGrams by remember(record.id) { mutableFloatStateOf(record.grams) }
    val wholeGrams = record.portionReferenceGrams?.takeIf { it>0f } ?: record.grams
    var basis by remember(record.id) { mutableStateOf(listOf(record.kcal, record.protein, record.carb, record.fat)) }
    var price by remember(record.id) { mutableStateOf((linkedExpense?.amount ?: record.price)?.let { java.math.BigDecimal.valueOf(it).stripTrailingZeros().toPlainString() }.orEmpty()) }
    var category by remember(record.id) { mutableStateOf(linkedExpense?.category ?: record.expenseCategory ?: defaultExpenseCategory(record.mealType)) }
    var imagePath by remember(record.id) { mutableStateOf(record.imagePath) }
    var time by remember(record.id) { mutableStateOf(if (record.createdAt > 0) java.time.Instant.ofEpochMilli(record.createdAt).atZone(java.time.ZoneId.systemDefault()).toLocalTime().toString().take(5) else "") }
    var portion by remember { mutableStateOf(false) }
    var editingWeight by remember { mutableStateOf(false) }
    var recordInfoOpen by remember(record.id) { mutableStateOf(false) }
    var nutritionOpen by remember(record.id) { mutableStateOf(false) }
    var priceOpen by remember(record.id) { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var imageBusy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val close = { if (!saving && !imageBusy) onDismiss() }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            imageBusy = true; error = null
            try {
                val path = withContext(Dispatchers.IO) {
                    val prepared = ScanPhoto.prepare(context, uri, false) ?: error("照片无法读取")
                    val src = prepared.preview.asAndroidBitmap()
                    val cut = Cutout.runLocal(context, src)?.bitmap ?: error("贴纸处理失败 请换一张或重试")
                    try {
                        val art = StickerArt.renderMaster(cut)
                        try { StickerArt.savePng(context, art, "stickers", "edit_${System.currentTimeMillis()}.png") ?: error("贴纸保存失败") }
                        finally { art.recycle() }
                    } finally { if (cut !== src) cut.recycle() }
                }
                imagePath = path
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (failure: Exception) { error = failure.message ?: "贴纸处理失败" }
            finally { imageBusy = false }
        }
    }
    fun applyGrams(next: Float) {
        val current = basisGrams
        if (!next.isFinite() || next <= 0) return
        grams = Format.num(next, 2)
        if (current <= 0) {
            basisGrams = next
            return
        }
        val ratio = next / current
        kcal = Format.num(basis[0] * ratio, 2); protein = Format.num(basis[1] * ratio, 2)
        carb = Format.num(basis[2] * ratio, 2); fat = Format.num(basis[3] * ratio, 2)
    }
    fun updateBasis() {
        val amount = grams.toFloatOrNull() ?: return
        val values = listOf(kcal, protein, carb, fat).map { it.toFloatOrNull() }
        if (amount > 0 && values.all { it != null && it.isFinite() && it >= 0 }) {
            basisGrams = amount; basis = values.map { it!! }
        }
    }
    AppBottomSheet(onDismiss = close, scrollable = true) {
        val colors = MaterialTheme.colorScheme
        SheetHeader("编辑饮食记录", close)
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 顶部主视觉卡片：居中贴纸展示舞台 + 轻盈胶囊操作 + 食物名称输入
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = colors.surfaceContainerLow
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        Modifier
                            .size(116.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .background(colors.surface.copy(alpha = 0.82f))
                            .border(1.dp, colors.outlineVariant.copy(alpha = 0.28f), RoundedCornerShape(26.dp))
                            .clickable(enabled = !imageBusy && !saving, role = Role.Button) {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        FoodSticker(
                            path = imagePath,
                            seed = record.id,
                            foodName = name,
                            maxWidth = 98.dp,
                            maxHeight = 98.dp,
                            tallMaxHeight = 98.dp
                        )
                        if (imageBusy) {
                            Box(
                                Modifier.matchParentSize().background(colors.surface.copy(alpha = 0.72f)),
                                contentAlignment = Alignment.Center
                            ) {
                                EaseActivityDots(Modifier.size(26.dp))
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            enabled = !imageBusy && !saving,
                            shape = RoundedCornerShape(50),
                            color = colors.primary.copy(alpha = 0.11f)
                        ) {
                            Row(
                                Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                EaseIcon(EaseIcons.PhotoLibrary, null, Modifier.size(14.dp), tint = colors.primary)
                                Text(
                                    if (imageBusy) "正在生成贴纸…" else "更换贴纸",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.primary
                                )
                            }
                        }
                        if (imagePath != null) {
                            Surface(
                                onClick = { imagePath = null },
                                enabled = !imageBusy && !saving,
                                shape = RoundedCornerShape(50),
                                color = colors.surfaceContainerHigh.copy(alpha = 0.75f)
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    EaseIcon(EaseIcons.DeleteOutline, null, Modifier.size(13.dp), tint = colors.onSurfaceVariant)
                                    Text(
                                        "移除",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.25f))

                    Column(
                        Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            "食物名称",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.42f))
                        ) {
                            BasicTextField(
                                value = name,
                                onValueChange = { name = it },
                                enabled = !saving,
                                maxLines = 2,
                                textStyle = MaterialTheme.typography.titleMedium.copy(
                                    color = colors.onSurface,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 16.sp,
                                    lineHeight = 22.sp
                                ),
                                cursorBrush = SolidColor(colors.primary),
                                decorationBox = { inner ->
                                    Box(
                                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        if (name.isEmpty()) {
                                            Text(
                                                "输入食物名称",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = colors.onSurfaceVariant.copy(alpha = 0.6f)
                                            )
                                        }
                                        inner()
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // 实际食用重量卡片
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = colors.surfaceContainerLow
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        Modifier.weight(1f).clickable(
                            enabled = !saving,
                            role = Role.Button,
                            onClick = { editingWeight = true }
                        ),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            "实际食用重量",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                Format.grams(grams.toFloatOrNull() ?: 0f) + " g",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            EaseIcon(EaseIcons.Edit, null, Modifier.size(13.dp), tint = colors.onSurfaceVariant.copy(alpha = 0.7f))
                        }
                    }
                    FoodPortionBadge(
                        grams.toFloatOrNull() ?: record.grams,
                        wholeGrams,
                        enabled = !saving && (grams.toFloatOrNull() ?: 0f) > 0f,
                        onClick = { portion = true }
                    )
                }
            }

            // 热量与三大营养素卡片（点击可展开微调）
            val currentNutrition = com.healthdiary.app.data.nutrition.RecordedNutrition(
                kcal.toFloatOrNull() ?: 0f, protein.toFloatOrNull() ?: 0f,
                carb.toFloatOrNull() ?: 0f, fat.toFloatOrNull() ?: 0f)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = colors.surfaceContainerLow
            ) {
                Column(Modifier.fillMaxWidth()) {
                    MealNutritionPanel(
                        currentNutrition,
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(enabled = !saving, role = Role.Button, onClick = { nutritionOpen = !nutritionOpen })
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        onEdit = { if (!saving) nutritionOpen = !nutritionOpen },
                        actionLabel = if (nutritionOpen) "收起" else "调整",
                        filled = false
                    )
                    AnimatedVisibility(visible = nutritionOpen) {
                        Column(
                            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HorizontalDivider(color = colors.outlineVariant.copy(alpha = .3f))
                            Text(
                                "重量变化时，营养数值会按比例换算。",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(Modifier.weight(1f)) { EditNumber("热量 kcal", kcal, { kcal = it; updateBasis() }, !saving) }
                                Box(Modifier.weight(1f)) { EditNumber("蛋白质 g", protein, { protein = it; updateBasis() }, !saving) }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(Modifier.weight(1f)) { EditNumber("碳水 g", carb, { carb = it; updateBasis() }, !saving) }
                                Box(Modifier.weight(1f)) { EditNumber("脂肪 g", fat, { fat = it; updateBasis() }, !saving) }
                            }
                            if (name.trim() == record.foodName) {
                                val nutrients = remember(record.booheeNutrientsJson) { decodeBooheeNutrients(record.booheeNutrientsJson) }
                                SavedFoodExtraNutrition(nutrients, grams.toFloatOrNull() ?: 0f)
                            }
                        }
                    }
                }
            }

            // 分组信息卡片：记录信息 + 花费
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = colors.surfaceContainerLow
            ) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable(enabled = !saving) { recordInfoOpen = !recordInfoOpen }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("记录信息", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                listOf(DateUtils.display(date), MealType.label(meal), time.takeIf { it.isNotBlank() })
                                    .filterNotNull().joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                        EaseIcon(
                            if (recordInfoOpen) EaseIcons.ExpandLess else EaseIcons.ExpandMore,
                            null,
                            Modifier.size(18.dp),
                            tint = colors.onSurfaceVariant
                        )
                    }
                    AnimatedVisibility(visible = recordInfoOpen) {
                        Column(
                            Modifier.fillMaxWidth().padding(bottom = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            DesignDateField(date, { date = it })
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MealType.all.forEach { value ->
                                    FilterChip(
                                        meal == value,
                                        { meal = value },
                                        label = { Text(MealType.label(value)) },
                                        enabled = !saving
                                    )
                                }
                            }
                            OutlinedTextField(
                                time,
                                { time = it },
                                label = { Text("记录时间（HH:mm 可留空）") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !saving,
                                shape = InputFieldShape
                            )
                        }
                    }
                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = .28f))
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable(enabled = !saving) { priceOpen = !priceOpen }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("花费", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                        Text(
                            price.toDoubleOrNull()?.let { Format.money(it) + (linkedExpense?.currency ?: " 元") } ?: "未填写",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                        Spacer(Modifier.width(6.dp))
                        EaseIcon(
                            if (priceOpen) EaseIcons.ExpandLess else EaseIcons.ExpandMore,
                            null,
                            Modifier.size(18.dp),
                            tint = colors.onSurfaceVariant
                        )
                    }
                    AnimatedVisibility(visible = priceOpen) {
                        Column(
                            Modifier.fillMaxWidth().padding(bottom = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PriceInput(
                                priceText = price,
                                onPriceChange = { price = it },
                                category = category,
                                onCategoryChange = { category = it },
                                categories = (com.healthdiary.app.data.entity.ExpenseCategories + category).distinct(),
                                label = if (linkedExpense != null) "关联开销（${linkedExpense.currency}）" else "花费（可选 · 元）"
                            )
                            if (linkedExpense != null) {
                                Text(
                                    "金额和日期会同步更新关联开销。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            EasePrimaryButton(enabled = !saving && !imageBusy, onClick = {
                val numbers = listOf(grams, kcal, protein, carb, fat).map { it.toFloatOrNull() }
                val money = price.takeIf { it.isNotBlank() }?.toDoubleOrNull()
                val validDate = runCatching { LocalDate.parse(date) }.getOrNull()
                val parsedTime = time.takeIf { it.isNotBlank() }?.let { runCatching { java.time.LocalTime.parse(it) }.getOrNull() }
                error = when {
                    name.isBlank() -> "请填写食物名称"
                    validDate == null -> "请选择有效日期"
                    time.isNotBlank() && parsedTime == null -> "时间请填写为 HH:mm，例如 12:30"
                    numbers.any { it == null || !it.isFinite() || it < 0f } || (numbers[0] ?: 0f) <= 0 -> "请填写有效的重量和营养数值"
                    price.isNotBlank() && (money == null || !money.isFinite() || money < 0) -> "请填写有效金额，或留空"
                    linkedExpense != null && (money == null || money <= 0) -> "关联开销金额需大于 0；移除开销请在开销页操作"
                    else -> null
                }
                if (error == null) scope.launch {
                    saving = true
                    try {
                        val initialTime = if (record.createdAt > 0) java.time.Instant.ofEpochMilli(record.createdAt).atZone(java.time.ZoneId.systemDefault()).toLocalTime().toString().take(5) else ""
                        val timestamp = if (date == record.date && time == initialTime) record.createdAt else
                            parsedTime?.let { validDate!!.atTime(it).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() } ?: 0L
                        onSave(record.copy(foodName = name.trim(), date = date, mealType = meal,
                            portionReferenceGrams = wholeGrams,
                            booheeCode = record.booheeCode.takeIf { name.trim() == record.foodName },
                            booheeNutrientsJson = record.booheeNutrientsJson.takeIf { name.trim() == record.foodName },
                            grams = numbers[0]!!, kcal = numbers[1]!!, protein = numbers[2]!!, carb = numbers[3]!!, fat = numbers[4]!!,
                            price = money, expenseCategory = if (money != null) category else null, imagePath = imagePath, createdAt = timestamp))
                        onDismiss()
                    } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                    catch (failure: Exception) { error = failure.message ?: "保存失败，修改内容已保留" }
                    finally { saving = false }
                }
            }, modifier = Modifier.fillMaxWidth()) { Text("保存修改") }
            Spacer(Modifier.height(12.dp))
        }
    }
    if (portion) FoodPortionSheet(name, wholeGrams, if(basisGrams>0f) basis[0]/basisGrams*wholeGrams else 0f, grams.toFloatOrNull() ?: record.grams,
        onApply = { applyGrams(it); portion = false }, onDismiss = { portion = false })
    if (editingWeight) EditFoodWeightSheet(name, grams.toFloatOrNull() ?: 0f,
        onApply = ::applyGrams, onDismiss = { editingWeight = false })
}

@Composable
private fun EditNumber(label: String, value: String, onChange: (String) -> Unit, enabled: Boolean) {
    OutlinedTextField(value, { onChange(priceInputFilter(it)) }, label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(), enabled = enabled, shape = InputFieldShape)
}
