package com.healthdiary.app.ui.notify

import com.healthdiary.app.util.AppCopy
import android.app.*
import android.content.*
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.healthdiary.app.HealthDiaryApp
import com.healthdiary.app.MainActivity
import com.healthdiary.app.R
import com.healthdiary.app.data.fasting.EatingWindow
import com.healthdiary.app.data.accountStorageKey
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import java.time.ZonedDateTime

object EatingWindowReminder {
    private const val CHANNEL = "eating_window"
    fun ensureChannel(context: Context): String = ReminderChannels.alert(context, CHANNEL, "进食窗口提醒")
    private fun pending(context: Context, code: Int, signature: String = "", at: Long = 0) = PendingIntent.getBroadcast(
        context, code, Intent(context,EatingWindowReceiver::class.java).setAction("window.$code")
            .putExtra("signature",signature).putExtra("at",at), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    private fun signature(email: String, value: EatingWindow) = accountStorageKey(email)+":"+value.toString()
    fun sync(context: Context, email: String, value: EatingWindow) {
        val am = context.getSystemService(AlarmManager::class.java)
        val nm = context.getSystemService(NotificationManager::class.java)
        ensureChannel(context)
        for (code in 6810..6811) { am.cancel(pending(context,code)); if (!value.enabled || !value.reminders) nm.cancel(code) }
        if (!value.enabled || !value.reminders) return
        val now = ZonedDateTime.now()
        listOf(value.startMinute,value.endMinute).forEachIndexed { i, minute ->
            var next = now.toLocalDate().atStartOfDay(now.zone).withHour(minute/60).withMinute(minute%60)
            if (next <= now) next=next.plusDays(1)
            val at=next.toInstant().toEpochMilli()
            ReminderAlarm.schedule(am, at, pending(context,6810+i,signature(email,value),at))
        }
    }
    fun valid(intent: Intent, email: String, value: EatingWindow): Boolean = value.enabled && value.reminders &&
        intent.getStringExtra("signature")==signature(email,value) &&
        System.currentTimeMillis()-intent.getLongExtra("at",0) in 0..3_600_000
}

internal fun eatingWindowNotice(value: EatingWindow, now: ZonedDateTime): Pair<String, String> {
    val status = value.status(now)
    val next = status.next
    val clock = EatingWindow.hm(next.hour * 60 + next.minute)
    val time = if (next.toLocalDate() == now.toLocalDate()) clock else "明天 $clock"
    return if (status.eating) {
        "断食结束啦" to "好好吃饭吧 · $time 再开始"
    } else {
        "断食开始啦" to "$time 结束 · 不舒服就暂停并进食"
    }
}

class EatingWindowReceiver: BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending=goAsync()
        CoroutineScope(SupervisorJob()+Dispatchers.IO).launch {
            try {
                val c=(context.applicationContext as HealthDiaryApp).container
                val email=c.settingsStore.localOwner.first();val value=c.eatingWindow.read(email)
                if (intent.action?.startsWith("window.")==true && EatingWindowReminder.valid(intent,email,value)) {
                    val (title, body) = eatingWindowNotice(value, ZonedDateTime.now())
                    EatingWindowReminder.sync(context,email,value)
                    if (NotificationManagerCompat.from(context).areNotificationsEnabled()) {
                        val open=PendingIntent.getActivity(context,6810,Intent(context,MainActivity::class.java)
                            .setData(android.net.Uri.parse("ease://eating-window")),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
                        val notification=NotificationCompat.Builder(context, EatingWindowReminder.ensureChannel(context)).easeIcons()
                            .setContentTitle(AppCopy.notice(title))
                            .setContentText(AppCopy.notice(body))
                            .setCategory(NotificationCompat.CATEGORY_REMINDER).setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                            .setContentIntent(open).setAutoCancel(true).build()
                        runCatching {
                            // Replace the previous phase so opposite reminders never coexist.
                            val manager = NotificationManagerCompat.from(context)
                            manager.cancel(6811)
                            manager.notify(6810, notification)
                        }
                    }
                } else EatingWindowReminder.sync(context,email,value)
            } finally { pending.finish() }
        }
    }
}
