package com.healthdiary.app.ui.life

import com.healthdiary.app.ui.notify.easeIcons
import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.healthdiary.app.HealthDiaryApp
import com.healthdiary.app.MainActivity
import com.healthdiary.app.R
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.components.*
import com.healthdiary.app.ui.components.EaseText as Text
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import java.time.*

internal val reminderNames = linkedMapOf("food" to "饮食提醒", "exercise" to "运动提醒", "agenda" to "行程提醒", "review" to "生活回顾")
internal fun quietAt(now: LocalTime, from: LocalTime, to: LocalTime): Boolean = when {
    from == to -> false
    from < to -> now >= from && now < to
    else -> now >= from || now < to
}
internal fun reminderDay(date: LocalDate, frequency: String) = when (frequency) {
    "weekdays" -> date.dayOfWeek.value <= 5
    "weekends" -> date.dayOfWeek.value >= 6
    "weekly" -> date.dayOfWeek == DayOfWeek.SUNDAY
    else -> true
}
internal fun nextLifeAlarm(prefs: JSONObject, type: String, now: ZonedDateTime): ZonedDateTime? {
    if (!prefs.optBoolean(type + "_enabled")) return null
    val time = LocalTime.parse(prefs.optString(type + "_time", "19:00"))
    val frequency = prefs.optString(type + "_frequency", "daily")
    val quietFrom = LocalTime.parse(prefs.optString("quiet_from", "22:00")); val quietTo = LocalTime.parse(prefs.optString("quiet_to", "08:00"))
    val today = now.toLocalDate(); val due = today.atTime(time).atZone(now.zone)
    val pendingToday = prefs.optString(type + "_sent_date") != today.toString() && prefs.optString(type + "_checked_date") != today.toString()
    // Rebuilding alarms must not cancel an inexact alarm that is already due but still within its useful window.
    if (pendingToday && now >= due && Duration.between(due, now).toMinutes() <= 120 && reminderDay(today, frequency) && !quietAt(now.toLocalTime(), quietFrom, quietTo)) return now.plusMinutes(1)
    return (0L..8L).map { today.plusDays(it).atTime(time).atZone(now.zone) }
        .firstOrNull { it > now && reminderDay(it.toLocalDate(), frequency) && !quietAt(time, quietFrom, quietTo) }
}
internal object LifeCompanion {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val refreshes = kotlinx.coroutines.channels.Channel<Context>(kotlinx.coroutines.channels.Channel.CONFLATED)
    init {
        scope.launch {
            for (context in refreshes) {
                runCatching { schedule(context) }
                runCatching { LifeWidget.updateAll(context) }
                runCatching { ImportantDayWidget.updateAll(context) }
                runCatching { ContentWidgets.updateAll(context) }
            }
        }
    }
    fun refresh(context: Context) { refreshes.trySend(context.applicationContext) }
    private fun pending(context: Context, type: String): PendingIntent = PendingIntent.getBroadcast(context, 7400 + reminderNames.keys.indexOf(type),
        Intent(context, LifeReminderReceiver::class.java).setAction("com.healthdiary.app.LIFE.$type").putExtra("type", type), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    fun schedule(context: Context) {
        val prefs = LifeStore(context).preferences()
        val alarms = context.getSystemService(AlarmManager::class.java)
        val now = ZonedDateTime.now()
        reminderNames.keys.forEach { type ->
            val pending = pending(context, type); alarms.cancel(pending)
            if (!com.healthdiary.app.BuildConfig.LIFE_COMPANION_ENABLED || !prefs.optBoolean(type + "_enabled")) return@forEach
            if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return@forEach
            val occurrence = nextLifeAlarm(prefs, type, now)
            occurrence?.let { com.healthdiary.app.ui.notify.ReminderAlarm.schedule(alarms, it.toInstant().toEpochMilli(), pending) }
        }
    }
    suspend fun completed(container: AppContainer, type: String, date: String, prefs: JSONObject): Boolean = when (type) {
        "food" -> container.repository.foodRecordDao.listByDate(date).any { it.mealType == prefs.optString("food_meal", "dinner") }
        "exercise" -> container.repository.exerciseDao.observeByDate(date).first().isNotEmpty()
        "agenda" -> {
            val alreadyScheduled = container.repository.agendaReminderDao.getAll().map { it.key }.toSet()
            container.repository.agendaItemDao.byDate(date).none {
                it.source == "custom" && it.hidden == 0 && it.done == 0 && "c:${it.id}" !in alreadyScheduled
            }
        }
        "review" -> LifeStore(container.appContext).moments().any { it.date == date } || LifeStore(container.appContext).works().any { it.date == date }
        else -> true
    }
    suspend fun receive(context: Context, type: String) {
        if (!com.healthdiary.app.BuildConfig.LIFE_COMPANION_ENABLED) return
        if (type !in reminderNames) return
        val store = LifeStore(context); val prefs = store.preferences(); val now = ZonedDateTime.now()
        if (!prefs.optBoolean(type + "_enabled")) return
        val today = now.toLocalDate().toString()
        if (store.preferences().optString(type + "_sent_date") == today) return
        val time = LocalTime.parse(prefs.optString(type + "_time", "19:00"))
        val delay = Duration.between(time, now.toLocalTime()).toMinutes()
        if (delay !in 0..120 || !reminderDay(now.toLocalDate(), prefs.optString(type + "_frequency", "daily"))) return
        if (quietAt(now.toLocalTime(), LocalTime.parse(prefs.optString("quiet_from", "22:00")), LocalTime.parse(prefs.optString("quiet_to", "08:00")))) return
        val container = (context.applicationContext as HealthDiaryApp).container
        if (completed(container, type, today, prefs)) { store.preference(type + "_checked_date", today); return }
        val last = prefs.optString(type + "_sent_date")
        var ignored = prefs.optInt(type + "_ignored")
        if (last.isNotBlank() && prefs.optString(type + "_viewed_date") != last) {
            if (!completed(container, type, last, prefs)) ignored++ else ignored = 0
        }
        val distance = if (last.isBlank()) Long.MAX_VALUE else java.time.temporal.ChronoUnit.DAYS.between(LocalDate.parse(last), now.toLocalDate())
        if (distance < if (ignored >= 6) 7 else if (ignored >= 3) 2 else 1) { store.preference(type + "_checked_date", today); return }
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("life_optional", "生活陪伴（可选）", NotificationManager.IMPORTANCE_DEFAULT))
        val notificationId = 7500 + reminderNames.keys.indexOf(type)
        val intent = Intent(context, MainActivity::class.java).setData(Uri.parse("ease://companion?target=$type"))
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val click = PendingIntent.getActivity(context, notificationId, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        // Persist before posting to ensure restarts cannot deliver the same occurrence twice.
        store.preference(type + "_sent_date", today); store.preference(type + "_ignored", ignored)
        val (title, body) = when (type) {
            "food" -> "这顿吃了什么？" to "趁还记得，随手记一笔吧"
            "exercise" -> "一起动一动吧" to "散散步也算哦"
            "agenda" -> "看看今天的安排" to "还有行程没设提醒哦"
            else -> "今天过得怎么样？" to "挑件小事记下来吧"
        }
        manager.notify(notificationId, NotificationCompat.Builder(context, "life_optional").easeIcons()
            .setContentTitle(com.healthdiary.app.util.AppCopy.notice(title)).setContentText(com.healthdiary.app.util.AppCopy.notice(body)).setContentIntent(click)
            .setCategory(NotificationCompat.CATEGORY_REMINDER).setVisibility(NotificationCompat.VISIBILITY_PUBLIC).setAutoCancel(true).build())
    }
}

class LifeReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val result = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try { if (intent.action?.startsWith("com.healthdiary.app.LIFE.") == true) LifeCompanion.receive(context, intent.getStringExtra("type").orEmpty()) }
            finally { runCatching { LifeCompanion.schedule(context); LifeWidget.updateAll(context); ImportantDayWidget.updateAll(context); ContentWidgets.updateAll(context) }; result.finish() }
        }
    }
}

@Composable
internal fun LifePreferences(container: AppContainer, store: LifeStore, openWidgets: () -> Unit = {}) {
    val scope = rememberCoroutineScope(); val context = container.appContext
    var prefs by remember { mutableStateOf(JSONObject()) }
    var editing by remember { mutableStateOf<String?>(null) }
    var clock by remember { mutableStateOf("") }
    var pendingPermission by remember { mutableStateOf<String?>(null) }
    var reset by remember { mutableStateOf(false) }
    fun set(key: String, value: Any) { scope.lifeJob { withContext(Dispatchers.IO) { store.preference(key, value); LifeCompanion.schedule(context) }; prefs = withContext(Dispatchers.IO) { store.preferences() }; LifeCompanion.refresh(context) } }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        pendingPermission?.let { key -> if (granted) set(key, true) else EaseToast.showSuccess("通知未开启 其他功能仍可使用") }; pendingPermission = null
    }
    LaunchedEffect(Unit) { prefs = withContext(Dispatchers.IO) { store.preferences() } }
    val topInset = LocalGlassHeaderTopInset.current
    LazyColumn(contentPadding = PaddingValues(start = 20.dp, top = topInset, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { PageHeading("按自己的节奏", "新增提醒默认关闭 不改变原有提醒设置") }
        item { Text("生活提醒", style = MaterialTheme.typography.titleSmall) }
        reminderNames.forEach { (type, name) -> item { EaseCard(modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(name, style = MaterialTheme.typography.titleSmall); if (type == "agenda") LifeHint("使用现有逐条行程提醒 避免重复通知") }; Switch(prefs.optBoolean(type + "_enabled"), { value ->
                if (value && Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) { pendingPermission = type + "_enabled"; permission.launch(Manifest.permission.POST_NOTIFICATIONS) }
                else set(type + "_enabled", value)
            }) }
            if (prefs.optBoolean(type + "_enabled")) {
                TextButton(onClick = { clock = prefs.optString(type + "_time", "19:00"); editing = type + "_time" }) { Text("提醒时间 · ${prefs.optString(type + "_time", "19:00")}") }
                Text("提醒频率", style = MaterialTheme.typography.labelMedium)
                listOf(listOf("daily" to "每天", "weekdays" to "工作日"), listOf("weekends" to "周末", "weekly" to "每周日")).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { row.forEach { (key, label) -> LifeChoice(label, prefs.optString(type + "_frequency", "daily") == key, { set(type + "_frequency", key) }, Modifier.weight(1f)) } }
                }
                if (type == "food") {
                    Text("对应餐次", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("breakfast" to "早餐", "lunch" to "午餐", "dinner" to "晚餐").forEach { (key, label) -> LifeChoice(label, prefs.optString("food_meal", "dinner") == key, { set("food_meal", key) }, Modifier.weight(1f)) } }
                }
                LifeHint("已完成时跳过提醒\n多次未响应后减少频率")
                TextButton(onClick = { set(type + "_ignored", 0) }) { Text("恢复原提醒频率") }
            }
        } } }
        item { EaseCard(modifier = Modifier.fillMaxWidth()) { Text("免打扰", style = MaterialTheme.typography.titleSmall); listOf("quiet_from" to "开始", "quiet_to" to "结束").forEach { (key, name) -> TextButton(onClick = { clock = prefs.optString(key, if (key == "quiet_from") "22:00" else "08:00"); editing = key }) { Text("$name · ${prefs.optString(key, if (key == "quiet_from") "22:00" else "08:00")}") } }; LifeHint("支持跨午夜\n开始与结束相同表示不限制\n免打扰期间跳过提醒") } }
        item { Text("桌面显示与本地偏好", style = MaterialTheme.typography.titleSmall) }
        item { LifeLink("添加桌面小组件", "行程、饮食、运动与重要日子") { openWidgets() } }
        item { EaseCard(modifier = Modifier.fillMaxWidth()) { listOf("discoveries" to "每日小发现", "learning" to "本地偏好学习", "widget_details" to "小组件显示生活摘要").forEach { (key, label) -> Row(Modifier.heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) { Text(label, Modifier.weight(1f)); Switch(prefs.optBoolean(key, key == "discoveries"), { set(key, it) }) } }; LifeHint("偏好学习默认关闭 不改变健康目标；小组件默认隐藏生活内容")
            TextButton(onClick = { reset = true }) { Text("重置本地学习与回顾历史") }
        } }
        item { TextButton(onClick = { scope.lifeJob { withContext(Dispatchers.IO) { FileCache.clear(context) }; EaseToast.showSuccess("已清理可再生预览 草稿与收藏保留") } }) { Text("清理生活预览缓存") } }
    }
    editing?.let { key -> LifeTimePicker(clock, { editing = null }) { value -> set(key, value); editing = null } }
    if (reset) EaseAlertDialog(onDismissRequest = { reset = false }, title = { Text("重置偏好？") }, text = { Text("清除模板和操作时段偏好以及回忆展示历史 不删除记录、草稿与收藏") }, confirmButton = { TextButton(onClick = { scope.lifeJob { withContext(Dispatchers.IO) { store.resetLearning() }; reset = false; EaseToast.showSuccess("已重置") } }) { Text("重置") } }, dismissButton = { TextButton(onClick = { reset = false }) { Text("取消") } })
}
private object FileCache { fun clear(context: Context) {
    val dir = java.io.File(context.cacheDir, "life_previews")
    if (dir.isDirectory && dir.canonicalFile.parentFile == context.cacheDir.canonicalFile) dir.listFiles()?.filter { it.isFile }?.forEach { it.delete() }
} }
