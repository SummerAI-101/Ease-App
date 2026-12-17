package com.healthdiary.app.ui.notify

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.healthdiary.app.HealthDiaryApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

/** Refresh rolling reminders with the receiver alive through the database reads. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        when (action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
            ACTION_QUICKBOOT_POWERON,
            ACTION_REFRESH_AGENDA -> Unit
            else -> return
        }
        val app = context.applicationContext as? HealthDiaryApp ?: return
        if (!app.packageTrusted) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                withTimeout(8_000) {
                    if (action == Intent.ACTION_MY_PACKAGE_REPLACED) {
                        runCatching { removeLegacyNotificationThumbnails(context) }
                            .onFailure { Log.w("EaseReminder", "Could not refresh notification icons", it) }
                    }
                    app.container.syncAgendaRemindersNow()
                    if (action != ACTION_REFRESH_AGENDA) syncStudyReminders(context, app)
                }
            } catch (error: Exception) {
                Log.w("EaseReminder", "Could not restore reminder schedule", error)
            } finally {
                pending.finish()
            }
        }
        if (action != ACTION_REFRESH_AGENDA) app.container.refreshReminderAlarms()
    }

    internal companion object {
        const val ACTION_REFRESH_AGENDA = "com.healthdiary.app.REFRESH_AGENDA_REMINDERS"
        private const val ACTION_QUICKBOOT_POWERON = "android.intent.action.QUICKBOOT_POWERON"
    }
}
