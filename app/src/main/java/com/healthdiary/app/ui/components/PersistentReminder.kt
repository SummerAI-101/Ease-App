package com.healthdiary.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.healthdiary.app.HealthDiaryApp
import com.healthdiary.app.data.ReminderEvent
import kotlinx.coroutines.flow.map

/** Read before showing, persist before navigation. The UI never owns the read truth. */
@Composable
fun PersistentReminder(event: ReminderEvent, content: @Composable ((() -> Unit) -> Unit) -> Unit) {
    val container = (LocalContext.current.applicationContext as HealthDiaryApp).container
    val unreadFlow = remember(event.id) { container.settingsStore.reminderStatus(event).map { it?.read != true } }
    val unread by unreadFlow.collectAsStateWithLifecycle(initialValue = null)
    var opening by remember(event.id) { mutableStateOf(false) }
    LaunchedEffect(event.id) { container.settingsStore.updateReminder(event) }
    AnimatedVisibility(visible = unread == true, exit = fadeOut() + shrinkVertically()) {
        content { action ->
            if (!opening) {
                opening = true
                container.viewReminder(event, onFailed = { opening = false }) { opening = false; action() }
            }
        }
    }
}
