package com.healthdiary.app.ui.components

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Root-level shortcuts stay hidden while any standard app sheet is on screen. */
object AppSheetVisibility {
    private val count = MutableStateFlow(0)
    val active = count.asStateFlow()
    internal fun opened() { count.update { it + 1 } }
    internal fun closed() { count.update { (it - 1).coerceAtLeast(0) } }
}
