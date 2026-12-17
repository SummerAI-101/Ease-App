package com.healthdiary.app.ui.agenda

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.R
import com.healthdiary.app.ui.components.EasePrimaryButton
import com.healthdiary.app.ui.components.LocalCardTone
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.LocalOverlayStyle
import com.healthdiary.app.ui.theme.LocalEaseTokens
import com.healthdiary.app.ui.components.TimeWheelColumn
import com.healthdiary.app.ui.components.TimeWheelHeight
import com.healthdiary.app.ui.components.TimeWheelItemHeight

/** 快捷键的兜底一组。用户已经有行程时会优先显示他自己用过的时间 */
private val DefaultQuickTimes = listOf("07:00", "12:00", "18:00", "21:00")

/**
 * 选时间：底部面板（取代原来那个居中的 `EaseAlertDialog`）。
 *
 * 与睡眠、便便和生活页共用紧凑的循环时间滚轮。
 *
 * ## 取舍
 *
 * 面板里改的是**临时值**，点「确定」才回写；下滑或点遮罩关闭 = 放弃。
 * 所以 [onConfirm] 才是唯一的落地口。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TimePickerSheet(
    initial: String,
    /** 用户已有行程里用过的时间，排在快捷键最前面 */
    usedTimes: List<String> = emptyList(),
    showQuickTimes: Boolean = true,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var temp by remember { mutableStateOf(normalizeTime(initial)) }
    var wheelRevision by remember { mutableStateOf(0) }

    val accent = LocalCardTone.current.accentNow
    // ⚠️ 2026-10-11：这一对原来写死成 `SoftBlue*`（固定的浅蓝底 + 蓝字）。
    // 纸感主题下它就是一块**冷蓝小牌**压在暖白面板上 —— 用户说的「选择器还留着旧颜色」。
    // 现在底走浮层的「凹槽色」、字走主题主色，三套主题各自成立。
    val chipBg = LocalOverlayStyle.current?.tile ?: LocalEaseTokens.current.wellFill
    val chipInk = MaterialTheme.colorScheme.primary

    val quick = remember(usedTimes, showQuickTimes) {
        if (!showQuickTimes) return@remember emptyList()
        (usedTimes.filter { isValidTime(it) }.distinct() + DefaultQuickTimes)
            .distinct()
            .take(4)
    }

    val h = temp.substringBefore(":").toIntOrNull() ?: 9
    val m = temp.substringAfter(":", "").toIntOrNull() ?: 0

    AppBottomSheet(onDismiss = onDismiss, scrollable = true) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, bottom = if (showQuickTimes) 24.dp else 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // ① 时段小标签 + 大字当前时间
            Box(
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(chipBg)
                    .padding(horizontal = 9.dp, vertical = 2.dp)
            ) {
                Text(
                    stringResource(periodRes(h)),
                    style = MaterialTheme.typography.labelMedium,
                    color = chipInk
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    temp,
                    fontSize = 40.sp,
                    fontWeight = FontWeight.Medium,
                    color = accent
                )
            }

            Spacer(Modifier.height(14.dp))

            if (quick.isNotEmpty()) {
                // ② 常用时间快捷键
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quick.forEach { t ->
                        val on = t == temp
                        Box(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(15.dp))
                                .background(
                                    if (on) chipBg else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .clickable { temp = t; wheelRevision++ }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                t,
                                fontSize = 13.sp,
                                fontWeight = if (on) FontWeight.Medium else FontWeight.Normal,
                                color = if (on) chipInk else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
            }

            // ③ 滚轮：中间一条选中带，两列夹一个冒号
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(TimeWheelHeight),
                contentAlignment = Alignment.Center
            ) {
                // 选中条画在**最底层**，数字压在上面
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(TimeWheelItemHeight)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.10f))
                )
                key(wheelRevision) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TimeWheelColumn(
                        count = 24,
                        accent = accent,
                        selected = h,
                        onSelect = { temp = String.format("%02d:%02d", it, m) },
                        modifier = Modifier.weight(1f)
                    )
                    // 冒号：28sp、和选中行垂直居中
                    Text(
                        ":",
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Medium,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )
                    TimeWheelColumn(
                        count = 60,
                        accent = accent,
                        selected = m,
                        onSelect = { temp = String.format("%02d:%02d", h, it) },
                        modifier = Modifier.weight(1f)
                    )
                }
                }
            }

            Spacer(Modifier.height(16.dp))

            // ④ 只有一个主按钮：下滑/点遮罩 = 放弃修改
            EasePrimaryButton(
                onClick = { onConfirm(temp) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.agenda_time_confirm))
            }
        }
    }
}

/** 时段：凌晨 / 上午 / 中午 / 下午 / 晚上 */
private fun periodRes(h: Int): Int = when (h) {
    in 0..4 -> R.string.agenda_period_dawn
    in 5..10 -> R.string.agenda_period_morning
    in 11..12 -> R.string.agenda_period_noon
    in 13..17 -> R.string.agenda_period_afternoon
    else -> R.string.agenda_period_evening
}

/** `9:5` / `09:05` 之类都归一成 `HH:mm`；认不出回落到 09:00 */
private fun normalizeTime(raw: String): String {
    val p = raw.split(":")
    val h = p.getOrNull(0)?.trim()?.toIntOrNull() ?: return "09:00"
    val m = p.getOrNull(1)?.trim()?.toIntOrNull() ?: 0
    if (h !in 0..23 || m !in 0..59) return "09:00"
    return String.format("%02d:%02d", h, m)
}

private fun isValidTime(s: String): Boolean {
    val p = s.split(":")
    if (p.size != 2) return false
    val h = p[0].toIntOrNull() ?: return false
    val m = p[1].toIntOrNull() ?: return false
    return h in 0..23 && m in 0..59
}
