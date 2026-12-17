package com.healthdiary.app.ui.plan

import com.healthdiary.app.ui.icons.EaseIcons

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.material3.FilterChip
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.components.ConfirmDialog
import com.healthdiary.app.ui.components.SaveButton
import com.healthdiary.app.ui.components.SectionTitle
import com.healthdiary.app.ui.components.SoftCard
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.theme.AccentOk
import com.healthdiary.app.ui.theme.AccentTarget
import com.healthdiary.app.ui.theme.AccentWeight
import com.healthdiary.app.ui.theme.InputFieldShape
import com.healthdiary.app.util.Format
import com.healthdiary.app.ui.components.EaseFilterChip
import com.healthdiary.app.ui.components.easeFieldColors

/**
 * 目标体重：首页「目标体重」那张卡点进来的编辑页。
 *
 * 只改**一个值**（档案里的 `targetWeightKg`），保存走现成的
 * `HealthRepository.saveProfileWithMetrics`，并且把身高体重原样传回去——
 * 那个方法内部「和上次不同才写新记录」的两个分支都不会命中，
 * **不会在体重历史里凭空多出一个点**。
 *
 * 有未保存的改动时返回会先问一句（返回键也拦），避免改完随手划走就丢了。
 */
@Composable
fun TargetWeightScreen(container: AppContainer, navController: NavController) {
    val vm: WeightDetailViewModel = viewModel { WeightDetailViewModel(container) }
    val s by vm.state.collectAsStateWithLifecycle()
    val saving by vm.saving.collectAsStateWithLifecycle()

    // 用字符串存输入：直接拿 Float 的话用户删到一半（"1" / "12"）会被立刻纠正，
    // 根本没法把 "110" 改成 "95"
    var text by remember(s.targetWeight) {
        mutableStateOf(if (s.targetWeight > 0f) Format.weight(s.targetWeight) else "")
    }
    var showDiscard by remember { mutableStateOf(false) }

    val entered = text.toFloatOrNull()
    val dirty = entered != null && kotlin.math.abs(entered - s.targetWeight) > 0.05f
    val valid = entered != null && entered in 30f..200f

    fun leave() {
        if (dirty) showDiscard = true else navController.popBackStack()
    }

    BackHandler { leave() }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        SubTopBar("目标体重", onBack = { leave() })

        if (!s.ready) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "先完善档案 · 才能设置目标体重",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@Column
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(Modifier.fillMaxWidth()) {
                    SectionTitle("目标", trailing = "档案目标")
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = {
                            val v = (entered ?: s.targetWeight) - 0.1f
                            text = Format.weight(v.coerceAtLeast(30f))
                        }) {
                            Icon(EaseIcons.Remove, "减 0.1kg", tint = MaterialTheme.colorScheme.primary)
                        }
                        com.healthdiary.app.ui.theme.WallpaperControl {
OutlinedTextField(
                            colors = easeFieldColors(),
                            value = text,
                            onValueChange = { raw ->
                                // 只留数字和一个小数点，最多一位小数——和全站金额/克重的输入规则一致
                                text = raw.filter { it.isDigit() || it == '.' }
                                    .let { v ->
                                        val i = v.indexOf('.')
                                        if (i < 0) v.take(5) else v.take(i + 2)
                                    }
                            },
                            suffix = { Text("kg") },
                            singleLine = true,
                            isError = text.isNotEmpty() && !valid,
                            textStyle = MaterialTheme.typography.displaySmall,
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                keyboardType = KeyboardType.Decimal
                            ),
                            modifier = Modifier.weight(1f),
                            shape = InputFieldShape
                        )
}
                        IconButton(onClick = {
                            val v = (entered ?: s.targetWeight) + 0.1f
                            text = Format.weight(v.coerceAtMost(200f))
                        }) {
                            Icon(EaseIcons.Add, "加 0.1kg", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    // 常用档：从当前体重往下 5 / 10 / 15 kg，省得手动算
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5f, 10f, 15f).forEach { d ->
                            val v = (s.currentWeight - d).coerceAtLeast(30f)
                            EaseFilterChip(
                                selected = entered != null && kotlin.math.abs(entered - v) < 0.05f,
                                onClick = { text = Format.weight(v) },
                                label = { Text("${Format.weight(v)}") }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (text.isEmpty()) "还没有设置目标体重"
                        else vm.hintFor(entered ?: 0f, s.currentWeight),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (text.isNotEmpty() && !valid) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                Column(Modifier.fillMaxWidth()) {
                    SectionTitle("现在在哪")
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth()) {
                        listOf("起点" to s.initialWeight, "当前" to s.currentWeight, "目标" to (entered ?: s.targetWeight)).forEach { (label, value) ->
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(Format.weight(value), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                                Text(label + " · kg", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    // 用输入框里的值实时预览进度：改数字的时候进度条跟着动，
                    // 「设成 95 和设成 105 差多少」一眼就看出来了
                    val preview = if (entered != null && entered > 0f) {
                        if (s.initialWeight > entered) {
                            ((s.initialWeight - s.currentWeight) / (s.initialWeight - entered))
                                .coerceIn(0f, 1f)
                        } else 0f
                    } else s.progress
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(MaterialTheme.shapes.small)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        if (preview > 0.01f) {
                            Box(
                                Modifier
                                    .fillMaxWidth(preview)
                                    .height(10.dp)
                                    .clip(MaterialTheme.shapes.small)
                                    .background(AccentOk)
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth()) {
                        Text(
                            "起点 ${Format.weight(s.initialWeight)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "已走 ${(preview * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = AccentOk,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "目标 ${Format.weight(entered ?: s.targetWeight)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item {
                Text(
                    "目标体重只影响「专属减肥计划」算出来的建议摄入与预计周期，" +
                        "不会改动任何已有的体重记录",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }

        SaveButton(
            label = "保存目标体重",
            accent = MaterialTheme.colorScheme.primary,
            enabled = dirty && valid && !saving,
            saving = saving,
            onClick = {
                val v = entered ?: return@SaveButton
                vm.saveTarget(v) { navController.popBackStack() }
            },
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 20.dp)
        )
    }

    if (showDiscard) {
        ConfirmDialog(
            title = "还没保存",
            message = "目标体重改成了 ${text} kg，还没保存。确定离开？",
            confirmText = "放弃修改",
            danger = true,
            onConfirm = {
                showDiscard = false
                navController.popBackStack()
            },
            onDismiss = { showDiscard = false }
        )
    }
}

@Composable
private fun StatLine(label: String, value: Float, accent: androidx.compose.ui.graphics.Color) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(EaseIcons.Flag, null, tint = accent, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            "${Format.weight(value)} kg",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
