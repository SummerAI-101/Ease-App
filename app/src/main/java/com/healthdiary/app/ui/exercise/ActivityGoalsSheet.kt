package com.healthdiary.app.ui.exercise

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.components.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ActivityGoalsSheet(goals: List<Int>, onDismiss: () -> Unit, onSave: (List<Int>) -> Unit) {
    var kcal by remember { mutableStateOf(goals[0].takeIf { it > 0 }?.toString().orEmpty()) }
    var minutes by remember { mutableStateOf(goals[1].takeIf { it > 0 }?.toString().orEmpty()) }
    var steps by remember { mutableStateOf(goals[2].takeIf { it > 0 }?.toString().orEmpty()) }
    var error by remember { mutableStateOf(false) }
    AppBottomSheet(onDismiss = onDismiss) {
        SheetHeader("每日行动目标", onDismiss)
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("留空表示暂不设目标 运动消耗和时长只统计专项运动 步数来自日常记录",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            listOf(Triple("运动消耗 · kcal", kcal, { v: String -> kcal = v }),
                Triple("运动时长 · 分钟", minutes, { v: String -> minutes = v }),
                Triple("日常步数 · 步", steps, { v: String -> steps = v })).forEach { (label, value, update) ->
                Text(label, style = MaterialTheme.typography.labelMedium)
                AppTextField(value = value, onValueChange = { update(it); error = false },
                    placeholder = "留空表示不设目标", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
            }
            if (error) Text("请填写非负整数或留空", color = MaterialTheme.colorScheme.error)
            EasePrimaryButton("保存目标", {
                val input = listOf(kcal, minutes, steps)
                if (input.any { it.isNotBlank() && (it.toIntOrNull() == null || it.toInt() < 0) }) error = true
                else onSave(input.map { it.toIntOrNull() ?: 0 })
            }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(24.dp))
        }
    }
}
