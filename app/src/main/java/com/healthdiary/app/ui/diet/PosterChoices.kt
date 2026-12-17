package com.healthdiary.app.ui.diet

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.data.entity.FoodRecordEntity
import com.healthdiary.app.ui.components.EaseAlertDialog
import com.healthdiary.app.ui.components.EaseIcon as Icon
import com.healthdiary.app.ui.components.EaseText
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.ui.theme.InputFieldShape

internal data class PosterDataOption(val label: String, val selected: Boolean, val onToggle: () -> Unit)

/**
 * 饮食分享 · 「换内容」实时编辑抽屉内容（与换模板、换排版共享同一底部编辑托盘，所见即所得）：
 * - 子页 1「显示项」：日期 / 餐次 / 热量 / 克数 / 花费 一键开关；
 * - 子页 2「标题文案」：自定义海报主标题与底部配文（仅作用于分享海报，不改原记录）；
 * - 子页 3「食物管理」：勾选展示食物、上下调整顺序、单独修改分享菜名与小备注。
 */
@Composable
internal fun PosterContentPanel(
    foods: List<FoodRecordEntity>,
    excluded: List<Long>,
    onExcluded: (List<Long>) -> Unit,
    fields: List<PosterDataOption>,
    customTitle: String,
    onTitleChange: (String) -> Unit,
    caption: String,
    onCaptionChange: (String) -> Unit,
    foodNotes: Map<Long, String>,
    onMoveFood: (Long, Int) -> Unit,
    onEditFood: (Long, String, String) -> Unit,
    onRestore: (() -> Unit)?
) {
    val colors = MaterialTheme.colorScheme
    val maxHeight = (LocalConfiguration.current.screenHeightDp.dp * .38f).coerceIn(210.dp, 278.dp)
    val excludedIds = remember(excluded) { excluded.toSet() }
    val selectedCount = foods.count { it.id !in excludedIds }
    var subTab by rememberSaveable { mutableIntStateOf(0) } // 0=显示项, 1=文案, 2=食物
    var editingFood by remember { mutableStateOf<FoodRecordEntity?>(null) }

    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(max = maxHeight)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 顶部子分类胶囊
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surfaceVariant.copy(alpha = 0.45f))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf("显示项", "标题文案", "食物 ($selectedCount/${foods.size})").forEachIndexed { idx, label ->
                val active = subTab == idx
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (active) colors.surface else Color.Transparent)
                        .clickable { subTab = idx }
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EaseText(
                        label,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (active) colors.primary else colors.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }

        when (subTab) {
            0 -> {
                EaseText(
                    "选择要在海报上呈现的数据标签",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    fields.forEach { option ->
                        val shape = RoundedCornerShape(11.dp)
                        val fill by animateColorAsState(
                            if (option.selected) colors.primaryContainer else colors.surface,
                            label = "fieldPill"
                        )
                        Row(
                            Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(shape)
                                .background(fill)
                                .border(
                                    width = if (option.selected) 1.2.dp else 0.8.dp,
                                    color = if (option.selected) colors.primary else colors.outlineVariant.copy(alpha = 0.55f),
                                    shape = shape
                                )
                                .toggleable(option.selected, role = Role.Switch) { option.onToggle() }
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            EaseText(
                                option.label,
                                fontSize = 12.sp,
                                fontWeight = if (option.selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (option.selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
                if (onRestore != null) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = onRestore, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                            EaseText("恢复默认文案与顺序", fontSize = 12.sp)
                        }
                    }
                }
            }

            1 -> {
                OutlinedTextField(
                    value = customTitle,
                    onValueChange = { onTitleChange(it.take(36)) },
                    label = { EaseText("海报主标题（留空用模板默认）", fontSize = 12.sp) },
                    singleLine = true,
                    shape = InputFieldShape,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = caption,
                    onValueChange = { onCaptionChange(it.take(160)) },
                    label = { EaseText("一句话配文 / 今日食记（选填）", fontSize = 12.sp) },
                    minLines = 2,
                    maxLines = 3,
                    shape = InputFieldShape,
                    modifier = Modifier.fillMaxWidth()
                )
                if (customTitle.isNotBlank() || caption.isNotBlank()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(
                            onClick = { onTitleChange(""); onCaptionChange("") },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) { EaseText("清空自定义文案", fontSize = 12.sp) }
                    }
                }
            }

            else -> {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    EaseText(
                        "已选 $selectedCount / ${foods.size} 样 · 可改名或调顺序",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        TextButton(
                            onClick = { onExcluded(emptyList()) },
                            enabled = excludedIds.isNotEmpty(),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) { EaseText("全选", fontSize = 12.sp) }
                        TextButton(
                            onClick = { onExcluded(foods.map { it.id }) },
                            enabled = selectedCount > 0,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) { EaseText("清空", fontSize = 12.sp) }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    foods.forEachIndexed { idx, food ->
                        val included = food.id !in excludedIds
                        val note = foodNotes[food.id].orEmpty()
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(11.dp))
                                .background(colors.surface)
                                .border(0.7.dp, colors.outlineVariant.copy(alpha = 0.45f), RoundedCornerShape(11.dp))
                                .padding(start = 4.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = included,
                                onCheckedChange = { checked ->
                                    onExcluded(if (checked) excluded - food.id else excluded + food.id)
                                }
                            )
                            Column(
                                Modifier
                                    .weight(1f)
                                    .clickable { editingFood = food }
                                    .padding(vertical = 4.dp)
                            ) {
                                EaseText(
                                    food.foodName,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (included) colors.onSurface else colors.onSurfaceVariant.copy(alpha = 0.5f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (note.isNotBlank()) {
                                    EaseText(
                                        note,
                                        fontSize = 11.sp,
                                        color = colors.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(
                                onClick = { editingFood = food },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(EaseIcons.Edit, "改菜名和备注", Modifier.size(15.dp), tint = colors.onSurfaceVariant)
                            }
                            if (foods.size > 1) {
                                IconButton(
                                    onClick = { onMoveFood(food.id, -1) },
                                    enabled = idx > 0,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        EaseIcons.ExpandLess,
                                        "上移",
                                        Modifier.size(18.dp),
                                        tint = if (idx > 0) colors.onSurfaceVariant else colors.outlineVariant
                                    )
                                }
                                IconButton(
                                    onClick = { onMoveFood(food.id, 1) },
                                    enabled = idx < foods.lastIndex,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        EaseIcons.ExpandMore,
                                        "下移",
                                        Modifier.size(18.dp),
                                        tint = if (idx < foods.lastIndex) colors.onSurfaceVariant else colors.outlineVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingFood?.let { target ->
        var editName by remember(target.id) { mutableStateOf(target.foodName) }
        var editNote by remember(target.id) { mutableStateOf(foodNotes[target.id].orEmpty()) }
        EaseAlertDialog(
            onDismissRequest = { editingFood = null },
            title = { EaseText("修改海报展示内容") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    EaseText(
                        "仅修改本次分享海报上的显示文字，不会改动你的饮食原记录。",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it.take(30) },
                        label = { EaseText("展示菜名") },
                        singleLine = true,
                        shape = InputFieldShape,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editNote,
                        onValueChange = { editNote = it.take(40) },
                        label = { EaseText("菜品小批注（选填）") },
                        singleLine = true,
                        shape = InputFieldShape,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onEditFood(target.id, editName.trim(), editNote.trim())
                    editingFood = null
                }) { EaseText("确定") }
            },
            dismissButton = {
                TextButton(onClick = { editingFood = null }) { EaseText("取消") }
            }
        )
    }
}

/**
 * 饮食分享 · 「换排版」实时编辑面板：
 * - 四种构图可视化示意图（随模板 / 错落拼贴 / 双列相册 / 紧凑清单）；
 * - 菜名样式（清晰图注 / 手绘箭头 / 弧形题字），选弧形时展开弧形位置与弧度微调；
 * - 画面装饰开关（开启模板贴纸装饰 / 极简留白）。
 */
@Composable
internal fun PosterLayoutControls(
    arrangement: Int,
    names: PosterLayout.NameStyle,
    decorations: Boolean,
    arcAbove: Boolean,
    arcCurve: Float,
    onArrangement: (Int) -> Unit,
    onNameStyle: (PosterLayout.NameStyle) -> Unit,
    onDecorations: (Boolean) -> Unit,
    onArcAbove: (Boolean) -> Unit,
    onArcCurve: (Float) -> Unit
) {
    val maxHeight = (LocalConfiguration.current.screenHeightDp.dp * .38f).coerceIn(210.dp, 278.dp)
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(max = maxHeight)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        // 1. 构图排布（自定义可视化微型版式示意图）
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf("随模板", "错落拼贴", "双列相册", "紧凑清单").forEachIndexed { index, label ->
                PosterArrangementTile(label, index, arrangement == index, Modifier.weight(1f)) { onArrangement(index) }
            }
        }

        // 2. 菜名样式
        val labelStyles = listOf(PosterLayout.NameStyle.PLAIN, PosterLayout.NameStyle.ARROW, PosterLayout.NameStyle.ARC)
        PosterChoiceRow("菜名样式", listOf("清晰图注", "手绘箭头", "弧形题字"), labelStyles.indexOf(names).coerceAtLeast(0)) {
            onNameStyle(labelStyles[it])
        }

        // 弧形题字细节调节
        AnimatedVisibility(visible = names == PosterLayout.NameStyle.ARC) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surface)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PosterChoiceRow("题字位置", listOf("贴于上方", "贴于下方"), if (arcAbove) 0 else 1) {
                    onArcAbove(it == 0)
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EaseText("弧度", Modifier.width(48.dp), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                    Slider(
                        value = arcCurve.coerceIn(0.15f, 1f),
                        onValueChange = onArcCurve,
                        valueRange = 0.15f..1f,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 3. 画面装饰开关
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surface)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                EaseText("模板装饰元素", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = colors.onSurface)
                EaseText(
                    if (decorations) "保留胶带、虚线与手账小点缀" else "隐藏多余装饰，画面更清爽留白",
                    fontSize = 11.sp,
                    color = colors.onSurfaceVariant
                )
            }
            Switch(checked = decorations, onCheckedChange = onDecorations)
        }
    }
}

@Composable
private fun PosterArrangementTile(label: String, layout: Int, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    val fill by animateColorAsState(if (selected) colors.primaryContainer.copy(alpha = .58f) else colors.surface, label = "posterTile")
    val ink = if (selected) colors.primary else colors.onSurfaceVariant
    Column(
        modifier
            .clip(shape)
            .background(fill)
            .border(if (selected) 1.4.dp else 0.8.dp, if (selected) colors.primary else colors.outlineVariant.copy(alpha = .55f), shape)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(Modifier.fillMaxWidth().height(34.dp), contentAlignment = Alignment.Center) {
            // 微型构图示意线框
            Canvas(Modifier.size(34.dp, 30.dp)) {
                val w = size.width
                val h = size.height
                val r = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                val strong = ink.copy(alpha = 0.82f)
                val soft = ink.copy(alpha = 0.34f)
                when (layout) {
                    1 -> { // 错落拼贴
                        drawRoundRect(strong, Offset(2f, 2f), Size(w * 0.44f, h * 0.44f), r)
                        drawRoundRect(soft, Offset(w * 0.54f, h * 0.14f), Size(w * 0.42f, h * 0.38f), r)
                        drawRoundRect(soft, Offset(w * 0.08f, h * 0.56f), Size(w * 0.40f, h * 0.38f), r)
                        drawRoundRect(strong, Offset(w * 0.52f, h * 0.60f), Size(w * 0.44f, h * 0.36f), r)
                    }
                    2 -> { // 双列相册
                        drawRoundRect(strong, Offset(2f, 2f), Size(w * 0.44f, h * 0.43f), r)
                        drawRoundRect(strong, Offset(w * 0.54f, 2f), Size(w * 0.44f, h * 0.43f), r)
                        drawRoundRect(soft, Offset(2f, h * 0.55f), Size(w * 0.44f, h * 0.43f), r)
                        drawRoundRect(soft, Offset(w * 0.54f, h * 0.55f), Size(w * 0.44f, h * 0.43f), r)
                    }
                    3 -> { // 紧凑清单
                        for (i in 0..2) {
                            val y = 2f + i * (h * 0.34f)
                            drawRoundRect(strong, Offset(2f, y), Size(w * 0.24f, h * 0.24f), CornerRadius(2.dp.toPx()))
                            drawRoundRect(soft, Offset(w * 0.34f, y + h * 0.05f), Size(w * 0.62f, h * 0.14f), CornerRadius(2.dp.toPx()))
                        }
                    }
                    else -> { // 随模板（大图+双小图）
                        drawRoundRect(strong, Offset(2f, 2f), Size(w - 4f, h * 0.46f), r)
                        drawRoundRect(soft, Offset(2f, h * 0.58f), Size(w * 0.45f, h * 0.38f), r)
                        drawRoundRect(soft, Offset(w * 0.53f, h * 0.58f), Size(w * 0.45f, h * 0.38f), r)
                    }
                }
            }
            if (selected) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .size(13.dp)
                        .background(colors.primary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(EaseIcons.Check, null, Modifier.size(9.dp), tint = colors.onPrimary)
                }
            }
        }
        EaseText(
            label,
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = ink,
            maxLines = 1
        )
    }
}

@Composable
private fun PosterChoiceRow(title: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(10.dp)
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        EaseText(
            title,
            Modifier.widthIn(min = 48.dp, max = 56.dp),
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant
        )
        Row(
            Modifier
                .weight(1f)
                .background(colors.surfaceVariant.copy(alpha = .50f), shape)
                .padding(3.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            options.forEachIndexed { index, label ->
                val active = index == selected
                Box(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 34.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (active) colors.surface else Color.Transparent)
                        .selectable(active, role = Role.RadioButton) { onSelect(index) }
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EaseText(
                        label,
                        fontSize = 11.5.sp,
                        textAlign = TextAlign.Center,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (active) colors.primary else colors.onSurfaceVariant
                    )
                }
            }
        }
    }
}
