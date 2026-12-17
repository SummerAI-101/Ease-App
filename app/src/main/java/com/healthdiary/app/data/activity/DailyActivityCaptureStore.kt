package com.healthdiary.app.data.activity

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class DailyActivityCaptureConfig(val enabled: Boolean = false, val owner: String = "", val enabledAt: Long = 0L)

/** Device-local opt-in; payment capture and account backups do not enable health capture. */
class DailyActivityCaptureStore(context: Context) {
    private val prefs = context.getSharedPreferences("daily_activity_capture_v1", Context.MODE_PRIVATE)
    private val mutable = MutableStateFlow(DailyActivityCaptureConfig(prefs.getBoolean("enabled", false),
        prefs.getString("owner", "").orEmpty(), prefs.getLong("since", 0L)))
    val state = mutable.asStateFlow()
    private val mutableStatus = MutableStateFlow(prefs.getString("status_owner", null)?.let { it to prefs.getString("status", "").orEmpty() })
    val status = mutableStatus.asStateFlow()

    fun recordUid(owner: String, date: String): String? = prefs.getString("record:$owner:$date", null)
    fun rememberRecord(owner: String, date: String, uid: String) {
        check(prefs.edit().putString("record:$owner:$date", uid).commit())
    }

    @Synchronized fun save(config: DailyActivityCaptureConfig) {
        check(prefs.edit().putBoolean("enabled", config.enabled).putString("owner", config.owner)
            .putLong("since", config.enabledAt).commit())
        mutable.value = config
    }

    @Synchronized fun report(owner: String, message: String) {
        mutableStatus.value = owner to message
        prefs.edit().putString("status_owner", owner).putString("status", message).apply()
    }
}
