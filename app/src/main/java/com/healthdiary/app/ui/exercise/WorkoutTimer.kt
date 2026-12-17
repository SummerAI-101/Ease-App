package com.healthdiary.app.ui.exercise

/** A persisted stopwatch: elapsed time excludes pauses and freezes before editing. */
data class WorkoutTimer(
    val uid: String,
    val owner: String,
    val name: String,
    val date: String,
    val met: Float,
    val elapsedMs: Long = 0,
    val anchorMs: Long,
    val wallMs: Long,
    val boot: Int,
    val running: Boolean = true,
    val finished: Boolean = false
) {
    fun elapsed(nowMs: Long, nowWallMs: Long, currentBoot: Int): Long {
        val delta = if (!running) 0 else if (boot == currentBoot) nowMs - anchorMs else nowWallMs - wallMs
        return elapsedMs + delta.coerceAtLeast(0)
    }

    fun freeze(nowMs: Long, nowWallMs: Long, currentBoot: Int, finish: Boolean = false) = copy(
        elapsedMs = elapsed(nowMs, nowWallMs, currentBoot), anchorMs = nowMs, wallMs = nowWallMs,
        boot = currentBoot, running = false, finished = finish
    )

    fun resume(nowMs: Long, nowWallMs: Long, currentBoot: Int) =
        copy(anchorMs = nowMs, wallMs = nowWallMs, boot = currentBoot, running = true)

    fun validMinutes(minutes: Float): Boolean = finished && minutes.isFinite() && minutes > 0 && minutes <= elapsedMs / 60000f
}
