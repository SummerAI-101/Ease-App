package com.healthdiary.app.data

import com.healthdiary.app.ui.theme.AppTheme

/**
 * 「冷启动首帧」要用的那几项设置的**缺省值 —— 唯一出处**。
 *
 * ## 为什么单独拎一个对象
 *
 * 这些值有两个消费方：`SettingsStore` 里各条 Flow 的 `?:` 兜底，
 * 以及 `BootSnapshot.defaults()`（那次同步读的兜底）。
 * 两边各抄一份的话，冷启动会重新长出它要修的那个毛病 ——
 * **首帧用默认值、第二帧跳成真值**，而且不会报错。
 *
 * 放进 `SettingsStore` 的 companion 里本来更顺手，但那个 companion 是 `private`
 * （里面全是 DataStore 的 key，不该往外露），所以单独放这儿。
 */
object SceneDefaults {
    const val THEME_MODE: String = SettingsStore.ThemeMode.LIGHT
    val THEME_ID: String = AppTheme.DEFAULT_ID

    const val GLASS_BLUR: Boolean = true

    const val BG_OPACITY: Float = 0.5f
    const val BG_OVERLAY: Float = 0.25f
    val BG_SCALE: String = SettingsStore.BgScale.CROP
    const val BG_TEXTURE: String = "cotton"
}
