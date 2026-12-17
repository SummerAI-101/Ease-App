package com.healthdiary.app.data.fasting

import android.content.Context
import com.healthdiary.app.data.accountStorageKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import org.json.JSONObject

/** Local settings scoped by account; no food records or nutrition goals are modified. */
class EatingWindowStore(context: Context) {
    private val prefs = context.getSharedPreferences("eating_window_v1", Context.MODE_PRIVATE)
    private val revision = MutableStateFlow(0L)
    fun read(email: String): EatingWindow = runCatching {
        val j = JSONObject(prefs.getString(accountStorageKey(email), "{}")!!)
        EatingWindow(j.optBoolean("enabled"), j.optInt("start",480), j.optInt("hours",12), j.optBoolean("reminders"))
    }.getOrDefault(EatingWindow())
    fun observe(email: String) = revision.map { read(email) }
    @Synchronized fun save(email: String, value: EatingWindow) {
        check(prefs.edit().putString(accountStorageKey(email), JSONObject().put("enabled",value.enabled)
            .put("start",value.startMinute).put("hours",value.eatingHours).put("reminders",value.reminders).toString()).commit())
        revision.value++
    }
}
