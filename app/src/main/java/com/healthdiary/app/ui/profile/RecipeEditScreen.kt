package com.healthdiary.app.ui.profile

import com.healthdiary.app.ui.components.EaseActivityDots
import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import com.healthdiary.app.ui.components.EaseToast
import com.healthdiary.app.ui.components.RollingNumber
import com.healthdiary.app.ui.components.AppTextField
import androidx.compose.ui.text.style.TextAlign
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import com.healthdiary.app.ui.components.DesignSection
import com.healthdiary.app.ui.components.DesignRow
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.FoodEntity
import com.healthdiary.app.ui.components.SectionTitle
import com.healthdiary.app.ui.components.SoftCard
import com.healthdiary.app.ui.components.Stepper
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.util.Format
import com.healthdiary.app.ui.components.CardTone
import com.healthdiary.app.ui.components.easeFieldColors
import com.healthdiary.app.ui.components.EasePrimaryButton
import com.healthdiary.app.ui.components.EaseAlertDialog
import com.healthdiary.app.ui.theme.InputFieldShape

/** 菜谱编辑器：多种食材 + 各自用量，整体营养自动计算 */
@Composable
fun RecipeEditScreen(container: AppContainer, navController: NavController, recipeId: Long = 0L) {
    val vm: RecipeEditViewModel = viewModel { RecipeEditViewModel(container.repository) }
    val foodResults by vm.foodResults.collectAsStateWithLifecycle()

    var name by remember { mutableStateOf("") }
    var steps by remember { mutableStateOf("") }
    var ingredients by remember { mutableStateOf(listOf<EditableIngredient>()) }
    var showFoodPicker by remember { mutableStateOf(false) }
    var foodQuery by remember { mutableStateOf("") }
    var loaded by remember { mutableStateOf(recipeId == 0L) }
    // 重试计数：加进 LaunchedEffect 的 key，点「重试」就重新读一次
    var loadKey by remember { mutableStateOf(0) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(recipeId, loadKey) {
        if (recipeId != 0L) try { val (recipe, rows) = vm.load(recipeId); name = recipe.name; steps = recipe.steps; ingredients = rows; loaded = true }
        catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) { error = e.message ?: "菜谱读取失败" }
    }

    val kcal = ingredients.sumOf { (it.kcalPer100g * it.grams / 100f).toDouble() }.toFloat()
    val protein = ingredients.sumOf { (it.proteinPer100g * it.grams / 100f).toDouble() }.toFloat()
    val carb = ingredients.sumOf { (it.carbPer100g * it.grams / 100f).toDouble() }.toFloat()
    val fat = ingredients.sumOf { (it.fatPer100g * it.grams / 100f).toDouble() }.toFloat()

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        SubTopBar(if (recipeId == 0L) "新建菜谱" else "编辑菜谱", onBack = { if (!saving) navController.popBackStack() })
        androidx.activity.compose.BackHandler(enabled = saving) { }

        // ⚠️ 编辑模式必须**等读完再渲染表单**。
        // 原来 `loaded` 只管住了保存按钮，表单本身照渲染：点进来先看到一个空表单，
        // 加载失败时更是「空表单 + 一行红字」，用户很可能在里面填一半才发现内容不对。
        when {
            !loaded && error != null -> {
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        error ?: "菜谱读取失败",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(14.dp))
                    EasePrimaryButton(
                        onClick = { error = null; loadKey++ },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("重试") }
                }
            }
            !loaded -> Unit
            else -> LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                AppTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = "菜谱名称",
                    singleLine = true
                )
            }

            item {
                DesignSection("食材与份量", action = { TextButton({ foodQuery = ""; vm.setQuery(""); showFoodPicker = true }) { Text("添加食材", fontSize = 11.sp) } })
            }
            if (ingredients.isEmpty()) {
                item {
                    Text(
                        "添加多种食材及各自用量，系统自动计算整体营养",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
            itemsIndexed(ingredients, key = { _, ingredient -> ingredient.key }) { index, ing ->
                IngredientCard(
                    ingredient = ing,
                    onChangeGrams = { newGrams ->
                        ingredients = ingredients.toMutableList().also { list ->
                            list[index] = list[index].copy(grams = newGrams)
                        }
                    },
                    onRemove = { ingredients = ingredients.filterIndexed { i, _ -> i != index } }
                )
            }
            item {
                // 从「一行细文字」改成胶囊按钮：它是这一页**第二重要**的操作
                // （没有食材就算不出营养、也存不了菜谱），做成纯文字链接太容易被划过去。
                // FilledTonalButton 就是 primaryContainer 底 + 主色字，正好是「浅蓝底 + 蓝字」
                FilledTonalButton(
                    onClick = {
                        foodQuery = ""
                        vm.setQuery("")
                        showFoodPicker = true
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(EaseIcons.AddCircleOutline, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("添加食材")
                }
            }

            item {
                // 和全 App 输入框同一套（浅灰底、聚焦才浮蓝边）
                AppTextField(
                    value = steps,
                    onValueChange = { steps = it },
                    placeholder = "做法步骤（每行一步）",
                    singleLine = false,
                    minLines = 3
                )
            }

            item {
                val hasFood = ingredients.isNotEmpty()
                Column(Modifier.fillMaxWidth()) {
                    SectionTitle("营养估算")
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        // 还没加食材时用浅灰占位色：那些 0 不是「这道菜没热量」，
                        // 是「还没算」。用主色画出来的 0 会被当成真实结果
                        NutritionCell(
                            "热量", kcal, "kcal", hasFood, MaterialTheme.colorScheme.primary
                        )
                        NutritionCell(
                            "蛋白质", protein, "g", hasFood, MaterialTheme.colorScheme.primary
                        )
                        NutritionCell("碳水", carb, "g", hasFood, Color(0xFFF0A546))
                        NutritionCell("脂肪", fat, "g", hasFood, Color(0xFF5B8DEF))
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (hasFood) "按食物库每 100g 营养值 × 用量自动估算"
                        else "添加食材后会自动算出整份菜谱的热量与三大营养素",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item { error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 11.sp) } }
            item {
                val canSave = loaded && !saving && name.isNotBlank() && ingredients.isNotEmpty()
                Column {
                    EasePrimaryButton(
                        onClick = {
                            saving = true
                            vm.save(name, steps, ingredients) { ok, why ->
                                saving = false
                                if (ok) { EaseToast.showSuccess("已保存"); navController.popBackStack() } else error = why
                            }
                        },
                        enabled = canSave,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("保存菜谱")
                    }
                    // 禁用时把「还差什么」直接写出来——只给一个灰按钮的话，
                    // 用户不知道是坏了还是自己没填完
                    Spacer(Modifier.height(6.dp))
                    Text(
                        when {
                            canSave -> "保存后可在食谱收藏里查看"
                            name.isBlank() && ingredients.isEmpty() -> "还需要填菜谱名称、至少加一样食材"
                            name.isBlank() -> "还需要填菜谱名称"
                            else -> "还需要至少加一样食材"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (canSave) MaterialTheme.colorScheme.outline
                        else MaterialTheme.colorScheme.error,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center
                    )
                }
            }
            }
        }
    }

    if (showFoodPicker) {
        FoodPickerDialog(
            query = foodQuery,
            results = foodResults,
            onQueryChange = { q -> foodQuery = q; vm.setQuery(q) },
            onPick = { food ->
                ingredients = ingredients + EditableIngredient(
                    foodId = food.id,
                    foodName = food.name,
                    kcalPer100g = food.kcalPer100g,
                    proteinPer100g = food.proteinPer100g,
                    carbPer100g = food.carbPer100g,
                    fatPer100g = food.fatPer100g,
                    grams = 100f
                )
                showFoodPicker = false
            },
            onDismiss = { showFoodPicker = false }
        )
    }
}

@Composable
private fun IngredientCard(
    ingredient: EditableIngredient,
    onChangeGrams: (Float) -> Unit,
    onRemove: () -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(ingredient.foodName, style = MaterialTheme.typography.bodyLarge)
                Text(
                    "每100g ${Format.kcal(ingredient.kcalPer100g)} kcal",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onRemove) {
                Icon(EaseIcons.DeleteOutline, "移除", tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(20.dp))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("用量", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            Stepper(
                value = ingredient.grams,
                onValueChange = onChangeGrams,
                step = 5f,
                min = 5f,
                max = 2000f,
                suffix = "g"
            )
        }
    }
}

@Composable
private fun FoodPickerDialog(
    query: String,
    results: List<FoodEntity>,
    onQueryChange: (String) -> Unit,
    onPick: (FoodEntity) -> Unit,
    onDismiss: () -> Unit
) {
    EaseAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择食材") },
        text = {
            Column(Modifier.height(380.dp)) {
                com.healthdiary.app.ui.theme.WallpaperControl {
OutlinedTextField(
                    colors = easeFieldColors(),
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = { Text("搜索食物") },
                    leadingIcon = { Icon(EaseIcons.Search, "搜索") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = InputFieldShape
                )
}
                Spacer(Modifier.height(8.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    items(results, key = { it.id }) { food ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onPick(food) }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(food.name, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "${food.category} · 每100g ${Format.kcal(food.kcalPer100g)} kcal",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(EaseIcons.AddCircleOutline, "添加", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

/**
 * 营养估算的一格。
 *
 * [hasFood] 为 false 时数字用**浅灰占位色**——那些 0 不是结果，是「还没开始算」。
 * 有数据之后数字变深并滚动着变过去，让「更新了」这件事被看见。
 */
@Composable
private fun NutritionCell(label: String, value: Float, unit: String, hasFood: Boolean, color: Color) {
    // 还没有食材 → 数字用浅灰「占位」而不是各自的语义色：
    // 那些 0 不是「这道菜没热量」，是「还没开始算」，用主色画出来会被当成真实结果
    val shown = if (hasFood) color else MaterialTheme.colorScheme.outlineVariant
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.Bottom) {
            if (hasFood) {
                // 加了食材时数字滚动着变过去，让「刚更新了」被看见
                RollingNumber(
                    value = value.toDouble(),
                    identity = Unit,
                    formatter = { Format.num(it.toFloat(), 0) },
                    style = MaterialTheme.typography.titleSmall,
                    color = shown
                )
            } else {
                Text("0", style = MaterialTheme.typography.titleSmall, color = shown)
            }
            Spacer(Modifier.width(2.dp))
            Text(unit, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
