package com.healthdiary.app.ui.diet

import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.healthdiary.app.data.nutrition.*
import com.healthdiary.app.ui.components.*
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.util.Format

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChinaFoodCompositionSheet(initialQuery: String = "", onSelect: ((NutritionEntry) -> Unit)? = null, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val links = LocalUriHandler.current
    var snapshot by remember { mutableStateOf<ChinaFoodSnapshot?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var query by rememberSaveable(initialQuery) { mutableStateOf(initialQuery) }
    var selected by remember { mutableStateOf<OfficialFoodComposition?>(null) }
    LaunchedEffect(Unit) {
        try { snapshot = ChinaFoodComposition.load(context) }
        catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
        catch (_: Exception) { error = "官方成分表快照无法读取 请重新打开或更新应用" }
    }
    val results = remember(snapshot, query) { snapshot?.search(query).orEmpty() }
    val listHeight = (LocalConfiguration.current.screenHeightDp.dp * .43f).coerceIn(180.dp, 380.dp)
    AppBottomSheet(onDismiss = onDismiss) {
        SheetHeader("中国疾控食物成分表", onDismiss)
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(snapshot?.let { "官网快照 ${it.retrievedAt.take(10)} · ${it.foods.size} 条原始食物 · 每100g可食部" } ?: "正在读取官方成分表…",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            AppTextField(value = query, onValueChange = { query = it.take(80) }, placeholder = "搜索食物名、别名或编号",
                modifier = Modifier.fillMaxWidth(), leadingIcon = EaseIcons.Search,
                trailing = if (query.isBlank()) null else {
                    { IconButton(onClick = { query = "" }) { Icon(EaseIcons.Close, "清空查询") } }
                })
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (snapshot != null) {
                Text(if (query.isBlank()) "全部食物" else "查询结果 · ${results.size} 条",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = listHeight)) {
                items(results, key = { it.id }) { food ->
                    Row(Modifier.fillMaxWidth().clickable { selected = food }.padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(food.displayName, style = MaterialTheme.typography.titleSmall)
                            Text("${food.group} · 编号 ${food.id}", style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        food.entry?.let {
                            Text("${Format.kcal(it.kcalPer100g)} kcal", style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary)
                        }
                        Icon(EaseIcons.KeyboardArrowRight, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.outline)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .4f))
                }
                if (snapshot != null && results.isEmpty()) item { Text("这份官网快照中未找到匹配条目 可更换关键词", modifier = Modifier.padding(vertical = 20.dp)) }
            }
            EaseSecondaryButton("查看中国疾控官网", { links.openUri("https://nlc.chinanutri.cn/fq/") },
                Modifier.fillMaxWidth().padding(bottom = 10.dp))
        }
    }
    selected?.let { food ->
        AppBottomSheet(onDismiss = { selected = null }, scrollable = true) {
            SheetHeader(food.displayName, { selected = null })
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("${food.group} · 编号 ${food.id} · 每 100 g 可食部", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                food.entry?.let { entry ->
                    Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = .45f),
                        RoundedCornerShape(14.dp)).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        listOf(
                            "热量" to "${Format.num(entry.kcalPer100g, 2)} kcal",
                            "蛋白质" to "${Format.grams(entry.proteinPer100g)} g",
                            "脂肪" to "${Format.grams(entry.fatPer100g)} g",
                            "碳水" to "${Format.grams(entry.carbPer100g)} g"
                        ).forEach { (label, value) ->
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(value, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
                Text("官网原始数据", style = MaterialTheme.typography.titleSmall)
                food.nutrients.forEach { (label, amount) ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(label, style = MaterialTheme.typography.bodyMedium)
                        Text(amount.ifBlank { "未提供" }, style = MaterialTheme.typography.bodyMedium)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .3f))
                }
                if (onSelect != null) {
                    if (food.entry == null) Text("此条核心营养数值不完整 不自动填入热量记录", style = MaterialTheme.typography.bodySmall)
                    EasePrimaryButton(enabled = food.entry != null, onClick = { food.entry?.let(onSelect) }, modifier = Modifier.fillMaxWidth()) { Text("使用此条营养") }
                }
                TextButton(onClick = { links.openUri(food.sourceUrl) }) { Text("查看这条食物的官网原页") }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}
