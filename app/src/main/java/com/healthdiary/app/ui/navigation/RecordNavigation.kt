package com.healthdiary.app.ui.navigation

import kotlinx.coroutines.flow.MutableStateFlow

/** One-shot date focus when opening an existing record page from chat. */
object RecordNavigation {
    val paymentEvent = MutableStateFlow<String?>(null)
    val waterDate = MutableStateFlow<String?>(null)
    val expenseRecord = MutableStateFlow<com.healthdiary.app.data.record.RecordDraft?>(null)
    val expenseDate = MutableStateFlow<String?>(null)
}
