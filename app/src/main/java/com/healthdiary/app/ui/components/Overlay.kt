package com.healthdiary.app.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.healthdiary.app.ui.theme.EaseOverlayStyle
import com.healthdiary.app.ui.theme.LocalEaseTokens

/**
 * **「我现在在一个不透明的浮层里面」**。
 *
 * 由 [EaseOverlaySurface]、`AppBottomSheet`、`EaseAlertDialog` 提供；浮层内部那些
 * **共用组件**（[AppChip]、[AppTextField]）读它来决定用哪套底色：
 *
 * - 在页面上（null）：照旧用 `accent.copy(alpha = …)` 那套，压在渐变底上很好看；
 * - 在浮层里（非 null）：换成 `overlay.*` 的**实色**，因为浮层底不透明，
 *   alpha 叠上去只会和浮层底色混出一层脏色，而且深浅模式下混出来的结果还不一样。
 *
 * ⚠️ 用 CompositionLocal 而不是给每个组件加参数：要加参数的话，
 * `AppChip` / `AppTextField` 的**每一个调用点**都得自己判断「我在不在浮层里」，
 * 迟早漏一个，而漏了不会报错、只会有一个胶囊颜色不对。
 */
val LocalOverlayStyle = staticCompositionLocalOf<EaseOverlayStyle?> { null }

/**
 * 遮罩：**黑色 40%，不加模糊**。
 *
 * ⚠️ 全局只有这一个值。原来是「玻璃主题 85%、其它主题跟 M3 默认（32%）」——
 * 同一个 App 两副遮罩，切换主题时遮罩深浅会跳一下。统一成 40%。
 */
val OverlayScrim = Color.Black.copy(alpha = 0.16f)

/**
 * 浮层的统一外壳：**不透明实底 + 1dp 描边 + 蓝灰投影**。
 *
 * ⚠️ 底色来自 `tokens.overlay.fill`，**永远不带 alpha**。浮层下面压着的是一个
 * 有内容的页面，带一点透明就会让下层的字透上来和自己的字叠在一起 ——
 * 这正是「浮层看不清」的全部成因。别在这里改回 `Color.White.copy(alpha = …)`。
 *
 * ⚠️ 和 `EaseCard` 是**两回事**：`EaseCard` 是页面上的卡片，只叠在渐变背景上，
 * 磨砂半透明是它的设计；浮层叠的是内容，必须实。两者不要互相靠。
 *
 * @param shape 默认 **20dp**。菜单/下拉面板这类**小浮层**用这个值：
 *   它比对话框和底部面板（28dp）小一档——那两者是「一整块页面浮起来」，
 *   而菜单只有几行，套 28dp 会显得过圆、像个药丸。
 *   全 App 的菜单都该走这个默认值，**不要各处传 16/20/24 三个不同的数**
 *   （2026-10-11 之前就是这么散着的，三个菜单三种圆角）。
 */
@Composable
fun EaseOverlaySurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    content: @Composable BoxScope.() -> Unit
) {
    if (com.healthdiary.app.ui.theme.LocalOpenWallpaper.current) {
        com.healthdiary.app.ui.theme.WallpaperOverlay { EaseOverlaySurface(modifier, shape, content) }
        return
    }
    val o = LocalEaseTokens.current.overlay
    CompositionLocalProvider(LocalOverlayStyle provides o) {
        Box(
            modifier
                // 影色本身带 alpha 是**必须的**（影子没有不透明的），
                // 「不许用 alpha」说的是底色，别把这一条也套到影子上
                .shadow(
                    elevation = o.elevation,
                    shape = shape,
                    ambientColor = o.shadow.copy(alpha = o.shadowAmbient),
                    spotColor = o.shadow.copy(alpha = o.shadowSpot)
                )
                // ⚠️ 用 **popupFill** 而不是 fill：这个组件服务的全是**菜单 / 下拉 /
                // 结算浮条**——背后只有页面，没有遮罩。这类浮层才谈得上「真的透一点」，
                // 玻璃主题在这里才拿得到玻璃感（见 EaseOverlayStyle.popupFill 的说明）。
                // 其余主题 popupFill == fill，行为一个字节都不变。
                .background(o.popupFill, shape)
                .border(1.dp, o.border, shape),
            content = content
        )
    }
}

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}

/**
 * 将 Compose [androidx.compose.ui.window.Dialog] 窗口真正铺满整块屏幕（包含状态栏、挖孔区与底部手势条）。
 *
 * 仅设置 `DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)` 在
 * Android 11–15 / 挖孔屏机型上仍会被系统窗口管理器按 `fitInsetsTypes` 与 `layoutInDisplayCutoutMode`
 * 截断在状态栏下方，导致顶部出现一条灰条/白条断层。统一由此处收口处理。
 */
@Composable
internal fun EdgeToEdgeDialogWindow(
    lightStatusBars: Boolean,
    lightNavigationBars: Boolean = lightStatusBars,
    dimBehind: Boolean = false,
    clearWindowAnimations: Boolean = false,
    allowLayoutNoLimits: Boolean = true
) {
    val view = LocalView.current
    val window = (view.parent as? DialogWindowProvider)?.window
    SideEffect {
        val w = window ?: return@SideEffect
        WindowCompat.setDecorFitsSystemWindows(w, false)
        w.setGravity(Gravity.TOP or Gravity.START)
        w.setLayout(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT
        )
        w.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
        w.addFlags(
            WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        )
        if (allowLayoutNoLimits && Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            w.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
        }
        if (clearWindowAnimations) {
            w.setWindowAnimations(0)
        }
        if (!dimBehind) {
            w.setDimAmount(0f)
            w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        }
        w.attributes = w.attributes.apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                } else {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                fitInsetsTypes = 0
            }
        }
        @Suppress("DEPRECATION")
        run {
            w.statusBarColor = android.graphics.Color.TRANSPARENT
            w.navigationBarColor = android.graphics.Color.TRANSPARENT
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            w.isStatusBarContrastEnforced = false
            w.isNavigationBarContrastEnforced = false
        }
        WindowCompat.getInsetsController(w, w.decorView).apply {
            isAppearanceLightStatusBars = lightStatusBars
            isAppearanceLightNavigationBars = lightNavigationBars
        }
    }
}

/**
 * 读取全屏 Dialog 内的顶部（状态栏 + 挖孔）与底部（导航栏）安全区，
 * 同时对照 Dialog 窗口与宿主 Activity 的 rootWindowInsets 取较大值，防止某些 ROM 在 `fitInsetsTypes = 0` 时报 0。
 */
@Composable
internal fun rememberDialogSystemBarInsets(): PaddingValues {
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val composeTop = WindowInsets.statusBars.union(WindowInsets.displayCutout).asPaddingValues().calculateTopPadding()
    val composeBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val hostInsets = remember(context, view) {
        val dialogInsets = ViewCompat.getRootWindowInsets(view)
        val activityInsets = context.findHostActivity()?.window?.decorView?.let { ViewCompat.getRootWindowInsets(it) }
        val topTypes = WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.displayCutout()
        val bottomTypes = WindowInsetsCompat.Type.navigationBars()
        val topPx = maxOf(
            dialogInsets?.getInsetsIgnoringVisibility(topTypes)?.top ?: 0,
            activityInsets?.getInsetsIgnoringVisibility(topTypes)?.top ?: 0
        )
        val bottomPx = maxOf(
            dialogInsets?.getInsetsIgnoringVisibility(bottomTypes)?.bottom ?: 0,
            activityInsets?.getInsetsIgnoringVisibility(bottomTypes)?.bottom ?: 0
        )
        topPx to bottomPx
    }
    val topDp = maxOf(composeTop, with(density) { hostInsets.first.toDp() })
    val bottomDp = maxOf(composeBottom, with(density) { hostInsets.second.toDp() })
    return PaddingValues(top = topDp, bottom = bottomDp)
}
