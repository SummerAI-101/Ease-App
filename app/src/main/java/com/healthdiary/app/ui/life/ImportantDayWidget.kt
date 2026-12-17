package com.healthdiary.app.ui.life

import android.app.Activity
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.net.Uri
import android.os.Bundle
import android.widget.RemoteViews
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.unit.dp
import com.healthdiary.app.MainActivity
import com.healthdiary.app.R
import com.healthdiary.app.ui.components.EaseToast
import kotlinx.coroutines.*

class ImportantDayWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) { LifeCompanion.refresh(context) }
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) { LifeCompanion.refresh(context) }
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == "com.healthdiary.app.DAY_PINNED") {
            val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1)
            if (AppWidgetManager.getInstance(context).getAppWidgetInfo(id)?.provider != ComponentName(context, ImportantDayWidget::class.java)) return
            LifeStore(context).preference("day_widget_$id", intent.getStringExtra("day").orEmpty())
            LifeCompanion.refresh(context)
        }
        if (intent.action in listOf(Intent.ACTION_DATE_CHANGED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, "com.healthdiary.app.DAY_REFRESH")) LifeCompanion.refresh(context)
    }
    override fun onDeleted(context: Context, ids: IntArray) { ids.forEach { LifeStore(context).preference("day_widget_$it", "") } }
    companion object {
        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, ImportantDayWidget::class.java))
            val alarm = context.getSystemService(android.app.AlarmManager::class.java)
            val refresh = PendingIntent.getBroadcast(context, 8877, Intent(context, ImportantDayWidget::class.java).setAction("com.healthdiary.app.DAY_REFRESH"), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            alarm.cancel(refresh)
            if (ids.isEmpty() || !com.healthdiary.app.BuildConfig.LIFE_COMPANION_ENABLED) return
            val midnight = java.time.LocalDate.now().plusDays(1).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
            alarm.setAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, midnight, refresh)
            val store = LifeStore(context); val prefs = store.preferences(); val days = store.days()
            ids.forEach { id ->
                val day = days.firstOrNull { it.id == prefs.optString("day_widget_$id") }
                manager.updateAppWidget(id, views(context, store, day, id))
            }
        }
        internal fun updateOne(context: Context, id: Int, day: ImportantDay) {
            AppWidgetManager.getInstance(context).updateAppWidget(id, views(context, LifeStore(context), day, id))
        }
        internal fun views(context: Context, store: LifeStore, day: ImportantDay?, id: Int = 0): RemoteViews {
                return responsiveWidgetViews(context, id, 240 to 170) { bounds, pixelBudget ->
                val views = RemoteViews(context.packageName, R.layout.important_day_widget)
                val pixels = widgetPixels(bounds.first, bounds.second, context.resources.displayMetrics.density, pixelBudget)
                views.setImageViewBitmap(R.id.important_day_image, dayWidgetArtwork(context, store, day, pixels.first, pixels.second))
                views.setContentDescription(R.id.important_day_image, if (day?.privateDisplay != false) "重要日子" else day.title)
                val uri = Uri.Builder().scheme("ease").authority("companion").appendQueryParameter("target", "days").appendQueryParameter("id", day?.id ?: "").build()
                views.setOnClickPendingIntent(R.id.important_day_image, PendingIntent.getActivity(context, 8800 + id,
                    Intent(context, MainActivity::class.java).setData(uri).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
                views
                }
        }
        internal fun render(context: Context, store: LifeStore, day: ImportantDay?, height: Int = 364): Bitmap =
            dayWidgetArtwork(context, store, day, 600, height)

    }
}

class ImportantDayWidgetConfigureActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState); setResult(Activity.RESULT_CANCELED)
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1)
        val provider = AppWidgetManager.getInstance(this).getAppWidgetInfo(id)?.provider
        if (!com.healthdiary.app.BuildConfig.LIFE_COMPANION_ENABLED || id <= 0 || (provider != null && provider != ComponentName(this, ImportantDayWidget::class.java))) { finish(); return }
        setContent { com.healthdiary.app.ui.theme.HealthDiaryTheme {
            val scope = rememberCoroutineScope(); val store = remember { LifeStore(this) }
            var days by remember { mutableStateOf(emptyList<ImportantDay>()) }
            var failed by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { try { days = withContext(Dispatchers.IO) { store.days() } } catch (_: Exception) { failed = true } }
            Surface { LifePage("选择桌面日子", { finish() }) {
                LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (days.isEmpty()) item { LifeHint(if (failed) "重要日子暂不可用" else "请先在生活收藏中保存一个重要日子") }
                    items(days, key = { it.id }) { day -> ImportantDayCard(day, store) { scope.lifeJob {
                        withContext(Dispatchers.IO) { store.preference("day_widget_$id", day.id); ImportantDayWidget.updateOne(this@ImportantDayWidgetConfigureActivity, id, day); ImportantDayWidget.updateAll(this@ImportantDayWidgetConfigureActivity) }
                        setResult(Activity.RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)); finish()
                    } } }
                }
            } }
        } }
    }
}
