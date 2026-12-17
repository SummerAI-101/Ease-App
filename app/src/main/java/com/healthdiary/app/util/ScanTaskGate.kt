package com.healthdiary.app.util

/** Separate photo identity from recognition attempts: retrying AI reuses the same cutout. */
class ScanTaskGate {
    var current: Long = 0L
        private set
    fun begin(): Long { current += 1; return current }
    fun accepts(task: Long): Boolean = task == current
    fun cancel() { current += 1 }
}
