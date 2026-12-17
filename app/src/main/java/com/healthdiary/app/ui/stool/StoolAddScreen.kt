package com.healthdiary.app.ui.stool

import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.foundation.shape.CircleShape
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.StoolColors
import com.healthdiary.app.data.entity.StoolShapes
import com.healthdiary.app.ui.components.MessageDialog
import com.healthdiary.app.ui.components.SaveButton
import com.healthdiary.app.ui.components.SectionTitle
import com.healthdiary.app.ui.components.SelectorTile
import com.healthdiary.app.ui.components.SoftCard
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.components.WheelTimePicker
import com.healthdiary.app.ui.components.enterStagger
import com.healthdiary.app.ui.components.rememberEnterProgressState
import com.healthdiary.app.ui.components.rememberSelectionBounce
import com.healthdiary.app.ui.theme.StoolBrown
import com.healthdiary.app.ui.theme.StoolSwatchStroke
import com.healthdiary.app.util.DateUtils

/**
 * 添加便便记录：颜色 / 形态 / 时间三段选择 + 保存。
 */
@Composable
fun StoolAddScreen(container: AppContainer, navController: NavController, date: String) {
    val vm: StoolAddViewModel = viewModel { StoolAddViewModel(container, date) }
    val readOnly by container.readOnly.collectAsStateWithLifecycle()
    val saving by vm.saving.collectAsStateWithLifecycle()
    val saved by vm.saved.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()

    var colorCode by remember { mutableStateOf(StoolColors[1].code) }   // 默认「棕」
    var shapeCode by remember { mutableStateOf("s4") }                    // 默认 4 型
    var time by remember { mutableStateOf(DateUtils.hhmm(DateUtils.nowMillis())) }
    var pickingTime by remember { mutableStateOf(false) }

    val enter = rememberEnterProgressState(identity = Unit)

    LaunchedEffect(saved) {
        if (saved) {
            navController.popBackStack()
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        SubTopBar(
            title = "添加记录",
            onBack = { navController.popBackStack() }
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(Modifier.fillMaxWidth().enterStagger(enter, index = 0, riseDp = 8.dp)) {
                    SectionTitle("便便颜色")
                    Spacer(Modifier.height(12.dp))
                    ColorPicker(
                        selected = colorCode,
                        onSelect = { colorCode = it }
                    )
                }
            }

            item {
                Column(Modifier.fillMaxWidth().enterStagger(enter, index = 1, riseDp = 8.dp)) {
                    SectionTitle("便便形态", "布里斯托分类法")
                    Spacer(Modifier.height(12.dp))
                    ShapePicker(
                        selected = shapeCode,
                        onSelect = { shapeCode = it }
                    )
                }
            }

            item {
                Column(Modifier.fillMaxWidth().enterStagger(enter, index = 2, riseDp = 8.dp)) {
                    SectionTitle("便于何时")
                    Spacer(Modifier.height(10.dp))
                    val interaction = remember { MutableInteractionSource() }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .clickable(
                                interactionSource = interaction,
                                indication = null
                            ) { pickingTime = !pickingTime }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "时间",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            time,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = StoolBrown
                        )
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            EaseIcons.Schedule,
                            null,
                            tint = StoolBrown,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    AnimatedVisibility(
                        visible = pickingTime,
                        enter = expandVertically(tween(200)) + fadeIn(tween(160)),
                        exit = shrinkVertically(tween(160)) + fadeOut(tween(120))
                    ) {
                        Column {
                            Spacer(Modifier.height(6.dp))
                            WheelTimePicker(
                                time = time,
                                accent = StoolBrown,
                                onTimeChange = { time = it },
                                onDone = { pickingTime = false }
                            )
                        }
                    }
                }
            }
        }

        SaveButton(
            label = "保存记录",
            accent = StoolBrown,
            enabled = !saving && !saved && !readOnly,
            saving = saving,
            onClick = { vm.save(colorCode, shapeCode, time) },
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 20.dp)
        )
    }

    error?.let {
        MessageDialog(
            title = "保存失败",
            message = it,
            onDismiss = vm::dismissError
        )
    }
}

/**
 * 颜色选择器。
 *
 * 八颗色点里深棕/棕/浅棕是相邻色，**每颗都带 1dp 浅灰描边**才不会糊成一片；
 * 选中项另外套一圈主题色外环 + 一次弹跳，和「只是没选中」彻底分开。
 */
@Composable
private fun ColorPicker(selected: String, onSelect: (String) -> Unit) {
    val selectedOption = StoolColors.firstOrNull { it.code == selected }
    Column {
        StoolColors.chunked(4).forEach { row ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                row.forEach { option ->
                    val isSelected = option.code == selected
                    val bounce = rememberSelectionBounce(isSelected)
                    Box(
                        Modifier
                            .weight(1f)
                            .height(58.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .then(
                                    if (isSelected) Modifier.border(2.dp, StoolBrown, CircleShape)
                                    else Modifier
                                )
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { onSelect(option.code) },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                Modifier
                                    .size(30.dp)
                                    .graphicsLayer {
                                        scaleX = bounce.value
                                        scaleY = bounce.value
                                    }
                                    .clip(CircleShape)
                                    .background(Color(option.color))
                                    // 相邻棕色系全靠这圈描边区分
                                    .border(1.dp, StoolSwatchStroke, CircleShape)
                            )
                        }
                    }
                }
                // 最后一行不足 4 个：补等宽空位，色点才不会被拉宽
                repeat(4 - row.size) {
                    Box(Modifier.weight(1f))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = selectedOption?.let {
                "已选：${it.label}" + if (it.normal) " · 属常见范围" else " · 持续这样建议留意"
            } ?: "",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * 形态选择器。
 *
 * 选中项**同时**做两件事：图标放大到 1.1 倍 + 下方出现一个小三角。
 * 只做放大在 4 列的密集排布里不够明显，只做三角又容易被忽略——
 * 这两个信号都要，用户在扫一遍的时候才能立刻找到自己选的那个。
 */
@Composable
private fun ShapePicker(selected: String, onSelect: (String) -> Unit) {
    val selectedOption = StoolShapes.firstOrNull { it.code == selected }
    Column {
        StoolShapes.chunked(4).forEach { row ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                row.forEachIndexed { _, option ->
                    val isSelected = option.code == selected
                    Box(Modifier.weight(1f)) {
                        SelectorTile(
                            selected = isSelected,
                            accent = StoolBrown,
                            onClick = { onSelect(option.code) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                Modifier
                                    .size(30.dp)
                                    .graphicsLayer {
                                        // 选中放大 1.1 倍
                                        val s = if (isSelected) 1.1f else 1f
                                        scaleX = s
                                        scaleY = s
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    glyph = StoolShapeIcons.of(option.code),
                                    contentDescription = option.label,
                                    tint = if (isSelected) StoolBrown
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                option.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) StoolBrown
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(3.dp))
                            // 三角指示器的位置**始终占位**，否则选中时整行会往下窜一格
                            Box(Modifier.height(5.dp), contentAlignment = Alignment.Center) {
                                if (isSelected) TriangleDown(StoolBrown)
                            }
                        }
                    }
                }
                repeat(4 - row.size) {
                    Box(Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        Text(
            text = selectedOption?.let { "${it.label} · ${it.hint}" } ?: "",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** 选中指示用的小三角（尖朝下） */
@Composable
private fun TriangleDown(color: Color) {
    Canvas(Modifier.size(width = 9.dp, height = 5.dp)) {
        val p = Path().apply {
            moveTo(0f, 0f)
            lineTo(size.width, 0f)
            lineTo(size.width / 2f, size.height)
            close()
        }
        drawPath(p, color)
    }
}
