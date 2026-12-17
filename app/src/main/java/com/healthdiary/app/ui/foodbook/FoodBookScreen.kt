package com.healthdiary.app.ui.foodbook

import androidx.compose.ui.res.stringResource
import com.healthdiary.app.R
import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import com.healthdiary.app.ui.components.EaseLazyRow as LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import com.healthdiary.app.ui.components.EaseLazyVerticalGrid as LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.FoodBookEntity
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.DesignRow
import com.healthdiary.app.ui.components.EmptyState
import com.healthdiary.app.ui.components.EaseToast
import com.healthdiary.app.ui.components.FoodSticker
import com.healthdiary.app.ui.components.SheetContentPadding
import com.healthdiary.app.ui.components.SheetHeader
import com.healthdiary.app.ui.components.Stepper
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.diet.PriceInput
import com.healthdiary.app.ui.diet.defaultExpenseCategory
import com.healthdiary.app.util.Format
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.MealType
import com.healthdiary.app.ui.components.EaseFilterChip
import com.healthdiary.app.ui.components.easeFieldColors
import com.healthdiary.app.ui.components.EaseAlertDialog
import com.healthdiary.app.ui.components.guardedWrite
import com.healthdiary.app.ui.theme.InputFieldShape

/** 食物本：搜索 + 分类标签 + 网格卡片（图片 + 热量 + 名称），点击加入今日饮食记录 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoodBookScreen(container: AppContainer, navController: NavController) {
    val vm: FoodBookViewModel = viewModel { FoodBookViewModel(container.repository) }
    val entries by vm.entries.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()

    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("全部") }
    var selected by remember { mutableStateOf<FoodBookEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<FoodBookEntity?>(null) }
    val swipe = remember { com.healthdiary.app.ui.components.RecordSwipeState() }
    var managing by remember { mutableStateOf<FoodBookEntity?>(null) }

    val filtered = if (category == "全部") entries else entries.filter { it.category == category }

    val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    val navBottom = com.healthdiary.app.ui.components.navigationBarBottomInset()
    com.healthdiary.app.ui.components.SubPageGlassScroll(
        title = stringResource(R.string.tool_foodbook),
        onBack = { navController.popBackStack() },
        gridState = gridState
    ) { topInset ->
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = topInset, bottom = 24.dp + navBottom),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "foodbook_search", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                com.healthdiary.app.ui.theme.WallpaperControl {
                    OutlinedTextField(
                        colors = easeFieldColors(),
                        value = query,
                        onValueChange = {
                            query = it
                            vm.setQuery(it)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("搜索食物名称") },
                        leadingIcon = { Icon(EaseIcons.Search, "搜索") },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = {
                                    query = ""
                                    vm.setQuery("")
                                }) {
                                    Icon(EaseIcons.Close, "清空")
                                }
                            }
                        },
                        singleLine = true,
                        shape = InputFieldShape
                    )
                }
            }
            item(key = "foodbook_categories", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                LazyRow(
                    contentPadding = PaddingValues(vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        EaseFilterChip(category = true, selected = category == "全部", onClick = { category = "全部" }, label = { Text("全部") })
                    }
                    items(categories) { c ->
                        EaseFilterChip(category = true, selected = category == c, onClick = { category = c }, label = { Text(c) })
                    }
                }
            }
            if (filtered.isEmpty()) {
                item(key = "foodbook_empty", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                    EmptyState(
                        EaseIcons.Restaurant,
                        if (query.isBlank()) "还没有常吃食物\n拍照贴纸或手动添加时可以收藏" else "没有找到「$query」"
                    )
                }
            } else {
                items(filtered, key = { it.id }) { entry ->
                    com.healthdiary.app.ui.components.RecordSwipeRow(
                        entry.id.toString(), swipe, guardedWrite(container) { deleteTarget = entry }
                    ) {
                        FoodBookCard(
                            entry = entry,
                            onClick = guardedWrite(container) { selected = entry },
                            onManage = { managing = entry }
                        )
                    }
                }
            }
        }
    }

    managing?.let { entry ->
        AppBottomSheet(onDismiss = { managing = null }, scrollable = true) {
            SheetHeader(entry.name, onClose = { managing = null })
            DesignRow(
                icon = EaseIcons.DeleteOutline,
                title = "删除常吃食物",
                modifier = SheetContentPadding,
                danger = true,
                onClick = guardedWrite(container) {
                    managing = null
                    deleteTarget = entry
                }
            )
        }
    }

    selected?.let { entry ->
        AddFromBookDialog(
            entry = entry,
            onConfirm = { meal, grams, price, category, done ->
                vm.addToDiet(entry, meal, grams, price, category) { success ->
                    done(success)
                    if (success) { selected = null; EaseToast.showSuccess("已加入${MealType.label(meal)}") }
                    else EaseToast.showError("加入失败 · 请重试")
                }
            },
            onDismiss = { selected = null }
        )
    }

    deleteTarget?.let { entry ->
        EaseAlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("删除常吃食物") },
            text = { Text("确定从常吃食物中删除「${entry.name}」吗？") },
            confirmButton = {
                TextButton(onClick = {
                    vm.delete(entry) { success -> if (success) { deleteTarget = null; EaseToast.showSuccess("已删除") } else EaseToast.showError("删除失败 · 请重试") }
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("取消") }
            }
        )
    }

}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FoodBookCard(
    entry: FoodBookEntity,
    onClick: () -> Unit,
    onManage: () -> Unit
) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier.fillMaxWidth().combinedClickable(
                onClick = onClick,
                onLongClickLabel = "管理条目",
                onLongClick = onManage
            ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.fillMaxWidth().height(128.dp), contentAlignment = Alignment.Center) {
                FoodSticker(path = entry.imagePath, seed = entry.id, foodName = entry.name,
                    category = entry.category, maxWidth = 115.dp, maxHeight = 100.dp, tallMaxHeight = 118.dp)
            }
            Text(entry.name, fontSize = 12.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Text(Format.kcal(entry.kcalPer100g) + " kcal / 100g", fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 5.dp))
        }
        TextButton(onManage) { Text("管理条目", fontSize = 10.sp) }
    }
}

/** 点击卡片：选择餐次 + 份量后加入今日饮食记录；花费可选 */
@Composable
private fun AddFromBookDialog(
    entry: FoodBookEntity,
    onConfirm: (meal: String, grams: Float, price: Double?, category: String, done: (Boolean) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var saving by remember { mutableStateOf(false) }
    var meal by remember { mutableStateOf(com.healthdiary.app.ui.diet.DietNavigation.visibleMeal.value ?: when (DateUtils.hourOf(DateUtils.nowMillis())) { in 5..10 -> MealType.BREAKFAST; in 11..14 -> MealType.LUNCH; in 17..21 -> MealType.DINNER; else -> MealType.SNACK }) }
    var grams by remember { mutableStateOf(entry.defaultGrams) }
    var priceText by remember { mutableStateOf("") }
    var category by remember(meal) { mutableStateOf(defaultExpenseCategory(meal)) }

    EaseAlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(entry.name) },
        text = {
            Column {
                Text("选择餐次", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MealType.all.forEach { m ->
                        item {
                            EaseFilterChip(selected = meal == m, onClick = { meal = m }, label = { Text(MealType.label(m)) })
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("份量", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(50f, 100f, 150f, 250f).forEach { preset ->
                        EaseFilterChip(selected = grams == preset, onClick = { grams = preset }, label = { Text("${Format.grams(preset)}g") })
                    }
                }
                Spacer(Modifier.height(8.dp))
                Stepper(
                    value = grams,
                    onValueChange = { grams = it },
                    step = 10f,
                    min = 5f,
                    max = 2000f,
                    suffix = "g"
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "预计摄入 ${Format.kcal(entry.kcalPer100g * grams / 100f)} kcal",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(14.dp))
                PriceInput(
                    priceText = priceText,
                    onPriceChange = { priceText = it },
                    category = category,
                    onCategoryChange = { category = it }
                )
                Spacer(Modifier.height(10.dp))
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val price = priceText.trim().trimEnd('.').toDoubleOrNull()
                if (!saving) { saving = true; onConfirm(meal, grams, price, category) { saving = false } }
            }, enabled = !saving) { Text(if (saving) "加入中" else "加入") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saving) { Text("取消") }
        }
    )
}
