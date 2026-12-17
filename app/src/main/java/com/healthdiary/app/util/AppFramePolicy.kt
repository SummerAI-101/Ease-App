package com.healthdiary.app.util

import android.app.Activity
import android.app.Application
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.Display
import android.view.MotionEvent
import android.view.Window

internal data class AppDisplayMode(val width: Int, val height: Int, val hz: Float, val modeId: Int = 0)

internal fun appRefreshRate(width: Int, height: Int, modes: List<AppDisplayMode>, fallback: Float): Float =
    modes.filter { it.width == width && it.height == height && it.hz.isFinite() && it.hz > 0 }
        .maxOfOrNull { it.hz } ?: fallback

internal fun appPeakDisplayModeId(width: Int, height: Int, modes: List<AppDisplayMode>): Int =
    modes.filter { it.width == width && it.height == height && it.hz.isFinite() && it.hz > 0 }
        .maxByOrNull { it.hz }?.modeId ?: 0

/**
 * Window-level high-refresh-rate policy covering every page and Activity.
 * Locks both `preferredDisplayModeId` and `preferredRefreshRate` to the display's true peak
 * refresh rate (e.g. 120Hz / 144Hz without changing physical resolution) for the entire foreground
 * session so LTPO screens never drop to 60Hz mid-use and stutter on the next interaction.
 */
object AppFramePolicy {
    private var interactionUntil = 0L
    private var activeFlings = 0
    fun interacting() = activeFlings > 0 || SystemClock.uptimeMillis() < interactionUntil

    /** A fling can outlive the last touch by several seconds. Keep its frame budget until it ends. */
    suspend fun <T> duringFling(block: suspend () -> T): T {
        activeFlings++
        return try {
            block()
        } finally {
            activeFlings--
            interactionUntil = maxOf(interactionUntil, SystemClock.uptimeMillis() + 300)
        }
    }

    fun install(application: Application) {
        application.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            private val windows = java.util.WeakHashMap<Activity, ActiveWindow>()
            override fun onActivityResumed(activity: Activity) {
                windows.remove(activity)?.close()
                val callback = activity.window?.callback ?: return
                runCatching {
                    windows[activity] = ActiveWindow(activity, callback).also { it.applyPeak() }
                }
            }
            override fun onActivityPaused(activity: Activity) { windows.remove(activity)?.close() }
            override fun onActivityDestroyed(activity: Activity) { windows.remove(activity)?.close() }
            override fun onActivityCreated(activity: Activity, state: Bundle?) {}
            override fun onActivityStarted(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, state: Bundle) {}
        })
    }

    private fun resolveDisplay(activity: Activity): Display? =
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                activity.display
            } else {
                @Suppress("DEPRECATION")
                activity.windowManager.defaultDisplay
            }
        }.getOrNull() ?: runCatching {
            @Suppress("DEPRECATION")
            activity.windowManager.defaultDisplay
        }.getOrNull()

    private class ActiveWindow(activity: Activity, private val previous: Window.Callback) : Window.Callback by previous {
        private val window = activity.window
        private val originalRate = window.attributes.preferredRefreshRate
        private val originalModeId = window.attributes.preferredDisplayModeId
        private val display = resolveDisplay(activity)
        private val modes: List<AppDisplayMode> = runCatching {
            display?.supportedModes?.map {
                AppDisplayMode(it.physicalWidth, it.physicalHeight, it.refreshRate, it.modeId)
            }
        }.getOrNull().orEmpty()
        private val currentMode = runCatching { display?.mode }.getOrNull()
        private val peakHz: Float = if (currentMode != null && display != null) {
            appRefreshRate(currentMode.physicalWidth, currentMode.physicalHeight, modes, display.refreshRate)
        } else {
            originalRate
        }
        private val peakModeId: Int = if (currentMode != null) {
            appPeakDisplayModeId(currentMode.physicalWidth, currentMode.physicalHeight, modes)
        } else {
            originalModeId
        }
        private var active = true

        init {
            window.callback = this
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                runCatching { window.setFrameRateBoostOnTouchEnabled(true) }
            }
        }

        fun applyPeak() {
            if (!active) return
            interactionUntil = maxOf(interactionUntil, SystemClock.uptimeMillis() + 2000)
            applyMode(peakHz, peakModeId)
        }

        private fun applyMode(hz: Float, modeId: Int) {
            runCatching {
                val attrs = window.attributes
                var changed = false
                if (hz.isFinite() && hz >= 0f && attrs.preferredRefreshRate != hz) {
                    attrs.preferredRefreshRate = hz
                    changed = true
                }
                if (modeId >= 0 && attrs.preferredDisplayModeId != modeId) {
                    attrs.preferredDisplayModeId = modeId
                    changed = true
                }
                if (changed) {
                    window.attributes = attrs
                }
            }
        }

        override fun dispatchTouchEvent(event: MotionEvent): Boolean {
            applyPeak()
            return previous.dispatchTouchEvent(event)
        }

        override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
            applyPeak()
            return previous.dispatchGenericMotionEvent(event)
        }

        fun close() {
            active = false
            applyMode(originalRate, originalModeId)
            if (window.callback === this) window.callback = previous
        }
    }
}
