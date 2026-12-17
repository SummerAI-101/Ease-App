package com.healthdiary.app.ui.water

import androidx.compose.foundation.layout.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.EasePrimaryButton
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.SheetHeader
import com.healthdiary.app.ui.components.Stepper

/** Both Water → Set target and Settings → Water target use this exact bottom panel. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WaterGoalSheet(current: Int, onConfirm: (Int) -> Unit, onDismiss: () -> Unit) {
    var goal by rememberSaveable { mutableFloatStateOf(current.toFloat()) }
    AppBottomSheet(onDismiss = onDismiss, scrollable = true) {
        SheetHeader("每日喝水目标", onDismiss)
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(24.dp))
            Stepper(goal, { goal = it }, step = 100f, min = 500f, max = 5000f, suffix = " ml")
            Spacer(Modifier.height(24.dp))
            EasePrimaryButton("保存目标", onClick = { onConfirm(goal.toInt()) }, modifier = Modifier.fillMaxWidth())
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("取消") }
            Spacer(Modifier.height(12.dp))
        }
    }
}
