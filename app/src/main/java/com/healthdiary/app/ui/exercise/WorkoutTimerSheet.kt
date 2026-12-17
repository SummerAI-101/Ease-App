@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.healthdiary.app.ui.exercise

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.ConfirmDialog
import com.healthdiary.app.ui.components.EaseIcon
import com.healthdiary.app.ui.components.EasePrimaryButton
import com.healthdiary.app.ui.components.EaseSecondaryButton
import com.healthdiary.app.ui.components.EaseText
import com.healthdiary.app.ui.components.EaseToast
import com.healthdiary.app.ui.components.EaseToolbarButton
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.ui.theme.InputFieldShape
import com.healthdiary.app.util.Calculations
import java.util.Locale
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
internal fun WorkoutTimerSheet(
    vm: WorkoutTimerViewModel,
    weightKg: Float,
    onSaved: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val timer by vm.timer.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val ready by vm.ready.collectAsStateWithLifecycle()
    val session = timer
    val running = session?.running == true
    val finished = session?.finished == true
    var discard by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var elapsed by remember { mutableLongStateOf(0L) }
    LaunchedEffect(session) {
        while (true) {
            elapsed = session?.let(vm::elapsed) ?: 0L
            if (!running) break
            delay(250)
        }
    }

    var minutesText by rememberSaveable(session?.uid, finished) { mutableStateOf("") }
    var kcalText by rememberSaveable(session?.uid, finished) { mutableStateOf("") }
    val maxMinutes = (session?.elapsedMs ?: 0L) / 60000f
    val minutes = if (minutesText.isBlank()) maxMinutes else minutesText.toFloatOrNull()
    val met = session?.met ?: 6f
    val estimated = Calculations.exerciseKcal(met, weightKg, minutes?.takeIf { it.isFinite() && it > 0f } ?: 0f)
    val kcal = if (kcalText.isBlank()) estimated else kcalText.toFloatOrNull()
    val liveKcal = Calculations.exerciseKcal(met, weightKg, elapsed / 60000f)
    val validDuration = minutes != null && session?.validMinutes(minutes) == true
    val validKcal = kcal != null && kcal.isFinite() && kcal >= 0f
    val shownKcal = (if (finished) kcal?.takeIf { validKcal } ?: estimated else liveKcal)
        .takeIf { it.isFinite() && it >= 0f } ?: 0f
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography

    AppBottomSheet(onDismiss, scrollable = false) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = LocalConfiguration.current.screenHeightDp.dp * .86f)
                .imePadding().verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                EaseText(
                    if (finished) "保存运动" else "运动计时",
                    Modifier.weight(1f), style = type.titleLarge, fontWeight = FontWeight.SemiBold
                )
                if (session != null) {
                    Box {
                        EaseToolbarButton(EaseIcons.MoreHoriz, "更多操作", { menu = true }, enabled = !busy)
                        com.healthdiary.app.ui.components.EaseGlassDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { EaseText("放弃本次运动", color = colors.error) },
                                leadingIcon = { EaseIcon(EaseIcons.DeleteOutline, null, tint = colors.error) },
                                onClick = {
                                    menu = false
                                    discard = true
                                }
                            )
                        }
                    }
                }
                EaseToolbarButton(EaseIcons.ExpandMore, "收起计时", onDismiss)
            }

            val seconds = elapsed / 1000
            val clock = String.format(Locale.ROOT, "%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
            Column(
                Modifier.fillMaxWidth().background(colors.primary.copy(alpha = .07f), RoundedCornerShape(22.dp))
                    .padding(horizontal = 14.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Row(
                    Modifier.background(colors.primary.copy(alpha = .09f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val glyph = when {
                        finished -> EaseIcons.Check
                        running -> EaseIcons.DirectionsRun
                        session != null -> EaseIcons.Pause
                        else -> EaseIcons.DirectionsRun
                    }
                    EaseIcon(glyph, null, Modifier.size(17.dp), tint = colors.primary)
                    EaseText(
                        when {
                            finished -> "计时结束"
                            running -> "运动中"
                            session != null -> "已暂停"
                            else -> "准备开始"
                        },
                        style = type.labelMedium, color = colors.primary
                    )
                }
                val digitSize = if (LocalConfiguration.current.screenWidthDp < 360) 39.sp else 52.sp
                EaseText(
                    clock, fontSize = digitSize, fontFamily = FontFamily.Monospace,
                    letterSpacing = (-1.5).sp, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false
                )
                EaseText("估算消耗 ${shownKcal.roundToInt()} kcal", style = type.bodySmall, color = colors.onSurfaceVariant)
            }

            when {
                session == null -> {
                    EasePrimaryButton("开始计时", { vm.start() }, Modifier.fillMaxWidth(), enabled = ready && !busy)
                    EaseText("保存本次运动后会自动打卡", style = type.bodySmall, color = colors.onSurfaceVariant)
                }
                !finished -> {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        EaseSecondaryButton(
                            if (running) "暂停" else "继续运动",
                            vm::pauseOrResume, Modifier.weight(1f), enabled = !busy
                        )
                        EasePrimaryButton(
                            "结束运动", vm::finish, Modifier.weight(1f), enabled = !busy && elapsed > 0L
                        )
                    }
                    if (running) EaseText("收起后继续计时", style = type.bodySmall, color = colors.onSurfaceVariant)
                }
                else -> {
                    OutlinedTextField(
                        value = minutesText, onValueChange = { minutesText = it },
                        label = { EaseText("运动时长（分钟）") },
                        placeholder = { EaseText(durationLabel(maxMinutes)) },
                        supportingText = { EaseText("留空使用计时时长 可调整为更短的时长") },
                        isError = !validDuration,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true, modifier = Modifier.fillMaxWidth(), shape = InputFieldShape
                    )
                    OutlinedTextField(
                        value = kcalText, onValueChange = { kcalText = it },
                        label = { EaseText("运动消耗（kcal）") },
                        placeholder = { EaseText("估算 ${estimated.roundToInt()} kcal") },
                        supportingText = { EaseText("可填写设备测量值 留空使用估算值") },
                        isError = !validKcal,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true, modifier = Modifier.fillMaxWidth(), shape = InputFieldShape
                    )
                    EasePrimaryButton(
                        "保存并打卡",
                        onClick = {
                            if (minutes != null && kcal != null) {
                                vm.save(minutes, kcal) { date ->
                                    onSaved(date)
                                    onDismiss()
                                    EaseToast.showSuccess("运动已记录 已打卡")
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = validDuration && validKcal && !busy
                    )
                }
            }
        }
    }
    if (discard) {
        ConfirmDialog(
            title = "放弃本次运动？",
            message = "这次计时不会保存为运动记录",
            danger = true,
            onConfirm = {
                vm.discard()
                discard = false
            },
            onDismiss = { discard = false }
        )
    }
}

private fun durationLabel(minutes: Float): String = "%.2f".format(Locale.ROOT, minutes)
