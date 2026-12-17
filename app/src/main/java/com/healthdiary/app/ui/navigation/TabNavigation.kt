package com.healthdiary.app.ui.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay

/** Switch immediately without a timer or a queue of stale tab requests. */
@Composable
internal fun rememberMainTabNavigator(nav: NavController, reduced: Boolean): (String) -> Unit {
    return remember(nav) { { route ->
        val current = nav.currentDestination?.route
        if (shouldSwitchMainTab(current, route)) nav.navigateToMainTab(route)
    } }
}

/** Main navigation saves only the tab itself. Detail chains belong to their caller. */
// Navigation is pinned to 2.8.5; preserving only the current tab needs its full saved stack.
@android.annotation.SuppressLint("RestrictedApi")
fun NavController.navigateToMainTab(route: String) {
    require(route in Routes.mainTabs)
    if (currentDestination?.route == route) return
    // Discard details before saving; otherwise restoring Profile resurrects Plan, etc.
    currentBackStack.value.lastOrNull { it.destination.route in Routes.mainTabs }?.let {
        popBackStack(it.destination.id, false)
    }
    navigate(route) {
        // 回到起点再切，栈里始终只有「起点 + 当前 Tab」两层
        popUpTo(graph.findStartDestination().id) { saveState = true }
        // 已经在目标 Tab 上时不重复创建实例
        launchSingleTop = true
        // 恢复该 Tab 上次的滚动位置与内部状态（配合上面的 saveState）
        restoreState = true
    }
    // Also repair stacks saved by earlier releases.
    if (currentDestination?.route != route) popBackStack(route, false)
}

/** Open a record from chat/calendar/plan without replacing the caller's stack. */
fun NavController.navigateToRecordPage(route: String) {
    navigate(recordPageRoute(route)) { launchSingleTop = true }
}

internal fun recordPageRoute(route: String): String = when (route) {
    Routes.DIET -> Routes.DIET_REVIEW
    Routes.EXERCISE -> Routes.EXERCISE_REVIEW
    else -> route
}
