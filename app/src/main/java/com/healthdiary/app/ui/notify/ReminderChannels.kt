package com.healthdiary.app.ui.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import com.healthdiary.app.util.AppCopy

internal object ReminderChannels {
    fun alert(context: Context, id: String, name: String, description: String? = null): String {
        val manager = context.getSystemService(NotificationManager::class.java)
        val alertId = "$id.alert"
        val translatedName = AppCopy.notice(name)
        val translatedDescription = description?.let(AppCopy::forApp)
        fun updateCopy(channel: NotificationChannel) {
            if (channel.name?.toString() != translatedName || channel.description != translatedDescription) {
                channel.name = translatedName
                channel.description = translatedDescription
                manager.createNotificationChannel(channel)
            }
        }
        manager.getNotificationChannel(alertId)?.let {
            updateCopy(it)
            return alertId
        }
        val old = manager.getNotificationChannel(id)
        if (old == null) {
            manager.createNotificationChannel(NotificationChannel(id, translatedName, NotificationManager.IMPORTANCE_HIGH).apply {
                this.description = translatedDescription
            })
            return id
        }
        // Android freezes a created channel's importance. Migrate the previous app default only.
        if (Build.VERSION.SDK_INT < 29 || old.hasUserSetImportance() ||
            old.importance != NotificationManager.IMPORTANCE_DEFAULT || old.sound == null) {
            updateCopy(old)
            return id
        }
        manager.createNotificationChannel(NotificationChannel(alertId, translatedName, NotificationManager.IMPORTANCE_HIGH).apply {
            this.description = translatedDescription
            setSound(old.sound, old.audioAttributes)
            vibrationPattern = old.vibrationPattern
            enableVibration(old.shouldVibrate())
            setShowBadge(old.canShowBadge())
            lockscreenVisibility = old.lockscreenVisibility
        })
        return alertId
    }

    fun settings(context: Context, id: String): Intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        .putExtra(Settings.EXTRA_CHANNEL_ID, id)
}
