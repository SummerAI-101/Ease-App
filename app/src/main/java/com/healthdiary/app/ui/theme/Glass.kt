package com.healthdiary.app.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState

/**
 * 「液态玻璃」主题的三块共享状态。
 *
 * 为什么是三个 CompositionLocal 而不是往 `AppTheme` 里塞字段：
 * `AppTheme` 是**纯数据**（枚举 + 调色板），而这三样是**运行期环境**——
 * 一个是「现在是不是玻璃主题」，一个是「这台机器能不能做实时模糊」，
 * 还有一个是**每次组合新建的对象**（`HazeState`）。塞进枚举里会逼着调色板持有可变状态。
 */

/** 当前是不是液态玻璃主题。卡片/导航栏/弹窗靠它决定要不要走磨砂分支 */
val LocalGlassTheme = staticCompositionLocalOf { false }

/**
 * 要不要真的做实时高斯模糊。
 *
 * `false` = **降级模式**：只叠半透明色 + 高光描边，不做 `RenderEffect`。
 * 真实模糊是逐帧的 GPU 开销，低端机上会掉帧；而背景本来就是柔和色斑，
 * 不做模糊的观感损失很小。降级的触发见 `GlassSupport`。
 */
val LocalGlassBlur = staticCompositionLocalOf { true }

/**
 * 当前是不是深色（**App 解析后的结果**，不是系统设置）。
 *
 * ⚠️ 玻璃取色必须用它，**不能直接用 `isSystemInDarkTheme()`**：
 * 本 App 的「外观模式」有 跟随系统 / 浅色 / 深色 三档，用户把 App 设成深色
 * 而手机还是浅色时，`isSystemInDarkTheme()` 会返回 false → 玻璃卡片按**浅色**
 * 那套取色（白 32%），在一屏深色里糊出一块亮白。这是很典型的「两套深色判定打架」。
 */
val LocalDarkTheme = staticCompositionLocalOf { false }

/**
 * 全局的 Haze 状态。
 *
 * **背景**用 `Modifier.haze(state)` 把自己登记成可模糊源，
 * 每张玻璃卡片用 `Modifier.hazeChild(state, shape)` 从它取背后的像素。
 * 所以整棵树只能有**一个** state，从根部提供下来。
 * null = 没有可模糊的底（例如还没挂背景），此时卡片退回半透明叠加。
 *
 * ⚠️ **这个对象的生命周期必须和主题绑定**（见 `MainActivity` 的 `remember(appTheme.id)`）。
 * Haze 会把每个模糊源的区域与最近一次渲染的位图缓存进 state；跨主题复用同一个 state，
 * 切走主题后那些缓存下来的区域不会被清，切回来/切走时可能拿旧底图去糊——
 * 表现就是「切回纯白/暖白后，某些元素还是玻璃样」。
 */
val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }

/**
 * 毛玻璃的观感参数。集中放在这里，是因为「玻璃长什么样」散在十几个页面里
 * 迟早会漂移——而它恰恰是最需要一眼统一的视觉语言。
 */
object GlassDefaults {
    val blurRadius = 42.dp
    val navigationBlurRadius = 30.dp

    const val noiseFactor = 0.02f
}
