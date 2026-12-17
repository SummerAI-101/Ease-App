package com.healthdiary.app.ui.notify

import android.content.Intent
import com.healthdiary.app.data.ReminderEvent

internal object ReminderIntents {
    fun attach(intent: Intent, event: ReminderEvent, notificationId: Int) {
        intent.putExtra("ease.event.type", event.type)
        intent.putExtra("ease.event.record", event.recordId)
        intent.putExtra("ease.event.version", event.version)
        intent.putExtra("ease.event.created", event.createdAt)
        intent.putExtra("ease.event.notification", notificationId)
    }
    fun event(intent: Intent): ReminderEvent? {
        val type = intent.getStringExtra("ease.event.type") ?: return null
        val record = intent.getStringExtra("ease.event.record") ?: return null
        val version = intent.getStringExtra("ease.event.version") ?: return null
        return ReminderEvent(type, record, version, intent.getLongExtra("ease.event.created", 0))
    }
}
