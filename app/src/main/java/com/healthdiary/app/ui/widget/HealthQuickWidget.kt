package com.healthdiary.app.ui.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import com.healthdiary.app.HealthDiaryApp
import com.healthdiary.app.MainActivity
import com.healthdiary.app.R
import com.healthdiary.app.data.entity.WaterLogEntity
import com.healthdiary.app.util.DateUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * 核心健康桌面小组件：
 * - 实时展示今日饮水进度、今日已摄入/热量余额、以及餐后 2 小时测糖倒计时；
 * - 桌面一键 `+250ml 喝水`（直接写 Room 并就地刷新，无需打开 App）；
 * - 一键直达「问小易」与「记血糖」。
 */
class HealthQuickWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                updateWidgets(context, appWidgetManager, appWidgetIds)
            } finally {
                pending.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_ADD_WATER_250) {
            val pending = goAsync()
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                try {
                    val container = (context.applicationContext as HealthDiaryApp).container
                    val today = DateUtils.today()
                    container.repository.waterDao.insert(
                        WaterLogEntity(
                            date = today,
                            amountMl = 250,
                            createdAt = DateUtils.nowMillis(),
                            drinkName = "水"
                        )
                    )
                    val mgr = AppWidgetManager.getInstance(context)
                    val ids = mgr.getAppWidgetIds(ComponentName(context, HealthQuickWidget::class.java))
                    updateWidgets(context, mgr, ids)
                } finally {
                    pending.finish()
                }
            }
            return
        }
        super.onReceive(context, intent)
        if (intent.action in listOf(Intent.ACTION_DATE_CHANGED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED)) {
            refresh(context)
        }
    }

    companion object {
        const val ACTION_ADD_WATER_250 = "com.healthdiary.app.widget.ACTION_ADD_WATER_250"

        fun refresh(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, HealthQuickWidget::class.java))
            if (ids.isEmpty()) return
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                runCatching { updateWidgets(context, mgr, ids) }
            }
        }

        private suspend fun updateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            if (appWidgetIds.isEmpty()) return
            val container = (context.applicationContext as HealthDiaryApp).container
            val repo = container.repository
            val settings = container.settingsStore
            val today = DateUtils.today()

            val waterMl = runCatching {
                repo.waterDao.observeTotalByDate(today).first()
            }.getOrDefault(0)
            val waterGoal = runCatching { settings.waterGoalMl.first() }.getOrDefault(2000)

            val intakeKcal = runCatching {
                repo.foodRecordDao.byRange(today, today).sumOf { it.kcal.toDouble() }.roundToInt()
            }.getOrDefault(0)
            val energy = runCatching { container.energy.once(today) }.getOrNull()
            val kcalText = if (energy != null && energy.ready && energy.targetIntake > 0f) {
                val remain = (energy.targetIntake - intakeKcal).roundToInt()
                if (remain >= 0) "$intakeKcal · 余 $remain" else "$intakeKcal · 超 ${-remain}"
            } else {
                "$intakeKcal kcal"
            }

            val remindAtMs = runCatching { settings.postMealSugarRemindAtMs.first() }.getOrDefault(0L)
            val nowMs = System.currentTimeMillis()
            val statusText = if (remindAtMs > nowMs) {
                val mins = ((remindAtMs - nowMs) / 60_000L).coerceAtLeast(1L)
                val h = mins / 60
                val m = mins % 60
                if (h > 0) "测糖倒计时 ${h}h${m}m" else "测糖倒计时 ${m}m"
            } else {
                val pct = if (waterGoal > 0) (waterMl * 100 / waterGoal).coerceAtMost(100) else 0
                "饮水完成 $pct%"
            }

            val addWaterPi = PendingIntent.getBroadcast(
                context,
                7901,
                Intent(context, HealthQuickWidget::class.java).setAction(ACTION_ADD_WATER_250),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val openHomePi = openRoutePending(context, 7902, "ease://water")
            val openChatPi = openRoutePending(context, 7903, "ease://xiaoyi")
            val openSugarPi = openRoutePending(context, 7904, "ease://blood-sugar")

            appWidgetIds.forEach { appWidgetId ->
                val views = RemoteViews(context.packageName, R.layout.health_quick_widget).apply {
                    setTextViewText(R.id.hw_water_value, "$waterMl / $waterGoal ml")
                    setTextViewText(R.id.hw_kcal_value, kcalText)
                    setTextViewText(R.id.hw_status, statusText)
                    setOnClickPendingIntent(R.id.hw_btn_water, addWaterPi)
                    setOnClickPendingIntent(R.id.hw_water_area, openHomePi)
                    setOnClickPendingIntent(R.id.hw_btn_chat, openChatPi)
                    setOnClickPendingIntent(R.id.hw_btn_sugar, openSugarPi)
                }
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }

        private fun openRoutePending(context: Context, reqCode: Int, deepLink: String): PendingIntent =
            PendingIntent.getActivity(
                context,
                reqCode,
                Intent(context, MainActivity::class.java).setData(Uri.parse(deepLink)),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
    }
}
