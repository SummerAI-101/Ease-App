package com.healthdiary.app.ui.notify

import com.healthdiary.app.util.AppCopy
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Telephony
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.healthdiary.app.HealthDiaryApp
import com.healthdiary.app.MainActivity
import com.healthdiary.app.R
import com.healthdiary.app.data.payments.*
import com.healthdiary.app.data.activity.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel

class PaymentNotificationListener : NotificationListenerService() {
    private val work = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val queue = Channel<Any>(Channel.UNLIMITED)
    companion object {
        @Volatile private var connected = java.lang.ref.WeakReference<PaymentNotificationListener>(null)
        fun refreshDailyActivity(context: Context) {
            val listener = connected.get()
            if (listener != null) listener.readActiveDailyActivity()
            else if (PaymentCaptureNotifications.accessGranted(context))
                requestRebind(ComponentName(context, PaymentNotificationListener::class.java))
        }
    }
    override fun onCreate() {
        super.onCreate()
        work.launch {
            for (input in queue) {
                val app = application as? HealthDiaryApp ?: continue
                if (!app.packageTrusted) continue
                if (input is DailyActivityNotificationEvent) {
                    val config = app.container.dailyActivityCapture
                    val snapshot = config.state.value
                    try { app.container.dailyActivityRecorder.capture(input) }
                    catch (e: CancellationException) { throw e }
                    catch (_: Exception) {
                        if (config.state.value == snapshot && snapshot.enabled)
                            config.report(snapshot.owner, "步数和活动消耗未能更新，请稍后重试或手动记录。")
                    }
                    continue
                }
                if (input !is PaymentNotificationEvent) continue
                val owner = app.container.paymentCapture.state.value.owner
                try {
                    val result = app.container.paymentLedger.capture(input) ?: continue
                    PaymentCaptureNotifications.show(this@PaymentNotificationListener, result, owner)
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) {
                    if (app.container.paymentCapture.state.value.let { it.enabled && it.owner == owner }) {
                        (input.bankSms ?: PaymentNotificationParser.parse(input.packageName, input.title, input.texts))?.let {
                            app.container.paymentCapture.reportFailure(owner, it)
                        }
                    }
                }
            }
        }
    }
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        readPaymentNotification(sbn)?.let { queue.trySend(it) }
        val app = application as? HealthDiaryApp
        if (app?.packageTrusted == true && app.container.paymentCapture.state.value.let { it.enabled && it.bankSms }) {
            readBankSms(sbn)?.let { queue.trySend(it) }
        }
        readDailyActivityNotification(sbn)?.let { queue.trySend(it) }
    }

    private fun readBankSms(sbn: StatusBarNotification): PaymentNotificationEvent? = runCatching {
        if (sbn.packageName != Telephony.Sms.getDefaultSmsPackage(this) ||
            sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return null
        val extras = sbn.notification.extras
        val message = Notification.MessagingStyle.Message.getMessagesFromBundleArray(
            extras.getParcelableArray(Notification.EXTRA_MESSAGES)).lastOrNull()
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val body = message?.text?.toString() ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: return null
        val payment = BankSmsParser.parse(title, body) ?: return null
        PaymentNotificationEvent(sbn.key, sbn.packageName, "", emptyList(), sbn.postTime,
            message?.timestamp ?: sbn.notification.`when`, bankSms = payment)
    }.getOrNull()
    override fun onListenerConnected() {
        super.onListenerConnected()
        connected = java.lang.ref.WeakReference(this)
        readActiveDailyActivity()
        runCatching { activeNotifications }.getOrNull().orEmpty().sortedBy { it.postTime }
            .forEach { readPaymentNotification(it)?.let { event -> queue.trySend(event) } }
    }
    private fun readActiveDailyActivity() {
        runCatching { activeNotifications }.getOrNull().orEmpty()
            .mapNotNull { readDailyActivityNotification(it, fromActive = true) }
            .sortedBy { it.postedAt }.forEach { queue.trySend(it) }
    }
    override fun onListenerDisconnected() {
        connected.clear()
        super.onListenerDisconnected()
        if (PaymentCaptureNotifications.accessGranted(this)) requestRebind(ComponentName(this, javaClass))
    }
    override fun onDestroy() { if (connected.get() === this) connected.clear(); queue.close(); work.cancel(); super.onDestroy() }
}

internal fun readDailyActivityNotification(sbn: StatusBarNotification, fromActive: Boolean = false): DailyActivityNotificationEvent? = runCatching {
    if (sbn.packageName != DailyActivityNotificationParser.PACKAGE || sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return null
    val extras = sbn.notification.extras
    val titles = listOfNotNull(extras.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
        extras.getCharSequence(Notification.EXTRA_TITLE_BIG)?.toString()).distinct()
    val texts = listOfNotNull(extras.getCharSequence(Notification.EXTRA_TEXT)?.toString(),
        extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()) +
        extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES).orEmpty().map { it.toString() }
    val snapshots = titles.mapNotNull { title ->
        DailyActivityNotificationParser.parse(sbn.packageName, title, texts + titles.filterNot { it == title })
    }.distinct()
    val steps = snapshots.map { it.steps }.distinct().singleOrNull() ?: return null
    val calories = snapshots.mapNotNull { it.kcal }.distinct()
    if (calories.size > 1) return null
    val parsed = DailyActivitySnapshot(steps, calories.singleOrNull())
    DailyActivityNotificationEvent(parsed, sbn.postTime, fromActive)
}.getOrNull()

internal fun readPaymentNotification(sbn: StatusBarNotification): PaymentNotificationEvent? = runCatching {
    if (PaymentSource.fromPackage(sbn.packageName) == null || sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return null
    val notification = sbn.notification
    val extras = notification.extras
    val titles = listOf(Notification.EXTRA_TITLE, Notification.EXTRA_TITLE_BIG, Notification.EXTRA_CONVERSATION_TITLE)
        .mapNotNull { extras.getCharSequence(it)?.toString()?.trim()?.takeIf(String::isNotEmpty) }.distinct().ifEmpty { listOf("") }
    val latest = runCatching { Notification.MessagingStyle.Message.getMessagesFromBundleArray(
        extras.getParcelableArray(Notification.EXTRA_MESSAGES)).lastOrNull()?.text?.toString() }.getOrNull()
    val texts = (listOfNotNull(latest, extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString(),
        extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()) +
        extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES).orEmpty().map { it.toString() })
        .map { it.trim() }.filter { it.isNotEmpty() }.distinct().ifEmpty {
            listOfNotNull(extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString(),
                extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT)?.toString())
        }
    val title = titles.firstOrNull { PaymentNotificationParser.parseReceipt(sbn.packageName, it, texts) != null } ?: return null
    PaymentNotificationEvent(sbn.key, sbn.packageName, title, texts, sbn.postTime, notification.`when`)
}.getOrNull()

internal object PaymentCaptureNotifications {
    // The old channel was permanently created at DEFAULT importance; Android cannot raise it in place.
    internal const val CHANNEL = "payment_capture_v2"
    fun accessGranted(context: Context): Boolean = NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
    fun prepare(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "自动记账", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "记账提醒"
        })
        // Remove obsolete refund prompts without altering the ledger or existing payment reminders.
        manager.activeNotifications.filter { it.tag == "auto-payment" &&
            it.notification.extras.getCharSequence(Notification.EXTRA_TITLE)?.startsWith("退款") == true
        }.forEach { manager.cancel(it.tag, it.id) }
    }
    fun remindersEnabled(context: Context): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled() &&
        context.getSystemService(NotificationManager::class.java).getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    fun bannerEnabled(context: Context): Boolean = remindersEnabled(context) &&
        (context.getSystemService(NotificationManager::class.java).getNotificationChannel(CHANNEL)?.importance
            ?: NotificationManager.IMPORTANCE_HIGH) >= NotificationManager.IMPORTANCE_HIGH
    fun settingsIntent(context: Context) = Intent(android.provider.Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
        .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
        .putExtra(android.provider.Settings.EXTRA_CHANNEL_ID, CHANNEL)

    fun show(context: Context, result: PaymentCaptureResult, owner: String) {
        if (result.event.kind == "refund") {
            result.event.expenseUid?.let { NotificationManagerCompat.from(context).cancel("auto-payment", it.hashCode()) }
            return
        }
        if (result.event.kind != "payment" && result.event.kind != "income") return
        prepare(context)
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return
        val manager = context.getSystemService(NotificationManager::class.java)
        val event = result.event
        val isIncome = event.kind == "income"
        val source = PaymentSource.entries.first { it.code == event.source }
        val money = java.math.BigDecimal.valueOf(event.amountCents, 2).toPlainString()
        val title = if (isIncome) "收入 +¥$money" else "支出 ¥$money"
        val text = "帮你记好啦 · ${source.label}"
        val data = Uri.Builder().scheme("ease").authority("payment").appendQueryParameter("event", event.uid)
            .appendQueryParameter("owner", owner).build()
        val intent = Intent(context, MainActivity::class.java).setData(data)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val open = PendingIntent.getActivity(context, event.uid.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, CHANNEL).easeIcons()
            .setContentTitle(AppCopy.notice(title))
            .setContentText(AppCopy.notice(text)).setStyle(NotificationCompat.BigTextStyle().bigText(AppCopy.notice(text))).setContentIntent(open)
            .setPriority(NotificationCompat.PRIORITY_HIGH).setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setDefaults(NotificationCompat.DEFAULT_SOUND).setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(NotificationCompat.Builder(context, CHANNEL).easeIcons()
                .setContentTitle(AppCopy.notice("有一笔账帮你记好了")).build()).setAutoCancel(true).build()
        runCatching { manager.notify("auto-payment", event.uid.hashCode(), notification) }
    }
}
