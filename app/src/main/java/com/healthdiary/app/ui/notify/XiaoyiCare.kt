package com.healthdiary.app.ui.notify

import com.healthdiary.app.util.AppCopy
import android.app.*
import android.content.*
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.room.withTransaction
import androidx.work.*
import com.healthdiary.app.HealthDiaryApp
import com.healthdiary.app.MainActivity
import com.healthdiary.app.util.isDailyActivity
import com.healthdiary.app.R
import com.healthdiary.app.data.AppDatabase
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.ai.CareOccasions
import com.healthdiary.app.data.ai.CareMealContext
import com.healthdiary.app.data.ai.CareMessageComposer
import com.healthdiary.app.data.ai.CareSignals
import com.healthdiary.app.data.ai.CareRecommendations
import com.healthdiary.app.data.ai.CareDeliveryPolicy
import com.healthdiary.app.data.ai.CareWeightContext
import com.healthdiary.app.data.fasting.planTimes
import com.healthdiary.app.data.mealplan.observeDailyDiet
import com.healthdiary.app.util.MealPlan
import com.healthdiary.app.util.MealSlot
import com.healthdiary.app.util.TrendPoint
import com.healthdiary.app.data.entity.ChatMessageEntity
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import java.time.ZonedDateTime
import java.time.LocalTime
import java.time.Instant
import java.time.LocalDate
import java.util.concurrent.TimeUnit

data class CareConfig(
    val enabled: Boolean,
    val email: String,
    val dailyCount: Int = CareDeliveryPolicy.UNLIMITED
) {
    val owner get() = com.healthdiary.app.data.accountStorageKey(email)
    val signature get() = "daily-v6:$enabled:$owner"
}

object XiaoyiCare {
    const val CHANNEL = "xiaoyi_care"
    private val lock = kotlinx.coroutines.sync.Mutex()

    suspend fun sync(context: Context, config: CareConfig) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        for (slot in 0..1) {
            val old = PendingIntent.getBroadcast(
                context, 6940 + slot,
                Intent(context, XiaoyiCareReceiver::class.java).setAction("xiaoyi.care.$slot"),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            old?.let { alarms.cancel(it); it.cancel() }
        }
        ensureChannel(context)
        if (!config.enabled) {
            WorkManager.getInstance(context).cancelUniqueWork("xiaoyi-context-check")
            WorkManager.getInstance(context).cancelUniqueWork("xiaoyi-context-change")
            NotificationManagerCompat.from(context).cancel(6940)
            return
        }
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "xiaoyi-context-check",
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<XiaoyiCareWorker>(15, TimeUnit.MINUTES).build()
        )
        scheduleNext(context, config)
        changed(context)
    }

    /** Use the system alarm to deliver unified care and adaptive greetings while in background. */
    suspend fun scheduleNext(context: Context, config: CareConfig, at: ZonedDateTime = ZonedDateTime.now()) {
        if (!config.enabled) return
        val prefs = context.getSharedPreferences("xiaoyi_care_receipts", Context.MODE_PRIVATE)
        val seed = prefs.dailySeed()
        val day = at.toLocalDate()
        val owner = config.owner
        val app = (context.applicationContext as HealthDiaryApp).container
        val settings = app.settingsStore
        val birthday = settings.xiaoyiBirthday.first()
        val occasionToday = CareOccasions.greeting(day, birthday) != null
        val situation = buildSituation(app, prefs, owner, day, at, occasionToday)

        val nextGreeting = CareDeliveryPolicy.nextAt(
            seed = seed,
            owner = owner,
            at = at,
            lastDay = day.toString(),
            lastMillis = prefs.lastGreeting(owner),
            sentCount = prefs.greetingsOn(owner, day),
            dailyCount = CareDeliveryPolicy.UNLIMITED,
            situation = situation
        )
        val nextOccasion = when {
            at.hour < 22 && !prefs.occasionSent(owner, day) && occasionToday ->
                maxOf(day.atTime(7, 0).atZone(at.zone), at.plusMinutes(1)).takeIf { it.hour < 22 }
            CareOccasions.greeting(day.plusDays(1), birthday) != null ->
                day.plusDays(1).atTime(7, 0).atZone(at.zone)
            else -> null
        }

        // 生活提醒（饮食、运动、喝水、睡前）全部纳入主动关心，开启即自动随当天节奏生效
        val times = settings.planMealTimesOnce()
        val window = app.eatingWindow.read(config.email)
        val mealTimes = window.planTimes(times)
        fun candidate(topic: String, checkDay: LocalDate, time: ZonedDateTime, until: ZonedDateTime): ZonedDateTime? {
            if (prefs.getBoolean("context-$owner-$checkDay-$topic", false)) return null
            val next = maxOf(time, checkDay.atTime(7, 0).atZone(at.zone))
            return next.takeIf { it > at && it <= until && it.hour in 7..21 }
        }
        val nextPlanCheck = buildList {
            for (checkDay in listOf(day, day.plusDays(1))) {
                for (slot in MealSlot.entries.filter { it != MealSlot.BEDTIME }) {
                    val time = checkDay.atTime(LocalTime.parse(MealPlan.timeOf(mealTimes, slot))).atZone(at.zone)
                    val check = candidate("diet", checkDay, time.minusMinutes(15), time.plusMinutes(30))
                    if (check != null && (!window.enabled || (window.status(check).eating && window.status(time).eating))) {
                        add(check)
                    }
                }
                val exTime = checkDay.atTime(LocalTime.parse(MealPlan.timeOf(times, MealPlan.KEY_EXERCISE))).atZone(at.zone)
                candidate("exercise", checkDay, exTime, exTime.plusMinutes(45))?.let { add(it) }
            }
        }.minOrNull()

        val nextWaterCheck = run {
            val todayCheck = day.atTime(CareRecommendations.waterCheckTime).atZone(at.zone)
            if (todayCheck > at && !prefs.getBoolean("context-$owner-$day-water", false)) todayCheck
            else todayCheck.plusDays(1)
        }
        val nextEveningCheck = run {
            val todayEvening = day.atTime(21, 15).atZone(at.zone)
            if (todayEvening > at && !prefs.getBoolean("context-$owner-$day-evening", false)) todayEvening
            else todayEvening.plusDays(1)
        }

        val next = listOfNotNull(nextGreeting, nextOccasion, nextPlanCheck, nextWaterCheck, nextEveningCheck).min()
        if (!settings.xiaoyiCareEnabled.first() || CareConfig(true, settings.localOwner.first()).owner != config.owner) return
        val open = PendingIntent.getBroadcast(
            context, 6940,
            Intent(context, XiaoyiCareReceiver::class.java).setAction("xiaoyi.care.0"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        ReminderAlarm.schedule(context.getSystemService(AlarmManager::class.java), next.toInstant().toEpochMilli(), open)
    }

    fun ensureChannel(context: Context): String = ReminderChannels.alert(context, CHANNEL, "小易的关心")

    fun notificationsAllowed(context: Context): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled() &&
        context.getSystemService(NotificationManager::class.java).getNotificationChannel(ensureChannel(context))?.importance != NotificationManager.IMPORTANCE_NONE

    fun changed(context: Context) {
        WorkManager.getInstance(context).enqueueUniqueWork(
            "xiaoyi-context-change",
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<XiaoyiCareWorker>().setInitialDelay(10, TimeUnit.SECONDS).build()
        )
    }

    suspend fun foreground(context: Context) = evaluate(context)

    suspend fun evaluate(
        context: Context,
        at: ZonedDateTime = ZonedDateTime.now(),
        notificationGate: () -> Boolean = { notificationsAllowed(context) }
    ) = withContext(Dispatchers.IO) {
        lock.lock()
        try {
            val c = (context.applicationContext as HealthDiaryApp).container
            val now = at.toInstant().toEpochMilli()
            val enabled = c.settingsStore.xiaoyiCareEnabled.first()
            val email = c.settingsStore.localOwner.first()
            val owner = CareConfig(enabled, email).owner
            val prefs = context.getSharedPreferences("xiaoyi_care_receipts", Context.MODE_PRIVATE)
            val date = at.toLocalDate()
            val day = date.toString()
            if (!enabled || at.hour !in 7..21) return@withContext

            // Retry a same-day notification independently of the message's daily receipt.
            if (notificationGate()) deliverPending(context, owner, at)

            val count = prefs.greetingsOn(owner, date)
            val birthday = c.settingsStore.xiaoyiBirthday.first()
            val occasion = if (prefs.occasionSent(owner, date)) null
            else CareOccasions.greeting(date, birthday)
            val recentUsers = c.repository.chatMessageDao.recentUsers(now - 7_200_000L, now)
            // 用户刚刚还在聊天（10 分钟内）就不打断
            if (occasion == null && recentUsers.any { now - it.createdAt in 0L..600_000L }) return@withContext

            val situation = buildSituation(c, prefs, owner, date, at, occasion != null)

            // 统一生活关心：饮食、运动、喝水、睡前、饮食波动与平台期鼓励均由总开关统一驱动
            val dietReady = occasion == null &&
                !prefs.getBoolean("context-$owner-$day-diet", false) &&
                recentUsers.none { now - it.createdAt <= 4_500_000L && CareSignals.mentionsMeal(it.text) }
            val exerciseReady = occasion == null && !prefs.getBoolean("context-$owner-$day-exercise", false)
            val times = if (dietReady || exerciseReady) c.settingsStore.planMealTimesOnce() else emptyMap()
            val window = if (dietReady) c.eatingWindow.read(email) else null
            val plan = if (dietReady) c.settingsStore.planToday(day) else null
            val todayFoods = c.repository.foodRecordDao.byRange(day, day)
            val meal = if (window != null && plan != null) {
                val recordedMeals = todayFoods.map { it.mealType }.toSet()
                CareRecommendations.mealDue(at, window, times, recordedMeals + plan.mealsDone)
            } else null

            val activity = if (exerciseReady && meal == null && CareRecommendations.exerciseDue(at, times, false)) {
                c.repository.exerciseDao.byRange(day, day)
            } else null
            val exercise = activity != null && CareRecommendations.exerciseDue(
                at, times,
                activity.any { if (it.isDailyActivity) it.steps >= 6_000 else it.minutes > 0f } ||
                    recentUsers.any { CareSignals.mentionsActivity(it.text) }
            )

            val water = if (occasion == null && meal == null && !exercise &&
                CareRecommendations.waterDue(at.toLocalTime()) &&
                !prefs.getBoolean("context-$owner-$day-water", false)
            ) waterMessage(c, date) else null

            val careStyle = c.settingsStore.xiaoyiCareStyle.first()
            val eveningDue = occasion == null && meal == null && !exercise && water == null &&
                at.hour == 21 && at.minute >= 10 &&
                !prefs.getBoolean("context-$owner-$day-evening", false)

            val streakMilestone = if (occasion == null && meal == null && !exercise && water == null && !eveningDue &&
                !prefs.getBoolean("context-$owner-$day-streak", false)
            ) {
                runCatching { c.repository.checkinDao.getByDate(day)?.streakDays }
                    .getOrNull()
                    ?.takeIf { it in setOf(3, 7, 14, 21, 30, 50, 100) }
            } else null

            // 按当天饮食摄入情况的轻量关心（吃多了/偏少时自然安慰，不催促不问责）
            val mealContextTopic = if (occasion == null && meal == null && !exercise && water == null &&
                !eveningDue && streakMilestone == null && todayFoods.isNotEmpty()
            ) {
                val energy = runCatching { c.energy.observe(day).first() }.getOrNull()
                val intake = todayFoods.sumOf { it.kcal.toDouble() }.toFloat()
                val target = energy?.targetIntake ?: 0f
                val mealKind = CareMealContext.kind(intake, target, todayFoods.map { it.mealType }.toSet(), at.hour)
                if (mealKind != null && !prefs.getBoolean("context-$owner-$day-$mealKind", false)) {
                    val extraKcal = if (mealKind == "extra" && target > 0f) (intake - target).toInt().coerceAtLeast(0).toString() else ""
                    CareTopic(mealKind, detail = extraKcal)
                } else null
            } else null

            // 体重平台期温和鼓励（最近 7 天体重平稳且未达目标时最多 48 小时一次）
            val plateauDue = if (occasion == null && meal == null && !exercise && water == null &&
                !eveningDue && streakMilestone == null && mealContextTopic == null &&
                now - prefs.getLong("last-topic-$owner-plateau", 0L) >= 172_800_000L
            ) {
                val profile = c.repository.profileDao.get()
                val targetW = profile?.targetWeightKg ?: 0f
                val weights = c.repository.bodyDao.getAllAsc()
                    .filter { it.weightKg > 0f }
                    .map { TrendPoint(it.date, it.weightKg) }
                CareWeightContext.hasPlateau(targetW, date, weights)
            } else false

            val signal = when {
                occasion != null -> CareTopic("occasion", occasion)
                meal != null || exercise -> {
                    val stage = CareRecommendations.stage(
                        c.repository.profileDao.get(),
                        c.repository.bodyDao.getAllAsc(),
                        at.toLocalDate()
                    )
                    if (meal != null) {
                        val dish = if (stage in setOf(CareRecommendations.Stage.PROGRESS, CareRecommendations.Stage.REVIEW)) {
                            c.observeDailyDiet(day).first().meals.firstOrNull { it.slot == meal }
                                ?.let { it.dishName ?: it.suggestion }
                        } else null
                        CareTopic("diet", CareRecommendations.diet(stage, meal, dish))
                    } else {
                        val familiar = c.repository.exerciseDao.byRange(at.toLocalDate().minusDays(7).toString(), day)
                            .filter { !it.isDailyActivity && it.minutes > 0f }
                            .sortedByDescending { it.date }.map { it.exerciseName }
                        CareTopic("exercise", CareRecommendations.exercise(stage, familiar))
                    }
                }
                water != null -> CareTopic("water", water)
                eveningDue -> CareTopic("evening")
                streakMilestone != null -> CareTopic("streak", detail = streakMilestone.toString())
                mealContextTopic != null -> mealContextTopic
                plateauDue -> CareTopic("plateau")
                CareDeliveryPolicy.allowed(
                    enabled = enabled,
                    at = at,
                    lastDay = day,
                    lastMillis = prefs.lastGreeting(owner),
                    dailyLimit = CareDeliveryPolicy.UNLIMITED,
                    sentCount = count,
                    situation = situation
                ) && CareDeliveryPolicy.dailyDue(
                    seed = prefs.dailySeed(),
                    owner = owner,
                    at = at,
                    sentCount = count,
                    dailyCount = CareDeliveryPolicy.UNLIMITED,
                    lastMillis = prefs.lastGreeting(owner),
                    situation = situation
                ) -> CareTopic("daily")
                else -> return@withContext
            }

            val key = if (signal.category == "daily") "context-$owner-$day-greeting-$count-daily"
            else "context-$owner-$day-${signal.category}"
            val name = c.settingsStore.xiaoyiName.first().ifBlank { c.settingsStore.nickname.first() }
            val history = runCatching { org.json.JSONArray(prefs.getString("recent-texts-$owner", "[]")) }.getOrElse { org.json.JSONArray() }
            val recent = (0 until history.length()).map { history.optString(it) }
            val wording = signal.text ?: CareMessageComposer.compose(signal.category, signal.detail, key, recent, at.hour, style = careStyle)
            val addressByName = name.isNotBlank() && (occasion != null || Math.floorMod(key.hashCode(), 4) == 0)
            val text = com.healthdiary.app.data.ai.XiaoyiText.reply(if (addressByName) "$name $wording" else wording)

            ensureChannel(context)
            if (!c.settingsStore.xiaoyiCareEnabled.first() ||
                CareConfig(true, c.settingsStore.localOwner.first()).owner != owner
            ) return@withContext

            c.queueXiaoyiCare(key, text, now)
            prefs.edit().putBoolean("context-$owner-$day-${signal.category}", true)
                .putLong("last-topic-$owner-${signal.category}", now)
                .apply {
                    if (signal.isGreeting) {
                        putInt("greetings-$owner-$day", count + 1)
                        putLong("last-greeting-at-$owner", now)
                    }
                }
                .putString("pending-key-$owner", key).putString("pending-day-$owner", day)
                .putString("recent-texts-$owner", org.json.JSONArray((recent + wording).takeLast(8)).toString()).commit()

            if (notificationGate()) deliverPending(context, owner, at)
            scheduleNext(context, CareConfig(true, c.settingsStore.localOwner.first()), at)
        } finally {
            lock.unlock()
        }
    }

    private suspend fun buildSituation(
        container: AppContainer,
        prefs: SharedPreferences,
        owner: String,
        day: LocalDate,
        at: ZonedDateTime,
        specialDay: Boolean
    ): CareDeliveryPolicy.DailySituation {
        val dayStr = day.toString()
        val dayStart = day.atStartOfDay(at.zone).toInstant().toEpochMilli()
        val now = at.toInstant().toEpochMilli()
        val foods = runCatching { container.repository.foodRecordDao.byRange(dayStr, dayStr).size }.getOrDefault(0)
        val exercises = runCatching { container.repository.exerciseDao.byRange(dayStr, dayStr).size }.getOrDefault(0)
        val waterMl = runCatching {
            container.repository.waterDao.observeTotalsByRange(dayStr, dayStr).first().firstOrNull()?.total ?: 0
        }.getOrDefault(0)
        val userChats = runCatching {
            container.repository.chatMessageDao.recentUsers(dayStart, now)
        }.getOrDefault(emptyList())
        val lastUserReplyAt = userChats.maxOfOrNull { it.createdAt } ?: 0L
        val lastGreetingAt = prefs.lastGreeting(owner)
        val sentToday = prefs.greetingsOn(owner, day)
        val unansweredStreak = if (sentToday == 0 || lastUserReplyAt >= lastGreetingAt) 0 else sentToday
        val signals = foods + exercises + (if (waterMl > 0) 1 else 0) + userChats.size.coerceAtMost(3)
        return CareDeliveryPolicy.DailySituation(
            activitySignals = signals,
            unansweredStreak = unansweredStreak,
            specialDay = specialDay
        )
    }

    private data class CareTopic(val category: String, val text: String? = null, val detail: String = "") {
        val isGreeting get() = category == "daily" || category == "occasion"
    }

    private fun SharedPreferences.dailySeed(): String = getString("daily-seed", null)
        ?: java.util.UUID.randomUUID().toString().also { edit().putString("daily-seed", it).apply() }

    private fun SharedPreferences.occasionSent(owner: String, day: LocalDate): Boolean =
        getBoolean("context-$owner-$day-occasion", false)

    private fun SharedPreferences.lastGreeting(owner: String): Long =
        maxOf(
            getLong("last-greeting-at-$owner", 0L),
            getLong("last-topic-$owner-daily", 0L),
            getLong("last-topic-$owner-occasion", 0L)
        )

    private fun SharedPreferences.greetingsOn(owner: String, day: LocalDate): Int =
        getInt("greetings-$owner-$day", -1).takeIf { it >= 0 }
            ?: listOf("daily", "occasion").count { getBoolean("context-$owner-$day-$it", false) }

    private suspend fun waterMessage(container: AppContainer, day: LocalDate): String? {
        val today = day.toString()
        val totals = container.repository.waterDao.observeTotalsByRange(day.minusDays(6).toString(), today).first()
        return CareRecommendations.water(
            totals.firstOrNull { it.date == today }?.total ?: 0,
            container.settingsStore.waterGoalMl.first(),
            totals.any { it.total > 0 }
        )
    }

    private suspend fun deliverPending(context: Context, owner: String, at: ZonedDateTime) {
        val c = (context.applicationContext as HealthDiaryApp).container
        val prefs = context.getSharedPreferences("xiaoyi_care_receipts", Context.MODE_PRIVATE)
        val date = at.toLocalDate()
        val day = date.toString()
        if (prefs.getString("pending-day-$owner", null) != day || !notificationsAllowed(context)) return
        val key = prefs.getString("pending-key-$owner", null) ?: return
        if (!c.settingsStore.xiaoyiCareEnabled.first() || CareConfig(true, c.settingsStore.localOwner.first()).owner != owner) return
        val topic = key.substringAfterLast('-')
        val message = c.repository.chatMessageDao.byUid(key)
        val expired = (topic == "diet" || topic == "exercise") && message != null &&
            at.toInstant().toEpochMilli() - message.createdAt !in 0L..5_400_000L
        val waterCaughtUp = topic == "water" && (
            !CareRecommendations.waterDue(at.toLocalTime()) || waterMessage(c, date) == null
        )
        if (message == null || expired || waterCaughtUp) {
            prefs.edit().remove("pending-key-$owner").remove("pending-day-$owner").apply()
            return
        }
        val open = PendingIntent.getActivity(
            context, 6940,
            Intent(context, MainActivity::class.java).setData(Uri.parse("ease://xiaoyi"))
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val visible = com.healthdiary.app.data.ai.XiaoyiText.reply(message.text)
        val channel = ensureChannel(context)
        val notification = NotificationCompat.Builder(context, channel)
            .easeIcons()
            .setContentTitle(AppCopy.notice("小易"))
            .setContentText(AppCopy.notice(visible))
            .setStyle(NotificationCompat.BigTextStyle().bigText(AppCopy.notice(visible)))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(
                NotificationCompat.Builder(context, channel)
                    .easeIcons()
                    .setContentTitle(AppCopy.notice("小易"))
                    .setContentText(AppCopy.notice("你有一条新消息"))
                    .build()
            )
            .build()
        try {
            NotificationManagerCompat.from(context).notify(6940, notification)
        } catch (_: SecurityException) {
            return
        }
        prefs.edit().remove("pending-key-$owner").remove("pending-day-$owner").commit()
    }

    fun valid(intent: Intent, config: CareConfig, now: Long): Boolean = config.enabled &&
        intent.getIntExtra("slot", -1) in 0..1 && intent.getStringExtra("signature") == config.signature &&
        now - intent.getLongExtra("at", 0) in 0..3_600_000

    suspend fun enqueue(db: AppDatabase, uid: String, text: String, now: Long): Boolean = db.withTransaction {
        if (db.chatMessageDao().byUid(uid) != null) false else {
            db.chatMessageDao().insert(ChatMessageEntity(role = "assistant", text = text, createdAt = now, uid = uid, updatedAt = now))
            true
        }
    }
}

class XiaoyiCareWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        XiaoyiCare.evaluate(applicationContext)
        Result.success()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        Result.retry()
    }
}

class XiaoyiCareReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        XiaoyiCare.changed(context)
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                withTimeout(8_000) {
                    try {
                        XiaoyiCare.evaluate(context.applicationContext)
                    } finally {
                        val app = context.applicationContext as HealthDiaryApp
                        if (app.packageTrusted) {
                            val settings = app.container.settingsStore
                            XiaoyiCare.scheduleNext(
                                context,
                                CareConfig(settings.xiaoyiCareEnabled.first(), settings.localOwner.first())
                            )
                        }
                    }
                }
            } catch (_: Exception) {
                // The enqueued worker retries independently if the broadcast time budget expires.
            } finally {
                pending.finish()
            }
        }
    }
}
