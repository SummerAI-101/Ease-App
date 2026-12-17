package com.healthdiary.app.ui.components

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View

/**
 * 记录类的**触觉反馈**。
 *
 * ⚠️ 这里原来还有两个提示组件——`SuccessToast`（顶部白卡）和 `TopToast`（顶部深色条）。
 * 2026-10-04 全 App 的「操作反馈」统一成一个 **`EaseToast`**（底部胶囊，样式与时长都在
 * 那个文件里），这两个组件已经零引用、就地删除。**不要再往这个文件里加提示组件**：
 * 全 App 只有那一个。
 *
 * 留在本文件的只有震动——它不是提示，没有文案、也不会被人「读」，和 Toast 不是一类东西。
 */

/** 记录成功的震动时长。需求要的是「200ms 左右的短促震动」 */
private const val RECORD_VIBRATE_MS = 200L

internal fun performSelectionTick(view: View) {
    view.performHapticFeedback(
        if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
        else HapticFeedbackConstants.CLOCK_TICK
    )
}

/**
 * 记录成功的短促震动。
 *
 * 用 `Vibrator` 而不是 Compose 的 `HapticFeedbackType`：后者的**时长由系统决定**
 * （通常只有 20~50ms 的一个 tick），给不出「200ms」这个量级。
 * `VIBRATE` 是普通权限，装上不会弹授权框。
 *
 * 拿不到振动器、或厂商 ROM 限制时静默返回——反馈失败不该影响记录本身。
 */
fun performRecordHaptic(context: Context) {
    val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
    if (vibrator == null || !vibrator.hasVibrator()) return
    runCatching {
        vibrator.vibrate(
            VibrationEffect.createOneShot(RECORD_VIBRATE_MS, VibrationEffect.DEFAULT_AMPLITUDE)
        )
    }
}
