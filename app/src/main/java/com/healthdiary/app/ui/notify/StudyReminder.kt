package com.healthdiary.app.ui.notify

import com.healthdiary.app.util.AppCopy
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.healthdiary.app.HealthDiaryApp
import com.healthdiary.app.MainActivity
import com.healthdiary.app.R
import com.healthdiary.app.data.entity.StudyRemindType
import com.healthdiary.app.data.entity.StudyReminderEntity
import com.healthdiary.app.data.entity.StudyPlanEntity
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.StudyStats
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * 知行的学习提醒。**真的用 AlarmManager 排**，不是弹个假 toast 假装提醒。
 *
 * ## 和其它模块的提醒什么关系
 *
 * 和「今日行程」的 [AgendaReminder] **完全独立**：渠道不同、请求码不同、数据源不同。
 * 共用一个渠道的话，用户在学习提醒上点的「静音」会连行程提醒一起静掉。
 *
 * ## 排期策略：每次全量重排
 *
 * `sync` 幂等：先把本模块排过的全撤掉，再按库里当前启用的配置重排一遍。
 * 不像素级 diff「哪条变了」—— 配置一共几条，全量重排更简单，也不会漏。
 * 每次改配置、每次 App 启动都会调它。
 *
 * ## 精确闹钟
 *
 * 有 `SCHEDULE_EXACT_ALARM` 权限就用精确闹钟；没有则降级成 `setAndAllowWhileIdle`
 * （系统可能晚几分钟）。**界面上要把这件事说出来**，不能让用户以为它一定会准点响。
 */
object StudyReminder {

    private const val CHANNEL_ID = "ease_study"
    private const val EXTRA_TYPE = "type"
    private const val EXTRA_REMINDER_ID = "rid"

    /** 本模块排过的闹钟请求码（存 key，重启后撤得掉那些不该再排的） */
    private const val KEY_SCHEDULED = "ease.study.scheduled"

    /** 已发过的通知（同一条当天不重复发） */
    private const val KEY_POSTED = "ease.study.posted"

    fun ensureChannel(context: Context): String = ReminderChannels.alert(context, CHANNEL_ID,
        context.getString(R.string.notif_channel_study), context.getString(R.string.notif_channel_study_desc))

    fun hasExactPermission(context: Context): Boolean = ReminderAlarm.hasExactPermission(context)

    /** 系统通知权限开着没有。没开就说清楚「提醒不会响」，而不是排一个永远不会出现的闹钟 */
    fun hasNotifyPermission(context: Context): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled()

    /**
     * 按当前配置全量重排。**幂等**，可以随便调。
     *
     * 排的是**下一次**触发：每日/未达标提醒取「今天还没到的时间，过了就明天」，
     * 计划结束提醒取「结束前一天 20:00」。排一次只响一次的闹钟在响完之后
     * 由接收器自己再排下一次（`rescheduleAfterFire`），这样不用维护周期闹钟的复杂度。
     */
    @Synchronized
    fun sync(context: Context, reminders: List<StudyReminderEntity>, plans: List<StudyPlanEntity> = emptyList()) {
        ensureChannel(context)
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pm = context.packageManager

        // 先撤掉所有排过的
        scheduledCodes(context).forEach { code ->
            pm.getLaunchIntentForPackage(context.packageName) // 清 PendingIntent 前先确保包内 receiver 可达
            am.cancel(pending(context, code, "", ""))
        }

        val wanted = mutableSetOf<Int>()
        reminders.filter { it.enabled == 1 }.forEach { r ->
            val legacy = Intent(context, StudyReminderReceiver::class.java).apply {
                action = "ease.study.reminder"
                data = android.net.Uri.parse("ease://study/${r.type}/${r.id}")
            }
            PendingIntent.getBroadcast(context, requestCode(r), legacy,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)?.let {
                am.cancel(it)
                it.cancel()
            }
            val at = nextTrigger(r, plan = plans.firstOrNull { it.id == r.planId }) ?: return@forEach
            val code = requestCode(r)
            wanted += code
            val pi = pending(context, code, r.type, r.id.toString())
            ReminderAlarm.schedule(am, at, pi)
        }
        remember(context, wanted)
    }

    /** 下一次该响的时刻（epoch 毫秒）。返回 null = 这条不需要再排（比如计划已经结束） */
    fun nextTrigger(r: StudyReminderEntity, now: Long = System.currentTimeMillis(), plan: StudyPlanEntity? = null): Long? {
        val hm = parseHm(r.timeHhmm) ?: return null
        if (r.type == StudyRemindType.PLAN_END) {
            if (plan == null || plan.paused == 1 || plan.endDate.isBlank()) return null
            return runCatching {
                java.time.LocalDate.parse(plan.endDate).minusDays(1).atTime(hm.first, hm.second)
                    .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                    .takeIf { it > now }
            }.getOrNull()
        }
        val cal = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, hm.first)
            set(Calendar.MINUTE, hm.second)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis <= now) cal.add(Calendar.DAY_OF_MONTH, 1)
        val days = StudyStats.parseWeekdays(r.weekdays)
        if (days.isNotEmpty()) {
            var guard = 0
            while (DateUtils.dayOfWeek(DateUtils.format(cal.time)) !in days && guard < 8) {
                cal.add(Calendar.DAY_OF_MONTH, 1)
                guard++
            }
        }
        return cal.timeInMillis
    }

    private fun parseHm(s: String): Pair<Int, Int>? {
        val parts = s.split(':')
        if (parts.size != 2) return null
        val h = parts[0].trim().toIntOrNull() ?: return null
        val m = parts[1].trim().toIntOrNull() ?: return null
        return if (h in 0..23 && m in 0..59) h to m else null
    }

    /** 请求码：同一个 id 的闹钟只有一个，「完成」和「再提醒」也是同一套码 */
    private fun requestCode(r: StudyReminderEntity): Int = "study:${r.type}:${r.id}".hashCode()

    private fun pending(context: Context, code: Int, type: String, id: String): PendingIntent {
        val intent = Intent(context, StudyReminderReceiver::class.java).apply {
            action = "ease.study.reminder"
            // Cancellation knows only the persisted request code, so data must use it too.
            data = android.net.Uri.parse("ease://study/alarm/$code")
            putExtra(EXTRA_TYPE, type)
            putExtra(EXTRA_REMINDER_ID, id)
        }
        return PendingIntent.getBroadcast(
            context, code, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun openApp(context: Context, event: com.healthdiary.app.data.ReminderEvent, notification: Int): PendingIntent = PendingIntent.getActivity(
        context, notification,
        Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            data = android.net.Uri.parse("ease://study")
            ReminderIntents.attach(this, event, notification)
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    /** 发一条通知。同一天同一条不重复发（`postedKey` 里记着） */
    suspend fun post(context: Context, reminderId: Long, title: String, body: String) {
        val today = DateUtils.today()
        val key = "$reminderId:$today"
        val posted = postedKeys(context)
        if (key in posted) return
        val settings = (context.applicationContext as HealthDiaryApp).container.settingsStore
        val event = com.healthdiary.app.data.ReminderEvent("study", reminderId.toString(), today, 0)
        val status = settings.reminderStatus(event).first()
        if (status?.posted == true || status?.read == true || !hasNotifyPermission(context)) return
        val channel = ensureChannel(context)
        val n = NotificationCompat.Builder(context, channel)
            .easeIcons()
            .setContentTitle(AppCopy.notice(title))
            .setContentText(AppCopy.notice(body))
            .setStyle(NotificationCompat.BigTextStyle().bigText(AppCopy.notice(body)))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openApp(context, event, notificationId(key)))
            .build()
        try { NotificationManagerCompat.from(context).notify(notificationId(key), n) }
        catch (_: SecurityException) { return }
        settings.updateReminder(event, posted = true)
        rememberPosted(context, posted + key)
    }

    private fun notifyPrefs(context: Context) =
        context.getSharedPreferences("ease_study_reminder", Context.MODE_PRIVATE)

    private fun scheduledCodes(context: Context): List<Int> =
        notifyPrefs(context).getStringSet(KEY_SCHEDULED, emptySet())
            .orEmpty().mapNotNull { it.toIntOrNull() }

    private fun remember(context: Context, codes: Set<Int>) {
        notifyPrefs(context).edit()
            .putStringSet(KEY_SCHEDULED, codes.map { it.toString() }.toSet()).apply()
    }

    private fun postedKeys(context: Context): Set<String> =
        notifyPrefs(context).getStringSet(KEY_POSTED, emptySet()).orEmpty()

    private fun rememberPosted(context: Context, keys: Set<String>) {
        // 只留今天的：这个集合是「今天发过没有」，留太久会无限增长
        val today = DateUtils.today()
        notifyPrefs(context).edit().putStringSet(KEY_POSTED, keys.filter { it.endsWith(today) }.toSet()).apply()
    }

    /** 通知 id 跟着 (reminderId, 日期) 走，两天的通知不会互相覆盖 */
    private fun notificationId(key: String): Int = key.hashCode()
}

/**
 * 到点：**现查库**再决定发不发。
 *
 * 为什么必须现查：排期可能是几小时前做的。
 * - 「今天还没达标」这条，到点时用户可能已经学够了 —— 那就别响；
 * - 计划结束提醒那条，计划可能已经被删/暂停了；
 * - 用户在设置里关掉之后，闹钟可能还来不及撤（比如刚关就响）—— 以库里的
 *   `enabled` 为准，**关了就不发**。
 *
 * `goAsync()` 撑住广播的生命周期：Room 查询是挂起的，onReceive 一回来进程就可能被回收。
 */
class StudyReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val type = intent.getStringExtra("type").orEmpty()
        val id = intent.getStringExtra("rid")?.toLongOrNull() ?: return
        val app = context.applicationContext as? HealthDiaryApp ?: return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                deliver(context, app, type, id)
            } catch (_: Exception) {
                // 广播里抛异常 = 进程崩。查库失败就这次不发
            } finally {
                try {
                    // Also rearm when the goal was already reached or delivery was skipped.
                    syncStudyReminders(context, app)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    private suspend fun deliver(context: Context, app: HealthDiaryApp, type: String, id: Long) {
        val repo = app.container.study
        val reminders = repo.reminders.first()
        val r = reminders.firstOrNull { it.id == id && it.type == type && it.enabled == 1 } ?: return

        val today = DateUtils.today()
        val plans = repo.allPlansOnce()
        val records = repo.recordsByRangeOnce(today, today)

        when (type) {
            StudyRemindType.PENDING_GOAL -> {
                // 今天的实际时长 vs 今天的计划目标。没达标才提醒
                val progress = StudyStats.todayProgress(plans, records, today)
                val target = progress.sumOf { it.targetMinutes }
                val actual = StudyStats.totalMinutes(records)
                if (target <= 0) return                    // 今天压根没有计划，不催
                if (actual >= target) return               // 已经达标了，不催
                StudyReminder.post(
                    context, id,
                    "今日学习目标",
                    "再学 ${StudyStats.formatMinutes(target - actual)} 就达标啦"
                )
            }
            StudyRemindType.PLAN_END -> {
                val plan = repo.planOnce(r.planId) ?: return
                if (plan.paused == 1) return
                StudyReminder.post(
                    context, id,
                    "${plan.name}",
                    "计划到 ${DateUtils.display(plan.endDate)} 结束"
                )
            }
            else -> {
                StudyReminder.post(
                    context, id,
                    "学习时间到了",
                    "今天想从哪儿开始？"
                )
            }
        }

        // ⚠️ **响完必须再排下一次**。这张表里存的是「下一次触发时刻」，
        // 每次 sync 只排一个一次性闹钟；不在这里重排的话，每日提醒**只会响一次**，
        // 之后就永远安静了 —— 而用户那边的开关还亮着，看起来一切正常。
        // 重排后 `nextTrigger` 算出来的是明天同一时刻（今天那个点已经过去了）。
    }
}

/**
 * 提醒开关变化时立刻重排。
 *
 * 单独一个类而不是让每个 ViewModel 自己调 `sync`：**保证只有这一个入口**，
 * 免得以后有人加了新设置忘了重排，表现成「改了设置但提醒还是按老的响」。
 */
suspend fun syncStudyReminders(context: Context, app: HealthDiaryApp) {
    runCatching {
        val enabled = app.container.study.enabledReminders()
        val plans = app.container.study.allPlansOnce()
        StudyReminder.sync(context, enabled, plans)
    }
}
