package com.healthdiary.app.ui.collage

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.fonts.FontChoice
import com.healthdiary.app.ui.fonts.FontPicker
import com.healthdiary.app.ui.theme.InputFieldShape

@Composable
internal fun TextTools(item: CollageItem, onStart: () -> Unit, onChanged: () -> Unit, onExpand: () -> Unit, onShape: (Int) -> Unit = {}) {
    var tab by remember(item.id) { mutableIntStateOf(0) }
    var typing by remember(item.id) { mutableStateOf(false) }
    val focus = remember(item.id) { FocusRequester() }
    val keyboard = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    LaunchedEffect(item.id,tab) { if(tab==0) { androidx.compose.runtime.withFrameNanos { }; focus.requestFocus() } }
    fun change(block: () -> Unit) { onStart(); block(); onChanged() }
    Column(Modifier.fillMaxSize()) {
        if(!keyboard) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            listOf("内容", "字体", "样式", "排版").forEachIndexed { index, title ->
                FontChoice(title, tab == index) { tab = index; if (index == 1) onExpand() }
            }
        }
        if (tab == 1) {
            EditorSlider("字号", item.fontSize, 8f..96f, onStart) { item.fontSize = it; onChanged() }
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                FontChoice("常规", item.fontWeight < 600) { change { item.fontWeight = 400 } }
                FontChoice("加粗", item.fontWeight >= 600) { change { item.fontWeight = 700 } }
                FontChoice("斜体", item.italic) { change { item.italic = !item.italic } }
            }
            FontPicker(item.fontId, reading = false, compact = true) { id -> change { item.fontId = id } }
        } else Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 12.dp)) {
            when (tab) {
                0 -> OutlinedTextField(item.text, { value ->
                    if (!typing) { onStart(); typing = true }
                    item.text = value; onChanged()
                }, modifier = Modifier.fillMaxWidth().focusRequester(focus).onFocusChanged { if (!it.isFocused) typing = false },
                    label = { Text("写点什么") }, minLines = 2, shape = InputFieldShape)
                2 -> {
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        listOf("原色", "描边", "柔影").forEachIndexed { index, title ->
                            FontChoice(title, item.textEffect == index) { change { item.textEffect = index } }
                        }
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        EditorColors.forEach { color ->
                            Box(Modifier.size(48.dp).padding(4.dp).clip(CircleShape).background(Color(color))
                                .border(if (item.textColor == color) 3.dp else .5.dp,
                                    if (item.textColor == color) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                .clickable { change { item.textColor = color } })
                        }
                    }
                    EditorSlider("透明度", item.textOpacity, .05f..1f, onStart) { item.textOpacity = it; onChanged() }
                }
                3 -> {
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        listOf("直排", "上弧", "下弧", "沿圆排列").forEachIndexed { index, title ->
                            FontChoice(title, item.textShape == index) { change { item.textShape = index; item.arcRadius = 0f; onShape(index) } }
                        }
                    }
                    EditorSlider("字间距", item.letterSpacing, 0f.. .2f, onStart) { item.letterSpacing = it; onChanged() }
                    EditorSlider("行间距", item.lineSpacing, .8f..2f, onStart) { item.lineSpacing = it; onChanged() }
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        listOf("左对齐", "居中", "右对齐").forEachIndexed { index, title ->
                            FontChoice(title, item.textAlignIndex == index) { change { item.textAlignIndex = index } }
                        }
                    }
                }
            }
        }
    }
}

internal val EditorColors = listOf(0xFFFFFFFFL,0xFF20252CL,0xFFF5EDE0L,0xFFC9A97CL,0xFFDFF3EAL,
    0xFFE3EDFBL,0xFFF9EBDDL,0xFFE8EAEDL,0xFF3F7C74L,0xFFE53935L,0xFFF57C00L,0xFF43A047L,
    0xFF1E88E5L,0xFF8E24AAL,0xFFF06292L,0xFFF6C445L)

@Composable
internal fun EditorSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onStart: () -> Unit, onValue: (Float) -> Unit) {
    var active by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.widthIn(min = 56.dp))
        Slider(value.coerceIn(range.start, range.endInclusive), { v ->
            if (!active) { active = true; onStart() }; onValue(v)
        }, Modifier.weight(1f), valueRange = range, onValueChangeFinished = { active = false })
        Text("%.2f".format(value), style = MaterialTheme.typography.labelSmall)
    }
}
