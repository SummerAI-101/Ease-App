package com.healthdiary.app.ui.life

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import com.healthdiary.app.MainActivity
import com.healthdiary.app.R
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class LifeWidget : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action in listOf(Intent.ACTION_DATE_CHANGED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, "com.healthdiary.app.LIFE_WIDGET_REFRESH")) LifeCompanion.refresh(context)
    }
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) { LifeCompanion.refresh(context) }
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: android.os.Bundle) { LifeCompanion.refresh(context) }
    companion object {
        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, LifeWidget::class.java))
            val refresh = PendingIntent.getBroadcast(context, 8878, Intent(context, LifeWidget::class.java).setAction("com.healthdiary.app.LIFE_WIDGET_REFRESH"), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val alarm = context.getSystemService(android.app.AlarmManager::class.java)
            alarm.cancel(refresh)
            if (ids.isEmpty() || !com.healthdiary.app.BuildConfig.LIFE_COMPANION_ENABLED) return
            alarm.setAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, LocalDate.now().plusDays(1).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli(), refresh)
            ids.forEach { id -> manager.updateAppWidget(id, views(context, id)) }
        }
        internal fun views(context: Context, id: Int = 0): RemoteViews {
            val store = LifeStore(context)
            return responsiveWidgetViews(context, id, 320 to 150) { size, pixelBudget ->
            val pixels = widgetPixels(size.first, size.second, context.resources.displayMetrics.density, pixelBudget)
            val views = RemoteViews(context.packageName, R.layout.life_widget)
            views.setImageViewBitmap(R.id.life_widget_artwork, shortcutArtwork(context, store, pixels.first, pixels.second))
            listOf(R.id.life_widget_food to "饮食记录", R.id.life_widget_exercise to "运动记录", R.id.life_widget_agenda to "今日行程", R.id.life_widget_ai to "AI助手").forEach { (view, description) ->
                views.setContentDescription(view, description)
            }
                listOf(R.id.life_widget_food to "food", R.id.life_widget_exercise to "exercise", R.id.life_widget_agenda to "agenda", R.id.life_widget_ai to "ai", R.id.life_widget_root to "life").forEach { (view, target) ->
                    val intent = Intent(context, MainActivity::class.java).setData(Uri.parse("ease://companion?target=$target"))
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    views.setOnClickPendingIntent(view, PendingIntent.getActivity(context, 7600 + view + id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
                }
                views
            }
        }
    }
}
