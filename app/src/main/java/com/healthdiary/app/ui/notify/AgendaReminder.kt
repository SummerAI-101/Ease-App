package com.healthdiary.app.ui.notify

import com.healthdiary.app.util.AppCopy
import android.app.AlarmManager
import android.app.Notification
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.healthdiary.app.HealthDiaryApp
import com.healthdiary.app.MainActivity
import com.healthdiary.app.R
import com.healthdiary.app.data.agendaFlow
import com.healthdiary.app.data.entity.AgendaReminderEntity
import com.healthdiary.app.ui.agenda.setAgendaChecked
import com.healthdiary.app.util.AgendaEntry
import com.healthdiary.app.util.AgendaKind
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.TodayExercisePlan
import com.healthdiary.app.util.TodayPlanEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * **逐条**行程提醒。一条行程一个通知，各自定时。
 *
 * ## ⚠️ 为什么从 WorkManager 换成了 AlarmManager
 *
 * 上一版是「每天一条汇总通知」，用 WorkManager —— 当时的判断是
 * 「一个习惯提醒差十几分钟无所谓，不值得为 `SCHEDULE_EXACT_ALARM` 多要一个权限」。
 *
 * **那个判断在「提前 5 分钟提醒」面前不成立。** 晚了 12 分钟，提醒就落在事项**之后**，
 * 那不是不准，是没用。所以改用 `AlarmManager`。
 *
 * 拿得到 `SCHEDULE_EXACT_ALARM` 就 `setExactAndAllowWhileIdle`；
 * 拿不到降级成 `setAndAllowWhileIdle`（**不崩，但可能偏几分钟**）——
 * 设置页有对应说明和去系统设置的入口。
 *
 * ## 每条一个 requestCode
 *
 * `PendingIntent` 的 requestCode 用 `key.hashCode()`。**同 key 覆盖，不同 key 共存** ——
 * 这正是「各自独立、互不覆盖」的实现。用唯一 WorkManager 名那套做不到，
 * 一个名字只能有一个任务。
 *
 * ## 只排「今天 + 明天」
 *
 * 自动项的提醒是**天天生效**的（绑 `refKey` 不绑日期），所以不能一次性给未来 30 天
 * 排满 —— 那是几百个 alarm，而且用户一改计划全要重排。
 * 每次 [sync] 重算这个滚动窗口，App 启动 / 行程变化 / 改设置时各调一次。
 *
 * ## 通知长什么样（2026-10-05 改版）
 *
 * 调度一个字没动，**只换了通知的外观**：
 *
 * - 标题 = 行程名（主角），正文 = 时间 + 该条的备注（次要），
 *   提前提醒时正文最前面加一句「N 分钟后开始」；
 * - subText =「今天还剩 N 件」（[NotificationCompat.Builder.setSubText]，收在头部右侧）；
 * - 正文里**不列别的行程** —— 那是上一版「汇总通知」的做法，已经否掉了；
 * - 两个按钮：「完成」直接把这条标记为已完成（不打开 App）、「10 分钟后再提醒」。
 *
 * ⚠️ 「今天还剩 N 件」和「这一条做完了没有」**只能到点现查**，不能在排期时算好塞进
 * intent：排期发生在几小时甚至一天之前，那时算出来的数到响的时候早就不对了。
 * 所以 [ReminderReceiver] 是**唯一一个会去查库的通知入口**（用 `goAsync()` 撑住
 * 广播的生命周期）。上一版注释里写的「内容全从 intent 里来，不去查库」到此为止。
 */
object AgendaReminder {

    private const val CHANNEL_ID = "agenda_item"

    const val EXTRA_KEY = "reminder_key"
    const val EXTRA_TITLE = "reminder_title"
    const val EXTRA_TIME = "reminder_time"
    const val EXTRA_DATE = "reminder_date"
    /** 该条行程的备注（运动项形如「减脂计划 · 30 分钟」）。正文的次要部分 */
    const val EXTRA_NOTE = "reminder_note"
    /** [com.healthdiary.app.util.AgendaKind] 的 id。只用来决定强调色（运动绿 / 其它蓝） */
    const val EXTRA_KIND = "reminder_kind"
    /** 提前量（分钟）。> 0 时正文前面加「N 分钟后开始」 */
    const val EXTRA_OFFSET = "reminder_offset"

    /** 点通知本体：回首页的「今日计划」。**不是行程页** —— 那里是编辑用的 */
    private const val HOME_URI = "ease://home"

    /** 滚动窗口：今天 + 明天 */
    private const val WINDOW_DAYS = 2

    /** 通知 id：**和 requestCode 同源**，都是 key 的哈希，撤的时候才对得上 */
    fun notificationId(key: String): Int = key.hashCode()

    // Clear summaries that can still be present after an update.
    private fun legacySummaryId(date: String): Int = notificationId("summary:$date")

    fun ensureChannel(context: Context): String = ReminderChannels.alert(context, CHANNEL_ID,
        context.getString(R.string.notif_channel_agenda), context.getString(R.string.notif_channel_agenda_desc))

    /**
     * 重算并重排整个窗口。**幂等**：先按 key 全撤，再按当前数据重排。
     *
     * 不做增量 diff —— 窗口里最多几十条，全撤重排比维护「哪条变了」简单得多，
     * 也不会漏。
     */
    @Synchronized
    fun sync(context: Context, reminders: List<AgendaReminderEntity>, entries: List<Item>) {
        ensureChannel(context)
        val am = context.getSystemService(AlarmManager::class.java) ?: return

        // 已经排过的 key（存在 key 里，用来撤掉那些本次不该再排的）
        val wanted = mutableSetOf<AgendaAlarmIdentity>()
        val now = System.currentTimeMillis()

        // Older builds used one PendingIntent for both dates. Retire known legacy alarms.
        reminders.forEach { r ->
            val legacy = Intent(context, ReminderReceiver::class.java).apply {
                data = android.net.Uri.parse("ease://reminder/${r.key}")
            }
            PendingIntent.getBroadcast(context, r.key.hashCode(), legacy,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)?.let {
                am.cancel(it)
                it.cancel()
            }
        }

        reminders.forEach { r ->
            entries.filter { it.reminderKey == r.key }.forEach { e ->
                val at = e.triggerAt(r.offsetMin) ?: return@forEach
                if (at <= now) return@forEach          // 已经过了，排也没用
                val rc = r.key.hashCode()
                wanted += AgendaAlarmIdentity(r.key, e.date)
                val pi = pending(context, rc, e, r.offsetMin)
                ReminderAlarm.schedule(am, at, pi)
            }
        }
        // combine emits only after each Room query has returned its first result.
        // An empty result is valid (all entries were deleted or are now in the past).
        scheduledKeys(context).filter { it !in wanted }.forEach {
            am.cancel(pending(context, it.key.hashCode(), it.key, "", "", it.date))
        }
        remember(context, wanted)
        val next = java.time.LocalDate.now().plusDays(1).atTime(4, 0)
            .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, refreshPending(context))
    }

    /** 有没有精确闹钟权限。拿不到就是降级模式（可能偏几分钟） */
    fun hasExactPermission(context: Context): Boolean = ReminderAlarm.hasExactPermission(context)

    /** 总开关关掉时调用：撤掉全部 alarm，并清空账本 */
    @Synchronized
    fun cancelAll(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        am.cancel(refreshPending(context))
        scheduledKeys(context).forEach {
            am.cancel(pending(context, it.key.hashCode(), it.key, "", "", it.date))
        }
        remember(context, emptySet())
        // 「10 分钟后再提醒」排的那批是另一本账，也要一起撤 ——
        // 漏掉的话，关掉总开关之后它照样会在 10 分钟内响一次
        snoozeKeys(context).forEach { am.cancel(snoozePending(context, it, "")) }
        rememberSnoozes(context, emptySet())
        // 通知本身也撤掉：开关关了还留着满屏通知说不过去。
        //
        // ⚠️ 这里**逐条撤**而不是 `cancelAll()`：后者撤的是「本 App 发过的所有通知」，
        // 今天只有行程提醒一种所以看不出问题，哪天加了第二种（同步失败、导出完成…）
        // 就会连它一起误杀。账本里存的是「发过哪几条」，撤得干净且不会越界。
        val mgr = NotificationManagerCompat.from(context)
        val days = HashSet<String>()
        posted(context).forEach { line ->
            val i = line.indexOf(SEP)
            if (i <= 0) return@forEach
            days += line.substring(0, i)
            runCatching { mgr.cancel(notificationId(line.substring(i + 1))) }
        }
        days.forEach { runCatching { mgr.cancel(legacySummaryId(it)) } }
        rememberPosted(context, emptySet())
    }

    fun cancelItem(context: Context, key: String, date: String) {
        dismissItem(context, key, date)
        cancelSnooze(context, key)
    }

    fun dismissItem(context: Context, key: String, date: String) {
        val mgr = NotificationManagerCompat.from(context)
        mgr.cancel(notificationId(key))
        mgr.cancel(legacySummaryId(date))
        unmarkPosted(context, date, key)
    }

    /** 撤掉一整天的提醒和延后提醒。 */
    fun cancelDay(context: Context, date: String, keys: List<String>) {
        val mgr = NotificationManagerCompat.from(context)
        keys.forEach { runCatching { mgr.cancel(notificationId(it)) } }
        keys.forEach { cancelSnooze(context, it) }
        keys.forEach { unmarkPosted(context, date, it) }
        runCatching { mgr.cancel(legacySummaryId(date)) }
    }

    private fun refreshPending(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context, 6972, Intent(context, BootReceiver::class.java).setAction(BootReceiver.ACTION_REFRESH_AGENDA),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun pending(context: Context, requestCode: Int, item: Item, offsetMin: Int): PendingIntent {
        val key = item.reminderKey
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            // data 必须唯一：PendingIntent 的「相同」判定包含 data，
            // 只靠 requestCode 的话 extras 会互相覆盖
            data = android.net.Uri.Builder().scheme("ease").authority("reminder")
                .appendPath(item.date).appendPath(key).build()
            putExtra(EXTRA_KEY, key)
            putExtra(EXTRA_TITLE, item.title)
            putExtra(EXTRA_TIME, item.timeHhmm)
            putExtra(EXTRA_DATE, item.date)
            putExtra(EXTRA_NOTE, item.note)
            putExtra(EXTRA_KIND, item.kind)
            putExtra(EXTRA_OFFSET, offsetMin)
        }
        return PendingIntent.getBroadcast(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /**
     * 兼容旧签名：撤销时只需要一个「空的」PendingIntent 去对上原来那个。
     * extras 不参与「相同」判定；data 中的 key 与 date 必须原样带上。
     */
    private fun pending(context: Context, requestCode: Int, key: String, title: String, time: String,
                        date: String = ""): PendingIntent =
        pending(context, requestCode, Item(key, date, time, title, "", ""), 0)

    // ------------------------------------------------------------------
    // 「10 分钟后再提醒」：一本单独的账
    // ------------------------------------------------------------------

    /**
     * 为什么单独一本账、而不是复用原来那个 requestCode：
     *
     * 复用的话，[sync] 下一次跑（用户随手改个行程时间就会跑）会算出
     * 「这条的触发时刻已经过去了」→ 把它当过期项撤掉 —— **用户点的「再提醒」就没了**。
     * 用一个独立的 requestCode + data 就绕开了这套账，代价是要自己记着撤。
     */
    private const val SNOOZE_SALT = 0x5A07
    private const val SNOOZE_MINUTES = 10

    private fun snoozeRequestCode(key: String): Int = key.hashCode() xor SNOOZE_SALT

    private fun snoozePending(context: Context, key: String, date: String): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            data = android.net.Uri.parse("ease://reminder-snooze/$key")
            putExtra(EXTRA_KEY, key)
            // 日期要带上：推迟的这 10 分钟**可能跨过零点**（23:55 的提醒推到次日 00:05）。
            // 不带的话，到点会去查「新的今天」——自建项那天根本不存在，通知就没了
            putExtra(EXTRA_DATE, date)
            putExtra("ease.snooze.version", System.currentTimeMillis().toString())
        }
        return PendingIntent.getBroadcast(
            context, snoozeRequestCode(key), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** 排一次「10 分钟后再提醒」。**只搬时间，内容到点照样现查** */
    internal fun snooze(context: Context, key: String, date: String) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val at = System.currentTimeMillis() + SNOOZE_MINUTES * 60_000L
        val pi = snoozePending(context, key, date)
        ReminderAlarm.schedule(am, at, pi)
        // 账本里存的还是**原来那串 key**（不是 requestCode）：撤的时候要按 key 反推
        rememberSnoozes(context, snoozeKeys(context) + key)
    }

    private fun cancelSnooze(context: Context, key: String) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        // PendingIntent 的「相同」判定只看 action / data / class 这类**过滤器**字段，
        // extras 不参与 —— 所以这里随便传个日期也能对上原物
        am.cancel(snoozePending(context, key, ""))
        rememberSnoozes(context, snoozeKeys(context) - key)
    }

    // 已排 key 的持久化。用 SharedPreferences 而不是数据库 ——
    // 这是「调度器的内部账本」，不是用户数据，改库会让它和 alarm 状态不一致
    private const val PREF = "agenda_reminder_sched"

    private fun remember(context: Context, keys: Set<AgendaAlarmIdentity>) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .remove("keys")
            .putStringSet("occurrences", keys.map { it.stored }.toSet()).apply()
    }

    private fun scheduledKeys(context: Context): List<AgendaAlarmIdentity> =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getStringSet("occurrences", emptySet()).orEmpty().mapNotNull { AgendaAlarmIdentity.parse(it) }

    private fun rememberSnoozes(context: Context, keys: Set<String>) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putStringSet("snooze_keys", keys).apply()
    }

    private fun snoozeKeys(context: Context): Set<String> =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getStringSet("snooze_keys", emptySet())!!.toSet()

    // ---- 发出去的通知也记一本账 ----
    //
    // 为什么需要：撤一条通知要知道它的 id，而 id 是 key 的哈希 —— 光看通知栏是反推不出来的。
    // 存成「日期 <SEP> key」而不是两条平行的集合，是因为「哪些天有通知」要用来撤组摘要。
    private const val SEP = "\u0001"

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    private fun posted(context: Context): Set<String> = prefs(context).getStringSet("posted", emptySet())!!

    private fun rememberPosted(context: Context, keys: Set<String>) {
        prefs(context).edit().putStringSet("posted", keys).apply()
    }

    internal fun markPosted(context: Context, date: String, key: String) {
        rememberPosted(context, posted(context) + "$date$SEP$key")
    }

    private fun unmarkPosted(context: Context, date: String, key: String) {
        rememberPosted(context, posted(context) - "$date$SEP$key")
    }

    /**
     * 调度用的最小条目。**不从 `AgendaEntry` 直接取** ——
     * 那个类在 `util` 包里，而且带一堆 UI 才关心的字段；
     * 这里只要「什么时候、提醒什么」。
     */
    data class Item(
        val reminderKey: String,
        val date: String,
        val timeHhmm: String,
        val title: String,
        /** 该条的备注，正文的次要部分（运动项是「计划名 · N 分钟」） */
        val note: String = "",
        /** [AgendaKind] 的 id，只用来选强调色 */
        val kind: String = ""
    ) {
        /**
         * 触发时刻 = 当天该时间 − 提前量。时间格式不合法就返回 null（不排，而不是排错）。
         *
         * ⚠️ 用逐字段解析而不是 `substringBefore/After`：`timeHhmm` 可能是个坏值
         * （旧备份里存进来的），`substringBefore(":")` 对 `"1970"` 这种串会给出
         * 一个看起来合法的数字。`AgendaPlan.minutesOf` 那套校验才是权威。
         */
        fun triggerAt(offsetMin: Int): Long? {
            val s = timeHhmm.trim()
            if (s.length != 5 || s[2] != ':') return null
            val h = s.substring(0, 2).toIntOrNull() ?: return null
            val m = s.substring(3, 5).toIntOrNull() ?: return null
            if (h !in 0..23 || m !in 0..59) return null
            return runCatching {
                java.time.LocalDate.parse(date).atTime(h, m)
                    .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() - offsetMin * 60_000L
            }.getOrNull()
        }
    }

    /** 算这次要排的窗口：[今天, 今天+1] */
    fun windowDates(today: String): List<String> {
        val p = today.split("-").mapNotNull { it.toIntOrNull() }
        if (p.size != 3) return listOf(today)
        val c = Calendar.getInstance().apply { set(p[0], p[1] - 1, p[2]) }
        return (0 until WINDOW_DAYS).map {
            val d = (c.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, it) }
            "%04d-%02d-%02d".format(
                d.get(Calendar.YEAR), d.get(Calendar.MONTH) + 1, d.get(Calendar.DAY_OF_MONTH)
            )
        }
    }

    // ------------------------------------------------------------------
    // 通知的构建（放在 object 里，因为 App 内那条「完成就撤」的路也要用）
    // ------------------------------------------------------------------

    /**
     * 一条行程通知。
     *
     * [remaining] 是**到点那一刻**今天还没做的件数（含这一条）。
     */
    internal fun item(
        context: Context,
        key: String,
        date: String,
        title: String,
        timeHhmm: String,
        note: String,
        kind: String,
        offsetMin: Int,
        remaining: Int,
        /** 「完成」这一下能不能不打开 App 就做完。体重项**不能** —— 见 [AgendaActionReceiver] */
        canComplete: Boolean
    ): Notification {
        val body = bodyOf(context, timeHhmm, note, offsetMin)
        val channel = ensureChannel(context)
        val builder = NotificationCompat.Builder(context, channel)
            .easeIcons()
            .setContentTitle(AppCopy.notice(title))
            .setContentText(AppCopy.notice(body))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(NotificationCompat.Builder(context, channel).easeIcons()
                .setContentTitle(AppCopy.notice(context.getString(R.string.notif_channel_agenda))).build())
            // subText 才是头部右侧那行小字。用 setSubText 而不是往正文里塞 ——
            // 塞进正文的话，正文一变长它就跟着挤没了
            .setSubText(AppCopy.notice(context.getString(R.string.notif_agenda_left, remaining)))
            .setStyle(NotificationCompat.BigTextStyle().bigText(AppCopy.notice(body)))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openApp(context, key, date))
            .setAutoCancel(true)

        if (canComplete) {
            builder.addAction(
                0,
                context.getString(R.string.notif_action_done),
                action(context, key, date, AgendaActionReceiver.ACTION_DONE)
            )
        }
        builder.addAction(
            0,
            context.getString(R.string.notif_action_snooze),
            action(context, key, date, AgendaActionReceiver.ACTION_SNOOZE)
        )
        return builder.build()
    }

    /**
     * 正文 = 「[N 分钟后开始 · ]HH:mm · 备注」。
     *
     * 每一段都**只在真有内容时**才出现：没有提前量就不写那句，
     * 没有备注（自建项可以不填）就不留一个孤零零的「 · 」。
     */
    private fun bodyOf(context: Context, timeHhmm: String, note: String, offsetMin: Int): String {
        val parts = ArrayList<String>(3)
        if (offsetMin > 0) parts += context.getString(R.string.notif_agenda_start_in, offsetMin)
        else if (offsetMin == 0 && note.isBlank()) parts += AppCopy.notice("到时间啦")
        timeHhmm.trim().takeIf { it.isNotEmpty() }?.let { parts += it }
        note.trim().takeIf { it.isNotEmpty() }?.let { parts += it }
        return parts.joinToString(" · ")
    }

    /** 点通知本体：冷启动打开 App，落到首页的「今日计划」 */
    internal fun reminderEvent(key: String, date: String) =
        com.healthdiary.app.data.ReminderEvent("agenda", key, date, 0)

    private fun openApp(context: Context, key: String, date: String): PendingIntent {
        val open = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            // ⚠️ 必须是**合法 URI**（带 scheme）。写成 "home" 的话 scheme 会被解析成
            // "home"、整串落进 ssp，`data.host` 取不出东西
            data = android.net.Uri.parse(HOME_URI)
            if (key.isNotEmpty()) {
                ReminderIntents.attach(this, reminderEvent(key, date), notificationId(key))
                putExtra(EXTRA_DATE, date)
                putExtra(EXTRA_KEY, key)
            }
        }
        // requestCode 按条区分：同一个 App 的多条通知各有各的 intent，
        // 共用一个 requestCode 的话后建的会把先建的覆盖掉（extras 不同也算「相同」）
        return PendingIntent.getActivity(
            context, if (key.isEmpty()) 0 else notificationId(key), open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** 操作按钮。**必须走广播**：点按钮不该把 App 拉到前台 */
    private fun action(context: Context, key: String, date: String, action: String): PendingIntent {
        val intent = Intent(context, AgendaActionReceiver::class.java).apply {
            this.action = action
            data = android.net.Uri.parse("ease://reminder-action/$action/$key")
            putExtra(EXTRA_KEY, key)
            // ⚠️ 日期必须**跟着按钮走**，不能在按下时才取 `DateUtils.today()`：
            // 自动项的提醒会排到明天，一条提醒在通知栏过夜也是常事，
            // 那时「今天」已经不是这条通知指的那天了 —— 一按「完成」就勾错了日子
            putExtra(EXTRA_DATE, date)
        }
        // 同一个 key 的「完成」和「再提醒」是两个不同的按钮 → requestCode 要把 action 拌进去
        return PendingIntent.getBroadcast(
            context, key.hashCode() xor action.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

/**
 * 到点：查一下今天的行程，然后发通知。
 *
 * ## 为什么要查库（上一版刻意不查）
 *
 * 上一版的注释写着「只做这一件事 —— 内容全从 intent 里来，不去查库」，
 * 那是对的：**当时的通知不需要知道任何当下的事实**。
 * 现在需要两件：这一条是不是已经被勾掉了（勾掉就不发）、今天还剩几件（写进 subText）。
 * 这两件事都**只能到点现算** —— 排期在几小时之前，那时候算出来的数没有意义。
 *
 * ## goAsync
 *
 * `onReceive` 回来之后进程随时可能被回收，Room 查询是挂起的，必须用
 * `goAsync()` 把广播的生命周期撑到协程跑完。它给的额度是 10 秒 —— 一次本地查询
 * 加一次 `notify()` 绰绰有余。
 */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val key = intent.getStringExtra(AgendaReminder.EXTRA_KEY).orEmpty()
        if (key.isBlank()) return
        val app = context.applicationContext as? HealthDiaryApp ?: return
        if (!app.packageTrusted) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                post(context, app, intent, key)
            } catch (e: Exception) {
                android.util.Log.w("EaseReminder", "Could not deliver agenda reminder", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun post(context: Context, app: HealthDiaryApp, intent: Intent, key: String) {
        val container = app.container
        if (container.localReadOnly.first()) return
        if (!container.settingsStore.reminderEnabled.first()) return
        if (container.repository.agendaReminderDao.find(key) == null) return
        val date = intent.getStringExtra(AgendaReminder.EXTRA_DATE)
            ?.takeIf { it.isNotBlank() } ?: DateUtils.today()

        // 和首页那张卡、行程页**同一份**数据（同一个 agendaFlow）——
        // 各查各的话，「通知说还剩 2 件、首页说还剩 3 件」是迟早的事
        val entries = agendaFlow(container.repository, container.settingsStore, flowOf(date)).first()
        val entry = entries.firstOrNull { it.notificationKey() == key } ?: return

        // 需求：已完成时到点不发通知。用户可能早就自己勾掉了
        if (entry.done) return

        val occurrence = AgendaReminder.reminderEvent(key, date)
        val snoozeVersion = intent.getStringExtra("ease.snooze.version")
        val delivery = if (snoozeVersion == null) occurrence else occurrence.copy(version = "$date:snooze:$snoozeVersion")
        val previous = container.settingsStore.reminderStatus(delivery).first()
        if (previous?.posted == true || previous?.read == true) return
        val remaining = entries.count { !it.done }
        val mgr = NotificationManagerCompat.from(context)

        val n = AgendaReminder.item(
            context = context,
            key = key,
            date = date,
            title = entry.title,
            timeHhmm = entry.timeHhmm,
            note = entry.note,
            kind = entry.kind.id,
            offsetMin = intent.getIntExtra(AgendaReminder.EXTRA_OFFSET, 0),
            remaining = remaining,
            canComplete = entry.canCompleteFromNotification()
        )
        if (!mgr.areNotificationsEnabled()) return
        try { mgr.notify(AgendaReminder.notificationId(key), n) } catch (_: SecurityException) { return }
        container.settingsStore.updateReminder(delivery, posted = true)
        AgendaReminder.markPosted(context, date, key)
    }
}

/**
 * 通知按钮的处理：「完成」和「10 分钟后再提醒」。
 *
 * ⚠️ 两条都**不打开 App**。点「完成」然后把 App 拉到前台，等于逼用户看一眼他还是
 * 不想打开的那个界面；点「再提醒」同理。
 */
class AgendaActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val key = intent.getStringExtra(AgendaReminder.EXTRA_KEY).orEmpty()
        if (key.isBlank()) return
        val app = context.applicationContext as? HealthDiaryApp ?: return
        val date = intent.getStringExtra(AgendaReminder.EXTRA_DATE)
            ?.takeIf { it.isNotBlank() } ?: DateUtils.today()
        when (intent.action) {
            ACTION_SNOOZE -> {
                AgendaReminder.snooze(context, key, date)
                // 这一次的通知收掉：它代表的那次提醒已经「被推迟」了。
                // 10 分钟后会作为一条新通知重新出现
                AgendaReminder.dismissItem(context, key, date)
            }

            ACTION_DONE -> {
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        complete(context, app, key, date)
                    } catch (e: Exception) {
                        // 同上：广播里不抛
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    private suspend fun complete(context: Context, app: HealthDiaryApp, key: String, date: String) {
        val container = app.container
        val repo = container.repository
        val entries = agendaFlow(repo, container.settingsStore, flowOf(date)).first()
        val entry = entries.firstOrNull { it.notificationKey() == key } ?: return
        if (entry.done) return

        val weightKg = repo.currentMetrics.first().weightKg
        val dayPlan = dayPlanFor(repo, date, weightKg)
        // ⚠️ 走**全 App 唯一**的那份勾选实现（行程页和首页今日计划也是它）。
        // 这里另写一份「把 done 置 1」的话，运动项的消耗换算、打卡的双向语义
        // 就都丢了 —— 表现是「通知里点了完成，运动页还是没勾」
        setAgendaChecked(repo, date, dayPlan, weightKg, entry, checked = true)

        AgendaReminder.cancelItem(context, key, date)
    }

    /** 和 `AgendaViewModel.dayPlan` 同源：勾运动要拿它换算消耗 */
    private suspend fun dayPlanFor(
        repo: com.healthdiary.app.data.HealthRepository,
        date: String,
        weightKg: Float
    ): List<TodayPlanEntry> = combine(
        repo.exercisePlanDao.observePlans(),
        repo.exercisePlanDao.observeAllItems(),
        repo.exercisePlanDao.observeDoneForDate(date)
    ) { plans, items, done ->
        TodayExercisePlan.entries(plans, items, done, date, weightKg)
    }.first()

    companion object {
        const val ACTION_DONE = "com.healthdiary.app.AGENDA_DONE"
        const val ACTION_SNOOZE = "com.healthdiary.app.AGENDA_SNOOZE"
    }
}

/**
 * 一条行程在通知侧的稳定标识。
 *
 * **自建项按 id、自动项按 refKey** —— 和 `agenda_reminder` 表的 key 是同一套语义
 * （见 `AgendaReminderEntity`）。这两处一旦对不上，通知就撤不掉。
 */
internal fun AgendaEntry.notificationKey(): String =
    if (source == "custom") "c:$id" else "d:$refKey"

/**
 * 「完成」这个按钮能不能**不打开 App** 就把这条做完。
 *
 * ⚠️ 体重项**不能**：勾上「记录体重」需要一条真实的体重值，凭空造一个数字等于
 * 往趋势图里塞假数据（见 [setAgendaChecked] 的规则 3）。那一项只给「再提醒」。
 */
internal fun AgendaEntry.canCompleteFromNotification(): Boolean =
    if (isCustom) true else kind != AgendaKind.WEIGHT
