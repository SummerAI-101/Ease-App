package com.healthdiary.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.ui.window.DialogProperties

/** Custom modal content uses the same bottom entrance and dismissal policy as confirmations. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EaseDialog(
    onDismissRequest: () -> Unit,
    properties: DialogProperties = DialogProperties(),
    content: @Composable () -> Unit
) {
    AppBottomSheet(onDismiss = onDismissRequest,
        scrollable = true,
        dismissOnBackPress = properties.dismissOnBackPress,
        dismissOnClickOutside = properties.dismissOnClickOutside) { content() }
}
