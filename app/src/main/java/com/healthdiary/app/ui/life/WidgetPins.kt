package com.healthdiary.app.ui.life

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import com.healthdiary.app.BuildConfig
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** A dispatched request is never treated as a placed widget. These device-local receipts are disposable. */
internal object WidgetPins {
    val changes = MutableStateFlow(0L)
    private const val PREFIX = "request_"
    private fun receipts(context: Context) = context.getSharedPreferences("life_widget_pins", Context.MODE_PRIVATE)
    fun provider(context: Context, kind: String) = ComponentName(context, when (kind) { "day" -> ImportantDayWidget::class.java; "life" -> LifeWidget::class.java; else -> contentWidgetClass(kind) })
    fun supported(context: Context): Boolean = BuildConfig.LIFE_COMPANION_ENABLED && runCatching { AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported }.getOrDefault(false)
    fun latest(context: Context, kind: String, dayId: String): JSONObject? {
        val prefs = receipts(context)
        return runCatching { JSONObject(prefs.getString(PREFIX + prefs.getString("latest_$kind", ""), "")!!) }
            .getOrNull()?.takeIf { it.optString("day") == dayId }
    }
    suspend fun request(context: Context, kind: String, day: ImportantDay?) {
        require(BuildConfig.LIFE_COMPANION_ENABLED && kind in listOf("life", "day") + contentWidgetNames.keys)
        if (!supported(context)) return
        val token = UUID.randomUUID().toString()
        val manager = AppWidgetManager.getInstance(context)
        val provider = provider(context, kind)
        val record = JSONObject().put("kind", kind).put("day", day?.id.orEmpty()).put("created", System.currentTimeMillis())
            .put("before", JSONArray(manager.getAppWidgetIds(provider).toList())).put("status", "requested")
        val preview = withContext(Dispatchers.IO) {
            if (kind == "day") require(day != null && LifeStore(context).days().any { it.id == day.id }) { "请先保存重要日子" }
            val prefs = receipts(context)
            val edit = prefs.edit()
            // Receipts contain no artwork and are not used for diary backup or recovery.
            prefs.all.keys.filter { it.startsWith(PREFIX) }.forEach { key ->
                val created = runCatching { JSONObject(prefs.getString(key, "")!!).optLong("created") }.getOrDefault(0)
                if (System.currentTimeMillis() - created > 86400000L) edit.remove(key)
            }
            check(edit.putString(PREFIX + token, record.toString()).putString("latest_$kind", token).commit()) { "添加准备未完成 请重试" }
            when (kind) { "day" -> ImportantDayWidget.views(context, LifeStore(context), day); "life" -> LifeWidget.views(context); else -> ContentWidgets.views(context, kind) }
        }
        val callback = PendingIntent.getBroadcast(context, 0,
            Intent(context, WidgetPinReceiver::class.java).setAction("com.healthdiary.app.WIDGET_PINNED").setData(Uri.parse("ease-widget://pin/$token")),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
        try {
            val accepted = withContext(Dispatchers.Main) {
                manager.requestPinAppWidget(provider, Bundle().apply { putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW, preview) }, callback)
            }
            if (!accepted) save(context, token, record.put("status", "unsupported"))
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { save(context, token, record.put("status", "failed")) }
        changes.value++
    }
    private fun save(context: Context, token: String, record: JSONObject) {
        check(receipts(context).edit().putString(PREFIX + token, record.toString()).commit())
        changes.value++
    }
    suspend fun confirm(context: Context, token: String, id: Int) {
        if (!BuildConfig.LIFE_COMPANION_ENABLED || id <= 0) return
        val record = runCatching { JSONObject(receipts(context).getString(PREFIX + token, "")!!) }.getOrNull() ?: return
        val kind = record.optString("kind")
        if (kind !in listOf("life", "day") + contentWidgetNames.keys) return
        val manager = AppWidgetManager.getInstance(context)
        if (manager.getAppWidgetInfo(id)?.provider != provider(context, kind)) return
        if (kind == "day") {
            val store = LifeStore(context)
            val day = store.days().firstOrNull { it.id == record.optString("day") } ?: return
            val existing = store.preferences().optString("day_widget_$id")
            if (existing.isNotEmpty() && existing != day.id) return
            store.preference("day_widget_$id", day.id)
            ImportantDayWidget.updateOne(context, id, day)
        } else manager.updateAppWidget(id, if (kind == "life") LifeWidget.views(context, id) else ContentWidgets.views(context, kind, id))
        save(context, token, record.put("status", "placed").put("widgetId", id))
        LifeCompanion.refresh(context)
    }
    suspend fun reconcile(context: Context, kind: String, dayId: String): String {
        val record = latest(context, kind, dayId) ?: return "idle"
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(provider(context, kind)).toSet()
        if (record.optString("status") == "placed") return if (record.optInt("widgetId", -1) in ids) "placed" else "removed"
        if (record.optString("status") == "requested" && System.currentTimeMillis() - record.optLong("created") in 0..600000L) {
            val before = record.optJSONArray("before") ?: JSONArray()
            val added = newWidgetCandidate((0 until before.length()).map { before.getInt(it) }.toSet(), ids)
            if (added != null) {
                val token = receipts(context).getString("latest_$kind", "").orEmpty()
                confirm(context, token, added)
                return latest(context, kind, dayId)?.optString("status") ?: "requested"
            }
        }
        return record.optString("status", "idle")
    }
}

/** Ambiguous changes are never guessed when a launcher omits its completion callback. */
internal fun newWidgetCandidate(before: Set<Int>, current: Set<Int>): Int? = (current - before).singleOrNull()

class WidgetPinReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != "com.healthdiary.app.WIDGET_PINNED" || !BuildConfig.LIFE_COMPANION_ENABLED) return
        val token = intent.data?.lastPathSegment ?: return
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try { WidgetPins.confirm(context, token, id) }
            catch (_: Exception) { /* Leave the receipt unconfirmed and preserve existing diary data. */ }
            finally { pending.finish() }
        }
    }
}
