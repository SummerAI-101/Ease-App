package com.healthdiary.app.ui.notify

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.healthdiary.app.HealthDiaryApp
import com.healthdiary.app.MainActivity
import com.healthdiary.app.R
import com.healthdiary.app.data.SettingsStore
import com.healthdiary.app.util.AppCopy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 餐后 2 小时测血糖提醒：
 * - 用户在血糖页一键开启，或开启「记餐后自动开启 2 小时测糖提醒」后记录早/午/晚餐自动排期。
 * - 使用 [AlarmManager] 准点推送，点击通知直达「血糖记录」页。
 */
object PostMealSugarReminder {
    private const val CHANNEL = "post_meal_sugar"
    private const val ACTION_FIRE = "com.healthdiary.app.action.POST_MEAL_SUGAR_FIRE"
    private const val REQUEST_CODE = 6825
    private const val NOTIF_ID = 6825
    const val TWO_HOURS_MS = 2L * 60L * 60L * 1000L

    fun ensureChannel(context: Context): String =
        ReminderChannels.alert(context, CHANNEL, "餐后测血糖提醒", "餐后 2 小时提醒测量并记录血糖")

    private fun pending(context: Context, mealLabel: String = "", atMs: Long = 0L): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, PostMealSugarReceiver::class.java)
                .setAction(ACTION_FIRE)
                .putExtra("mealLabel", mealLabel)
                .putExtra("atMs", atMs),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    suspend fun schedule(
        context: Context,
        settings: SettingsStore,
        mealLabel: String,
        delayMs: Long = TWO_HOURS_MS
    ): Long {
        val triggerAt = System.currentTimeMillis() + delayMs.coerceAtLeast(60_000L)
        settings.setPostMealSugarReminder(triggerAt, mealLabel)
        scheduleAlarmOnly(context, triggerAt, mealLabel)
        return triggerAt
    }

    internal fun scheduleAlarmOnly(context: Context, triggerAtMs: Long, mealLabel: String) {
        val am = context.getSystemService(AlarmManager::class.java)
        ensureChannel(context)
        am.cancel(pending(context))
        ReminderAlarm.schedule(am, triggerAtMs, pending(context, mealLabel, triggerAtMs))
    }

    suspend fun cancel(context: Context, settings: SettingsStore) {
        val am = context.getSystemService(AlarmManager::class.java)
        val nm = context.getSystemService(NotificationManager::class.java)
        am.cancel(pending(context))
        nm.cancel(NOTIF_ID)
        settings.clearPostMealSugarReminder()
    }

    suspend fun restoreIfPending(context: Context, settings: SettingsStore) {
        val atMs = settings.postMealSugarRemindAtMs.first()
        val label = settings.postMealSugarMealLabel.first()
        if (atMs > System.currentTimeMillis()) {
            scheduleAlarmOnly(context, atMs, label)
        } else if (atMs > 0L) {
            settings.clearPostMealSugarReminder()
        }
    }
}

class PostMealSugarReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val container = (context.applicationContext as HealthDiaryApp).container
                val settings = container.settingsStore
                if (intent.action == "com.healthdiary.app.action.POST_MEAL_SUGAR_FIRE") {
                    val expectedAt = settings.postMealSugarRemindAtMs.first()
                    val mealLabel = intent.getStringExtra("mealLabel")
                        ?.takeIf { it.isNotBlank() }
                        ?: settings.postMealSugarMealLabel.first().ifBlank { "餐" }
                    settings.clearPostMealSugarReminder()
                    val intentAt = intent.getLongExtra("atMs", 0L)
                    val stillValid = expectedAt == 0L || kotlin.math.abs(expectedAt - intentAt) < 10_000L
                    if (stillValid && NotificationManagerCompat.from(context).areNotificationsEnabled()) {
                        val open = PendingIntent.getActivity(
                            context,
                            6825,
                            Intent(context, MainActivity::class.java)
                                .setData(Uri.parse("ease://blood-sugar")),
                            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                        )
                        val title = AppCopy.notice("${mealLabel.trim().removeSuffix("后")}后 2 小时")
                        val body = AppCopy.notice("记得测一下血糖哦")
                        val notification = NotificationCompat.Builder(
                            context,
                            PostMealSugarReminder.ensureChannel(context)
                        )
                            .easeIcons()
                            .setContentTitle(title)
                            .setContentText(body)
                            .setCategory(NotificationCompat.CATEGORY_REMINDER)
                            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                            .setContentIntent(open)
                            .setAutoCancel(true)
                            .build()
                        runCatching { NotificationManagerCompat.from(context).notify(6825, notification) }
                    }
                } else {
                    PostMealSugarReminder.restoreIfPending(context, settings)
                }
            } finally {
                pending.finish()
            }
        }
    }
}
