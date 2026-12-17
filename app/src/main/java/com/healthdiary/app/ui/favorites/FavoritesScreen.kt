package com.healthdiary.app.ui.favorites

import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import com.healthdiary.app.ui.components.EaseLazyRow as LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.FavoriteFoodEntity
import com.healthdiary.app.ui.components.RecordSwipeRow
import com.healthdiary.app.ui.components.RecordSwipeState
import com.healthdiary.app.ui.components.EaseFilterChip
import com.healthdiary.app.ui.components.EmptyState
import com.healthdiary.app.ui.components.Stepper
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.diet.PriceInput
import com.healthdiary.app.ui.diet.defaultExpenseCategory
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format
import com.healthdiary.app.util.MealType
import kotlinx.coroutines.delay
import com.healthdiary.app.ui.components.EaseAlertDialog

/** 我的常吃：最近使用 / 最常用排序；点条目微调克重加入当前餐次；长按删除 */
@Composable
fun FavoritesScreen(
    container: AppContainer,
    navController: NavController,
    mealType: String,
    date: String
) {
    val vm: FavoritesViewModel = viewModel { FavoritesViewModel(container.repository) }
    val mealFilter by vm.mealFilter.collectAsStateWithLifecycle()
    // entries = 全量（判空态用）；visible = 过完餐次筛的那份（渲染用）
    val entries by vm.entries.collectAsStateWithLifecycle()
    val visible by vm.visible.collectAsStateWithLifecycle()

    var selected by remember { mutableStateOf<FavoriteFoodEntity?>(null) }
    val swipe = remember { RecordSwipeState() }
    var deleteTarget by remember { mutableStateOf<FavoriteFoodEntity?>(null) }

    // 刚点过的那一条——「+」短暂变实心勾，和搜索页一样的反馈。
    // 状态放在屏幕级：列表重排时行会被 dispose，行内的 remember 会跟着丢，勾会卡住
    var plusBounced by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(plusBounced) {
        if (plusBounced != null) {
            delay(700)
            plusBounced = null
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        SubTopBar(
            title = "我的常吃",
            onBack = { navController.popBackStack() }
        )

        Text(MealType.label(mealType) + " · " + DateUtils.display(date),
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                EaseFilterChip(
                    selected = mealFilter.isBlank(),
                    onClick = { vm.setMealFilter("") },
                    label = { Text("全部") }
                )
            }
            MealType.all.forEach { m ->
                item {
                    EaseFilterChip(
                        selected = mealFilter == m,
                        // 再点一次选中项 = 回到「全部」：胶囊的常规约定，
                        // 省得用户为了取消筛选还要去够最左边那颗
                        onClick = { vm.setMealFilter(if (mealFilter == m) "" else m) },
                        label = { Text(MealType.label(m)) }
                    )
                }
            }
        }

        // 文案按原型：「常吃份量可以直接复用，本次加入前仍可修改。」
        Text(
            "常吃份量可以直接复用，本次加入前仍可修改。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp)
        )

        if (entries.isEmpty()) {
            EmptyState(
                EaseIcons.Restaurant,
                "还没有常吃食物\n手动添加食物后的弹窗里点星标即可收藏"
            )
        } else if (visible.isEmpty()) {
            // 有常吃、但这一餐下没有 → 不能借用「还没有常吃食物」那句，
            // 那会让人以为收藏丢了。说清楚是筛选的结果。
            EmptyState(
                EaseIcons.Restaurant,
                "「" + MealType.label(mealFilter) + "」下还没有常吃\n收藏时会记下当时那一餐；老收藏没有餐次，只在「全部」里出现"
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp),
                // 卡片化之后间距要从 2dp 放到 8dp：2dp 是原来「贴边线」列表的排法，
                // 浅灰卡片挨这么近会糊成一大块
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(visible, key = { it.id }) { entry ->
                    RecordSwipeRow(entry.id.toString(), swipe, { deleteTarget = entry }) {
                        FavoriteRow(entry, showCheck = plusBounced == entry.id) {
                            plusBounced = entry.id
                            selected = entry
                        }
                    }
                }
            }
        }
    }

    selected?.let { entry ->
        AdjustGramsDialog(
            entry = entry,
            mealType = mealType,
            onConfirm = { grams, price, category ->
                vm.addToMeal(entry, mealType, date, grams, price, category)
                selected = null
                navController.popBackStack()
            },
            onDismiss = { selected = null }
        )
    }

    deleteTarget?.let { entry ->
        EaseAlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("删除常吃") },
            text = { Text("确定从我的常吃删除「${entry.name}」吗？") },
            confirmButton = {
                TextButton(onClick = {
                    vm.delete(entry)
                    deleteTarget = null
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("取消") }
            }
        )
    }
}

/**
 * 常吃条目：名称 + 默认份量营养 + 使用次数；长按进入删除模式显示红叉。
 *
 * 卡片从「surface 底 + 1dp 描边」改成「浅灰实心 + 无描边 + 12dp 圆角」，和搜索页的
 * 条目不再是一个白框一个白框地往下排。底色取 `surfaceVariant` 而不是写死 #F5F5F5——
 * 这个 App 有暖白/纯白两套主题加深色模式，写死的话深色下会是一块惨白的方块。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FavoriteRow(
    entry: FavoriteFoodEntity,
    showCheck: Boolean,
    onClick: () -> Unit
) {
    // 弹跳照搬底部导航那套，和搜索页的「+」保持一致
    var pressed by remember { mutableStateOf(false) }
    val bounce by animateFloatAsState(
        targetValue = if (pressed) 0.85f else 1f,
        animationSpec = if (pressed) {
            tween(durationMillis = 90, easing = FastOutSlowInEasing)
        } else {
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
        },
        label = "favAddBounce"
    )
    LaunchedEffect(pressed) {
        if (pressed) {
            delay(110)
            pressed = false
        }
    }

    val markIn = remember { Animatable(0f) }
    LaunchedEffect(showCheck) {
        if (showCheck) {
            markIn.animateTo(
                1f,
                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
            )
        } else {
            markIn.snapTo(0f)   // 归零，否则第二次点击时勾会瞬间出现、没有过程
        }
    }

    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    pressed = true
                    onClick()
                }
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(entry.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(3.dp))
            Text(
                "${Format.kcal(entry.calories)} kcal · 默认 ${Format.grams(entry.defaultGrams)}g · 用过 ${entry.useCount} 次",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            glyph = if (showCheck) EaseIcons.Check else EaseIcons.Add,
            contentDescription = if (showCheck) "已选中" else "加入",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .size(22.dp)
                .graphicsLayer {
                    val s = bounce * (if (showCheck) markIn.value else 1f)
                    scaleX = s
                    scaleY = s
                }
        )
    }
}

/** 加入前微调克重：热量/营养素按 grams/defaultGrams 比例实时换算；花费可选 */
@Composable
private fun AdjustGramsDialog(
    entry: FavoriteFoodEntity,
    mealType: String,
    onConfirm: (grams: Float, price: Double?, category: String) -> Unit,
    onDismiss: () -> Unit
) {
    var grams by remember { mutableStateOf(entry.defaultGrams) }
    var priceText by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(defaultExpenseCategory(mealType)) }
    val ratio = if (entry.defaultGrams > 0f) grams / entry.defaultGrams else 1f

    EaseAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(entry.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "默认 ${Format.grams(entry.defaultGrams)}g：${Format.kcal(entry.calories)} kcal · 蛋白 ${Format.grams(entry.protein)}g · 碳水 ${Format.grams(entry.carbs)}g · 脂肪 ${Format.grams(entry.fat)}g",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Stepper(
                    value = grams,
                    onValueChange = { grams = it },
                    step = 10f,
                    min = 5f,
                    max = 2000f,
                    suffix = "g"
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    "将加入 ${Format.kcal(entry.calories * ratio)} kcal · 蛋白 ${Format.grams(entry.protein * ratio)}g · 碳水 ${Format.grams(entry.carbs * ratio)}g · 脂肪 ${Format.grams(entry.fat * ratio)}g",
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
                onConfirm(grams, price, category)
            }) { Text("加入") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
