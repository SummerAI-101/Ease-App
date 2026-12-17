package com.healthdiary.app.ui.notify

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.graphics.drawable.Icon
import androidx.core.app.NotificationCompat
import com.healthdiary.app.R

// System UI supplies the app badge. A large icon would add a second image.
internal fun NotificationCompat.Builder.easeIcons(): NotificationCompat.Builder =
    setSmallIcon(R.drawable.ease_status_mascot)

internal fun removeLegacyNotificationThumbnails(context: Context) {
    val manager = context.getSystemService(NotificationManager::class.java)
    if (!manager.areNotificationsEnabled()) return
    fun withoutThumbnail(old: Notification): Notification =
        Notification.Builder.recoverBuilder(context, old)
            .setSmallIcon(R.drawable.ease_status_mascot)
            .setLargeIcon(null as Icon?)
            .setOnlyAlertOnce(true)
            .build()

    manager.activeNotifications.filter { it.notification.getLargeIcon() != null }.forEach { active ->
        runCatching {
            val updated = withoutThumbnail(active.notification)
            updated.publicVersion = active.notification.publicVersion?.let(::withoutThumbnail)
            manager.notify(active.tag, active.id, updated)
        }
    }
}
