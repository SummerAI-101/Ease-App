package com.healthdiary.app.ui.exercise

import android.os.SystemClock
import android.provider.Settings
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.ExerciseRecordEntity
import com.healthdiary.app.util.DateUtils
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.UUID

class WorkoutTimerViewModel(private val container: AppContainer) : ViewModel() {
    private val settings = container.settingsStore
    private val boot get() = Settings.Global.getInt(container.appContext.contentResolver, Settings.Global.BOOT_COUNT, 0)
    val timer: StateFlow<WorkoutTimer?> = combine(settings.workoutTimerJson, settings.localOwner) { json, owner ->
        decode(json)?.takeIf { it.owner == owner }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()
    private val _ready = MutableStateFlow(false)
    val ready = _ready.asStateFlow()

    init { viewModelScope.launch { combine(settings.workoutTimerJson, settings.localOwner) { _, _ -> true }.first(); _ready.value = true } }

    fun elapsed(value: WorkoutTimer) = value.elapsed(SystemClock.elapsedRealtime(), System.currentTimeMillis(), boot)

    private fun write(action: suspend () -> Unit) {
        if (!container.repository.canEditRecords()) return
        if (_busy.value) return
        _busy.value = true
        viewModelScope.launch {
            try { action() }
            catch (cancel: kotlinx.coroutines.CancellationException) { throw cancel }
            catch (_: Exception) { com.healthdiary.app.ui.components.EaseToast.showError("未能保存 请重试") }
            finally { _busy.value = false }
        }
    }

    fun start() = write {
        if (timer.value != null) return@write
        val owner = settings.localOwner.first()
        persist(WorkoutTimer(UUID.randomUUID().toString(), owner, "健身", DateUtils.today(),
            6f, anchorMs = SystemClock.elapsedRealtime(), wallMs = System.currentTimeMillis(), boot = boot))
    }

    fun pauseOrResume() = write {
        val value = timer.value ?: return@write
        if (value.finished) return@write
        persist(if (value.running) value.freeze(SystemClock.elapsedRealtime(), System.currentTimeMillis(), boot)
            else value.resume(SystemClock.elapsedRealtime(), System.currentTimeMillis(), boot))
    }

    fun finish() = write {
        val value = timer.value ?: return@write
        persist(value.freeze(SystemClock.elapsedRealtime(), System.currentTimeMillis(), boot, finish = true))
    }

    fun discard() = write { settings.setWorkoutTimerJson("") }

    fun save(minutes: Float, kcal: Float, onSaved: (String) -> Unit) = write {
        val value = timer.value ?: return@write
        if (!value.validMinutes(minutes) || !kcal.isFinite() || kcal < 0 || value.owner != settings.localOwner.first()) return@write
        container.repository.recordTimedExercise(ExerciseRecordEntity(date = value.date, exerciseName = value.name,
            minutes = minutes, kcal = kcal, uid = value.uid), gymCheckin = true)
        settings.setWorkoutTimerJson("")
        onSaved(value.date)
    }

    private suspend fun persist(v: WorkoutTimer) {
        settings.setWorkoutTimerJson(JSONObject().put("uid", v.uid).put("owner", v.owner).put("name", v.name)
            .put("date", v.date).put("met", v.met).put("elapsed", v.elapsedMs).put("anchor", v.anchorMs)
            .put("wall", v.wallMs).put("boot", v.boot).put("running", v.running).put("finished", v.finished).toString())
    }

    private fun decode(json: String): WorkoutTimer? = runCatching {
        val j = JSONObject(json)
        WorkoutTimer(j.getString("uid"), j.getString("owner"), j.getString("name"), j.getString("date"),
            j.getDouble("met").toFloat(), j.getLong("elapsed"), j.getLong("anchor"), j.getLong("wall"),
            j.getInt("boot"), j.getBoolean("running"), j.getBoolean("finished"))
    }.getOrNull()
}
