package com.healthdiary.app.ui.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.os.Build

internal object ReminderAlarm {
    fun hasExactPermission(context: Context): Boolean =
        context.getSystemService(AlarmManager::class.java)?.let(::canScheduleExactly) ?: false

    private fun canScheduleExactly(alarms: AlarmManager) =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()

    fun schedule(alarms: AlarmManager, at: Long, operation: PendingIntent) {
        if (canScheduleExactly(alarms)) {
            try {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, operation)
                return
            } catch (_: SecurityException) {
                // Access may change between the permission check and the call.
            }
        }
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, operation)
    }
}
