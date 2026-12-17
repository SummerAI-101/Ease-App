package com.healthdiary.app.ui.diet

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.navigation.Routes

/** 两次截屏之间的最小间隔。系统截图本身有动画与延迟，2 秒足够吃掉重复回调 */
private const val DEBOUNCE_MS = 2000L

/**
 * 「在饮食页截图 → 直接进饮食海报**预览页**」。
 *
 * ## 为什么是「进预览」而不是「悄悄存相册」
 *
 * 第一版是截屏后直接渲染并存进相册 —— 用户还没看到图长什么样，相册里就多了一张。
 * 需求 2026-10-12 明确要求统一改成**先预览、再确认**：
 * 「如果当前已有截图自动生成分享海报的逻辑，也统一调整为先进入预览确认流程」。
 * 所以现在这里只做一件事：**导到预览页**。存不存由用户在那一页决定。
 *
 * ## 为什么用系统的截图回调，而不是监听相册
 *
 * Android 14（API 34）起系统提供了 `Activity.registerScreenCaptureCallback` ——
 * **只在用户真的截图时回调一次**。这满足需求里那条硬约束：
 * 「不得通过持续扫描整个相册、后台监听所有照片等方式实现」「不得读取或上传用户其他私人图片」。
 * 那条路（`ContentObserver` 盯 MediaStore）既费电，又会顺带看到用户相册里的其它一切。
 *
 * ⚠️ **低于 API 34 没有可靠办法**：`registerScreenCaptureCallback` 在 33 及以下根本不存在，
 * 第三方方案要么靠读相册（上面否掉了）、要么靠无障碍服务（要求用户去设置里开权限，
 * 代价远大于这个功能本身）。所以低版本**不猜、不硬凑**，只保留手动入口 ——
 * 见饮食页标题栏那颗「分享图」。
 *
 * ## 只挑「饮食记录」这一页
 *
 * 截图回调是 Activity 级的、任何页面截图都会响。所以这里跟着导航栈判断：
 * 当前不是饮食页就直接忽略，**不会**在别的页面截屏时冒出一张海报。
 */
@Composable
fun ScreenShotPosterHook(container: AppContainer, navController: NavController) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    val backStack by navController.currentBackStackEntryAsState()
    val onDietPage = backStack?.destination?.route == Routes.DIET

    // 去抖用。mutating 它会触发重组，但 DisposableEffect 的 key 没变，不会重注册
    var lastStamp by remember { mutableStateOf(0L) }
    // 已经为这次「停在饮食页」开过一次预览就别再开 —— 截图回调偶尔连发两次
    var opened by remember { mutableStateOf(false) }

    DisposableEffect(activity, onDietPage) {
        if (activity == null || !onDietPage || Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            return@DisposableEffect onDispose { }
        }
        opened = false
        val cb = makeCallback {
            val now = System.currentTimeMillis()
            if (now - lastStamp < DEBOUNCE_MS) return@makeCallback
            lastStamp = now
            // 截的是「屏幕上这一天」。拿不到就跳过 —— 不猜一个日期出来
            val date = DietNavigation.visibleDate.value
            if (date == null) {
                Log.w("EaseDietPoster", "不在饮食页/日期未知 · 跳过")
                return@makeCallback
            }
            if (opened) return@makeCallback
            opened = true
            // 只导航，不写任何文件。保存与否由用户在预览页决定
            runCatching { navController.navigate(Routes.dietPoster(date)) }
        }
        activity.registerScreenCaptureCallback(ContextCompat.getMainExecutor(activity), cb)
        onDispose { activity.unregisterScreenCaptureCallback(cb) }
    }
}

/**
 * 把 API 34 的 `Activity.ScreenCaptureCallback` 单独框在一个带版本标注的函数里，
 * 主流程读起来不受影响。
 *
 * ⚠️ 它是 **Activity 的嵌套接口**（`Activity.ScreenCaptureCallback`），
 * 不是 `android.view` 下的顶层类型 —— 照直觉 import 会编译不过。
 */
@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
private fun makeCallback(onShot: () -> Unit): Activity.ScreenCaptureCallback =
    Activity.ScreenCaptureCallback { onShot() }

/** Compose 的 `LocalContext` 可能是 `ContextWrapper`，往里剥到 Activity */
private fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}
