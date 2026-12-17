package com.healthdiary.app.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween

internal const val MAIN_TAB_DURATION = 180
private const val DETAIL_PAGE_DURATION = 165
private val mainTabs = listOf(Routes.HOME, Routes.DIET, Routes.EXERCISE, Routes.PROFILE)
internal fun shouldSwitchMainTab(current: String?, target: String): Boolean =
    current != null && target in mainTabs && current != target
internal fun mainTabDirection(from: String?, to: String?): Int? {
    val a = mainTabs.indexOf(from); val b = mainTabs.indexOf(to)
    if (a == -1 || b == -1) return null
    return b.compareTo(a)
}
internal fun mainTabEnter(direction: Int, reduced: Boolean): EnterTransition =
    if (reduced || direction == 0) EnterTransition.None else
        fadeIn(tween(MAIN_TAB_DURATION - 40, delayMillis = 0, easing = FastOutSlowInEasing))
internal fun mainTabExit(direction: Int, reduced: Boolean): ExitTransition =
    if (reduced || direction == 0) ExitTransition.None else fadeOut(tween(65))

private val DetailEnterForward: EnterTransition = fadeIn(tween(115)) +
    slideInHorizontally(tween(DETAIL_PAGE_DURATION, easing = FastOutSlowInEasing)) { it / 14 }
private val DetailEnterPop: EnterTransition = fadeIn(tween(115)) +
    slideInHorizontally(tween(DETAIL_PAGE_DURATION, easing = FastOutSlowInEasing)) { -it / 14 }
private val DetailExitForward: ExitTransition = fadeOut(tween(65)) +
    slideOutHorizontally(tween(100, easing = FastOutSlowInEasing)) { -it / 24 }
private val DetailExitPop: ExitTransition = fadeOut(tween(65)) +
    slideOutHorizontally(tween(100, easing = FastOutSlowInEasing)) { it / 24 }

private fun detailEnter(pop: Boolean): EnterTransition = if (pop) DetailEnterPop else DetailEnterForward
private fun detailExit(pop: Boolean): ExitTransition = if (pop) DetailExitPop else DetailExitForward

private fun isCameraRoute(route: String?): Boolean {
    val base = route?.substringBefore('?') ?: return false
    return base == Routes.DIET_CAMERA || base == Routes.CAMERA_RESULT
}

internal fun immediatePageChange(from: String?, to: String?): Boolean =
    from == null || from == to
internal fun pageEnter(from: String?, to: String?, reduced: Boolean, pop: Boolean = false): EnterTransition =
    if (reduced || immediatePageChange(from, to)) EnterTransition.None
    else mainTabDirection(from, to)?.let { mainTabEnter(it, false) }
        ?: if (isCameraRoute(to) || isCameraRoute(from)) fadeIn(tween(130, easing = FastOutSlowInEasing)) else detailEnter(pop)
internal fun pageExit(from: String?, to: String?, reduced: Boolean, pop: Boolean = false): ExitTransition =
    if (reduced || immediatePageChange(from, to)) ExitTransition.None
    else mainTabDirection(from, to)?.let { mainTabExit(it, false) }
        ?: if (isCameraRoute(to) || isCameraRoute(from)) fadeOut(tween(100, easing = FastOutSlowInEasing)) else detailExit(pop)
