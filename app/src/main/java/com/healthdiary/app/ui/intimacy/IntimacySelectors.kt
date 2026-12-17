package com.healthdiary.app.ui.intimacy

import com.healthdiary.app.ui.components.CharacterFace
import com.healthdiary.app.ui.components.Expression
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.data.entity.INTIMACY_CUSTOM_TAG_PREFIX
import com.healthdiary.app.data.entity.IntimacyOption
import com.healthdiary.app.data.entity.IntimacyTagGroup
import com.healthdiary.app.data.entity.intimacyTagLabel
import com.healthdiary.app.ui.components.EaseFilterChip
import com.healthdiary.app.ui.components.EaseText as Text

/**
 * 一组并排的单选（方式 / 保护措施 / 时长 / 事后感受）。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EmojiOptionRow(
    label: String,
    options: List<IntimacyOption>,
    selectedCode: String,
    onSelect: (String) -> Unit,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    Column(modifier.fillMaxWidth()) {
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { option ->
                val display = if (option.emoji.isNotEmpty()) "${option.emoji} ${option.label}" else option.label
                EaseFilterChip(
                    selected = option.code == selectedCode,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(option.code)
                    },
                    label = {
                        if (options === com.healthdiary.app.data.entity.FeelingOptions) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                CharacterFace(when (option.code) {
                                    "ecstatic" -> Expression.Laugh
                                    "good" -> Expression.Smile
                                    "sweet" -> Expression.Wink
                                    "tired" -> Expression.Sleepy
                                    "bad" -> Expression.Sad
                                    else -> Expression.Calm
                                }, Modifier.size(33.dp))
                                Text(option.label, fontSize = 12.sp)
                            }
                        } else Text(display, fontSize = 12.sp)
                    }
                )
            }
        }
    }
}

/**
 * 分组多选玩法 / 道具 / 场景面板 + 自定义标签。
 *
 * - 支持自由组合多选（例如「飞机杯 + 看片助兴」或「情趣内衣 + SM / 轻度支配 + 精油按摩」）；
 * - 可点「+ 自定义」随手补一条自己的专属标签。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IntimacyTagGroupSelector(
    title: String,
    groups: List<IntimacyTagGroup>,
    selectedTags: Set<String>,
    onToggle: (String) -> Unit,
    onAddCustom: (String) -> Unit,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    var addingCustom by remember { mutableStateOf(false) }
    var customDraft by remember { mutableStateOf("") }

    val knownCodes = remember(groups) {
        groups.flatMap { g -> g.options.map { it.code } }.toSet()
    }
    val customSelected = remember(selectedTags, knownCodes) {
        selectedTags.filter { it !in knownCodes }
    }

    fun submitCustom() {
        val cleaned = customDraft.trim().replace(",", " ").take(16)
        if (cleaned.isNotEmpty()) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onAddCustom(INTIMACY_CUSTOM_TAG_PREFIX + cleaned)
            customDraft = ""
            addingCustom = false
        }
    }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface
            )
            Text(
                if (selectedTags.isEmpty()) "可多选 · 选填" else "已选 ${selectedTags.size} 项",
                fontSize = 11.sp,
                color = if (selectedTags.isEmpty()) colors.onSurfaceVariant else accent,
                fontWeight = if (selectedTags.isEmpty()) FontWeight.Normal else FontWeight.SemiBold
            )
        }

        groups.forEach { group ->
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    group.title,
                    fontSize = 11.sp,
                    color = colors.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    group.options.forEach { option ->
                        val picked = option.code in selectedTags
                        EaseFilterChip(
                            selected = picked,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggle(option.code)
                            },
                            label = { Text(option.label, fontSize = 11.5.sp) }
                        )
                    }
                }
            }
        }

        // 已添加的自定义标签 + 新增入口
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            customSelected.forEach { code ->
                EaseFilterChip(
                    selected = true,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggle(code)
                    },
                    label = { Text("${intimacyTagLabel(code)} ×", fontSize = 11.5.sp) }
                )
            }
            val addShape = RoundedCornerShape(10.dp)
            Box(
                modifier = Modifier
                    .clip(addShape)
                    .background(accent.copy(alpha = 0.09f))
                    .border(0.8.dp, accent.copy(alpha = 0.30f), addShape)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        addingCustom = !addingCustom
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (addingCustom) "收起自定义" else "+ 自定义玩法",
                    fontSize = 11.5.sp,
                    color = accent,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        AnimatedVisibility(
            visible = addingCustom,
            enter = expandVertically(tween(180)) + fadeIn(tween(140)),
            exit = shrinkVertically(tween(140)) + fadeOut(tween(100))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceVariant.copy(alpha = 0.55f))
                    .border(0.8.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BasicTextField(
                    value = customDraft,
                    onValueChange = { customDraft = it.take(16) },
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 13.sp, color = colors.onSurface),
                    cursorBrush = SolidColor(accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submitCustom() }),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        if (customDraft.isEmpty()) {
                            Text(
                                "输入自定义道具、姿势或场景（如：酒店、丝袜…）",
                                fontSize = 12.sp,
                                color = colors.onSurfaceVariant.copy(alpha = 0.65f)
                            )
                        }
                        inner()
                    }
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (customDraft.isNotBlank()) accent else accent.copy(alpha = 0.25f))
                        .clickable(enabled = customDraft.isNotBlank()) { submitCustom() }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        "添加",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onPrimary
                    )
                }
            }
        }
    }
}
