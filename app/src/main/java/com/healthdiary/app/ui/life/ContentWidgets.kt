@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class, kotlinx.coroutines.FlowPreview::class)
package com.healthdiary.app.ui.life

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.net.Uri
import android.os.Bundle
import android.text.TextPaint
import android.text.TextUtils
import android.widget.RemoteViews
import com.healthdiary.app.HealthDiaryApp
import com.healthdiary.app.MainActivity
import com.healthdiary.app.R
import com.healthdiary.app.data.agendaFlow
import com.healthdiary.app.data.autoSpecFor
import com.healthdiary.app.data.entity.AgendaItemEntity
import com.healthdiary.app.util.AgendaPlan
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal val contentWidgetNames = linkedMapOf("agenda" to "今日行程", "food" to "饮食记录", "exercise" to "运动记录", "ai" to "AI助手")
internal fun contentWidgetClass(kind: String): Class<out AppWidgetProvider> = when (kind) {
    "agenda" -> AgendaDesktopWidget::class.java
    "food" -> FoodDesktopWidget::class.java
    "exercise" -> ExerciseDesktopWidget::class.java
    "ai" -> AiDesktopWidget::class.java
    else -> error("Unknown widget kind")
}

abstract class ContentDesktopWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = LifeCompanion.refresh(context)
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) = LifeCompanion.refresh(context)
    override fun onDeleted(context: Context, ids: IntArray) { ContentWidgets.forget(ids); LifeCompanion.refresh(context) }
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action in listOf(Intent.ACTION_DATE_CHANGED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, "com.healthdiary.app.CONTENT_WIDGET_REFRESH")) LifeCompanion.refresh(context)
    }
}
class AgendaDesktopWidget : ContentDesktopWidget()
class FoodDesktopWidget : ContentDesktopWidget()
class ExerciseDesktopWidget : ContentDesktopWidget()
class AiDesktopWidget : ContentDesktopWidget()

internal data class DesktopContent(val metric: String = "", val unit: String = "", val lines: List<String> = emptyList(), val footer: String = "轻触打开")

internal object ContentWidgets {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val refreshMutex = kotlinx.coroutines.sync.Mutex()
    private val observers = mutableMapOf<String, Job>()
    private val rendered = java.util.concurrent.ConcurrentHashMap<Int, String>()
    private var scheduledAt: Long? = null
    fun forget(ids: IntArray) { ids.forEach { rendered.remove(it) } }
    /** Subscribe only to installed widgets whose details are visible. Never do this on startup's UI thread. */
    @Synchronized fun observe(context: Context) {
        if (!com.healthdiary.app.BuildConfig.LIFE_COMPANION_ENABLED) return
        val manager = AppWidgetManager.getInstance(context)
        val store = LifeStore(context)
        val watched = contentWidgetNames.keys.filter { kind -> kind != "ai" &&
            manager.getAppWidgetIds(ComponentName(context, contentWidgetClass(kind))).isNotEmpty() &&
            widgetAppearance(store, kind).optBoolean("details", false) }.toSet()
        (observers.keys - watched).forEach { observers.remove(it)?.cancel() }
        if (watched.isEmpty()) return
        val app = (context.applicationContext as HealthDiaryApp).container
        watched.filter { observers[it]?.isActive != true }.forEach { kind ->
            observers[kind] = scope.launch {
                flow { while (true) { emit(LocalDate.now().toString()); delay(60000) } }
                    .distinctUntilChanged().flatMapLatest { date ->
                        when (kind) {
                            "agenda" -> agendaFlow(app.repository, app.settingsStore, flowOf(date)).map { it.hashCode() }
                            "food" -> app.repository.foodRecordDao.observeByDate(date).map { it.hashCode() }
                            else -> app.repository.exerciseDao.observeByDate(date).map { it.hashCode() }
                        }
                    }.distinctUntilChanged().debounce(500).retryWhen { _, _ -> delay(5000); true }
                    .collect { refreshMutex.lock(); try { updateKind(context, kind) } finally { refreshMutex.unlock() } }
            }
        }
    }
    private suspend fun updateKind(context: Context, kind: String): List<Int> {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, contentWidgetClass(kind))).toList()
        if (ids.isEmpty()) return ids
        val store = LifeStore(context)
        val appearance = widgetAppearance(store, kind)
        val data = readContent(context, kind, appearance.optBoolean("details", false))
        val common = "${LocalDate.now()}|${widgetDesign(store)}|$appearance|$data|${context.resources.displayMetrics.density}"
        for (id in ids) {
            val key = "$common|${widgetSizeKey(context, id)}"
            if (rendered[id] == key) continue
            manager.updateAppWidget(id, views(context, kind, id, data))
            rendered[id] = key
        }
        return ids
    }
    suspend fun updateAll(context: Context) {
        refreshMutex.lock()
        try {
            val ids = contentWidgetNames.keys.flatMap { updateKind(context, it) }.toSet()
            rendered.keys.retainAll(ids)
            val next = if (ids.isEmpty()) null else LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            if (next != scheduledAt) {
                val alarm = context.getSystemService(android.app.AlarmManager::class.java)
                val refresh = PendingIntent.getBroadcast(context, 8879, Intent(context, AgendaDesktopWidget::class.java).setAction("com.healthdiary.app.CONTENT_WIDGET_REFRESH"), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                alarm.cancel(refresh)
                if (next != null && com.healthdiary.app.BuildConfig.LIFE_COMPANION_ENABLED) alarm.setAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, next, refresh)
                scheduledAt = next
            }
            observe(context)
        } finally { refreshMutex.unlock() }
    }
    private suspend fun readContent(context: Context, kind: String, details: Boolean): DesktopContent =
        try { content(context, kind, details) }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { DesktopContent(lines = listOf("内容暂不可用", "轻触在 App 中查看")) }
    suspend fun content(context: Context, kind: String, details: Boolean): DesktopContent {
        if (kind == "ai") return DesktopContent(lines = listOf("记录灵感，聊聊今天", "饮食 · 运动 · 生活"), footer = "轻触开始对话")
        if (!details) return DesktopContent(lines = listOf("今日内容已隐藏", "可在组件设置中开启显示"))
        val app = (context.applicationContext as HealthDiaryApp).container
        val repo = app.repository
        val date = LocalDate.now().toString()
        return when (kind) {
            "agenda" -> {
                // Include today's active routines without writing new agenda rows from a widget read.
                val spec = autoSpecFor(repo, app.settingsStore, date).first()
                val rows = repo.agendaItemDao.byDate(date)
                val existing = rows.map { it.refKey }.toSet()
                val virtual = spec.seeds.filter { it.refKey !in existing }.mapIndexed { i, seed ->
                    AgendaItemEntity(id = -1L-i, date = date, type = seed.type, timeHhmm = seed.timeHhmm, title = seed.title, note = seed.note, source = "auto", refKey = seed.refKey)
                }
                val done = AgendaPlan.doneKeys(repo.exercisePlanDao.observeDoneForDate(date).first().mapTo(HashSet()) { it.planItemId }, repo.bodyDao.observeAll().first().any { it.date == date }, repo.checkinDao.observeByDate(date).first() != null)
                val entries = AgendaPlan.entriesFor(rows + virtual, done, spec.activeRefKeys)
                val todo = entries.filter { !it.done }
                DesktopContent(todo.size.toString(), "件待办", todo.take(3).map { listOf(it.timeHhmm.take(5), it.title).filter(String::isNotBlank).joinToString("  ") }.ifEmpty { listOf(if (entries.isEmpty()) "今天还没有安排" else "今天的安排都完成了") }, "轻触查看今日行程")
            }
            "food" -> {
                val foods = repo.foodRecordDao.listByDate(date)
                DesktopContent(foods.sumOf { it.kcal.toDouble() }.toInt().toString(), "kcal 已记录", foods.takeLast(3).map { it.foodName }.ifEmpty { listOf("今天还没有饮食记录") }, "轻触记录一餐")
            }
            "exercise" -> {
                val records = repo.exerciseDao.observeByDate(date).first()
                val minutes = records.sumOf { it.minutes.toDouble() }.toInt()
                val steps = records.sumOf { it.steps }
                DesktopContent(if (minutes == 0 && steps > 0) steps.toString() else minutes.toString(), if (minutes == 0 && steps > 0) "步 已记录" else "分钟 已运动", records.takeLast(3).map { if (it.steps > 0) "${it.exerciseName}  ${it.steps}步" else "${it.exerciseName}  ${it.minutes.toInt()}分钟" }.ifEmpty { listOf("今天还没有运动记录") }, "轻触查看运动")
            }
            else -> error("Unknown widget kind")
        }
    }
    suspend fun views(context: Context, kind: String, id: Int = 0, loaded: DesktopContent? = null): RemoteViews {
        val store = LifeStore(context)
        val data = loaded ?: readContent(context, kind, widgetAppearance(store, kind).optBoolean("details", false))
        return responsiveWidgetViews(context, id, if (kind == "ai") 320 to 150 else 180 to 180) { size, pixelBudget ->
        val pixels = widgetPixels(size.first, size.second, context.resources.displayMetrics.density, pixelBudget)
        RemoteViews(context.packageName, R.layout.content_desktop_widget).apply {
            setImageViewBitmap(R.id.content_desktop_image, artwork(context, store, kind, data, pixels.first, pixels.second))
            setContentDescription(R.id.content_desktop_image, "${contentWidgetNames[kind]} ${data.metric} ${data.unit} ${data.lines.joinToString("，")}")
            val intent = Intent(context, MainActivity::class.java).setData(Uri.parse("ease://companion?target=$kind")).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            setOnClickPendingIntent(R.id.content_desktop_image, PendingIntent.getActivity(context, 9000+id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        }
    }
    }
    fun artwork(context: Context, store: LifeStore, kind: String, data: DesktopContent, width: Int, height: Int): Bitmap =
        WidgetArtwork.content(context,store,kind,data,width,height)
}
