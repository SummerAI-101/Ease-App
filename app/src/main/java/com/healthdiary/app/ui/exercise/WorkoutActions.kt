package com.healthdiary.app.ui.exercise

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.components.CheckInButton
import com.healthdiary.app.ui.components.EaseActionButton
import com.healthdiary.app.ui.icons.EaseIcons

@Composable
internal fun WorkoutActions(
    checked: Boolean,
    onToggle: () -> Unit,
    timer: WorkoutTimer?,
    onTimer: () -> Unit,
    enabled: Boolean
) {
    val (timerLabel, timerIcon) = when {
        timer?.finished == true -> "保存运动" to EaseIcons.Check
        timer?.running == true -> "运动计时中" to EaseIcons.Schedule
        timer != null -> "继续运动" to EaseIcons.DirectionsRun
        else -> "开始运动" to EaseIcons.DirectionsRun
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        EaseActionButton(timerLabel, timerIcon, onTimer, enabled = enabled, showLabel = true)
        CheckInButton(
            if (checked) "已打卡" else "打卡",
            checked = checked,
            onClick = onToggle,
            enabled = enabled,
            reversible = true
        )
    }
}
