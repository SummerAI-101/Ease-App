@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.healthdiary.app.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.RecipeEntity
import com.healthdiary.app.ui.BottomContentPadding
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.ConfirmDialog
import com.healthdiary.app.ui.components.DesignRow
import com.healthdiary.app.ui.components.DesignSegments
import com.healthdiary.app.ui.components.EaseIcon as Icon
import com.healthdiary.app.ui.components.EaseLazyColumn
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.EmptyState
import com.healthdiary.app.ui.components.SheetContentPadding
import com.healthdiary.app.ui.components.SheetHeader
import com.healthdiary.app.ui.components.SoftCard
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.components.guardedWrite
import com.healthdiary.app.ui.diet.DietNavigation
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format
import com.healthdiary.app.util.MealType

@Composable
fun RecipesScreen(container: AppContainer, navController: NavController) {
    val vm: RecipesViewModel = viewModel { RecipesViewModel(container.repository) }
    val recipes by vm.recipes.collectAsStateWithLifecycle()
    var onlyFavorite by rememberSaveable { mutableStateOf(false) }
    val swipe = remember { com.healthdiary.app.ui.components.RecordSwipeState() }
    var menuId by remember { mutableStateOf<Long?>(null) }
    var detailId by remember { mutableStateOf<Long?>(null) }
    var deleteId by remember { mutableStateOf<Long?>(null) }
    val create = guardedWrite(container) { navController.navigate(Routes.RECIPE_EDIT) }
    val shown = if (onlyFavorite) recipes.filter { it.isFavorite } else recipes

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    com.healthdiary.app.ui.components.SubPageGlassScroll(
        title = "食谱收藏",
        onBack = { navController.popBackStack() },
        listState = listState,
        actions = {
            IconButton(onClick = create) { Icon(EaseIcons.Add, "添加食谱") }
        }
    ) { topInset ->
        EaseLazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = topInset, bottom = BottomContentPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (recipes.isNotEmpty()) {
                item(key = "recipe_filter_seg") {
                    DesignSegments(
                        labels = listOf("全部", "已收藏"),
                        selected = if (onlyFavorite) 1 else 0,
                        onSelect = { onlyFavorite = it == 1 },
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
            }
            if (shown.isEmpty()) {
                item {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        EmptyState(EaseIcons.MenuBook, if (recipes.isEmpty()) "还没有食谱" else "还没有收藏的食谱")
                        if (recipes.isEmpty()) TextButton(onClick = create) { Text("新建食谱") }
                    }
                }
            } else {
                items(shown, key = { it.id }) { recipe ->
                    com.healthdiary.app.ui.components.RecordSwipeRow(
                        recipe.id.toString(), swipe, guardedWrite(container) { deleteId = recipe.id }
                    ) {
                        RecipeCard(recipe, onClick = { detailId = recipe.id }, onMenu = { menuId = recipe.id })
                    }
                }
            }
        }
    }

    recipes.firstOrNull { it.id == menuId }?.let { recipe ->
        AppBottomSheet(onDismiss = { menuId = null }, scrollable = true) {
            SheetHeader(recipe.name, onClose = { menuId = null })
            Column(SheetContentPadding) {
                DesignRow(
                    icon = if (recipe.isFavorite) EaseIcons.Favorite else EaseIcons.FavoriteBorder,
                    title = if (recipe.isFavorite) "取消收藏" else "收藏食谱",
                    onClick = guardedWrite(container) {
                        menuId = null
                        vm.toggleFavorite(recipe)
                    }
                )
                DesignRow(
                    icon = EaseIcons.EditNote,
                    title = "编辑食谱",
                    onClick = guardedWrite(container) {
                        menuId = null
                        navController.navigate(Routes.recipeEdit(recipe.id))
                    }
                )
                DesignRow(
                    icon = EaseIcons.DeleteOutline,
                    title = "删除食谱",
                    danger = true,
                    onClick = guardedWrite(container) {
                        menuId = null
                        deleteId = recipe.id
                    }
                )
            }
        }
    }

    recipes.firstOrNull { it.id == detailId }?.let { recipe ->
        RecipeDetailDialog(
            recipe = recipe,
            onDismiss = { detailId = null },
            onEdit = guardedWrite(container) {
                detailId = null
                navController.navigate(Routes.recipeEdit(recipe.id))
            },
            onAdd = guardedWrite(container) {
                detailId = null
                DietNavigation.recipePickerRequest.value = recipe.id
                navController.navigate(Routes.dietAdd(DietNavigation.visibleMeal.value ?: MealType.SNACK, DateUtils.today()))
            }
        )
    }

    recipes.firstOrNull { it.id == deleteId }?.let { recipe ->
        ConfirmDialog(
            title = "删除这份食谱？",
            message = "「${recipe.name}」删除后无法恢复。",
            confirmText = "删除",
            danger = true,
            onConfirm = {
                deleteId = null
                vm.delete(recipe)
            },
            onDismiss = { deleteId = null }
        )
    }
}

@Composable
private fun RecipeCard(recipe: RecipeEntity, onClick: () -> Unit, onMenu: () -> Unit) {
    SoftCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
        onClick = onClick) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(recipe.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false))
                    if (recipe.isFavorite) Icon(EaseIcons.Favorite, "已收藏", tint = MaterialTheme.colorScheme.primary)
                }
                if (recipe.ingredients.isNotBlank()) {
                    Text(recipe.ingredients.lineSequence().filter { it.isNotBlank() }.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text("${recipe.kcal} kcal · 蛋白质 ${Format.grams(recipe.protein)} g",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onMenu) { Icon(EaseIcons.MoreHoriz, "食谱操作") }
        }
    }
}

@Composable
private fun RecipeDetailDialog(recipe: RecipeEntity, onDismiss: () -> Unit, onEdit: () -> Unit, onAdd: () -> Unit) {
    com.healthdiary.app.ui.components.AppBottomSheet(onDismiss = onDismiss, scrollable = true) {
        com.healthdiary.app.ui.components.SheetHeader(recipe.name, onDismiss)
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Text("约 " + recipe.kcal + " kcal · 蛋白 " + Format.grams(recipe.protein) + " g", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            Text("食材", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 16.dp, bottom = 6.dp))
            recipe.ingredients.lineSequence().forEach { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 3.dp)) }
            Text("做法", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 16.dp, bottom = 6.dp))
            recipe.steps.lineSequence().forEachIndexed { index, line ->
                Text((index + 1).toString() + ". " + line, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 5.dp))
            }
            TextButton(onEdit, modifier = Modifier.fillMaxWidth()) { Text("编辑食谱") }
            com.healthdiary.app.ui.components.EasePrimaryButton("加入本餐", onAdd, Modifier.fillMaxWidth().padding(top = 18.dp))
        }
    }
}
