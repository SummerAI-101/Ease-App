package com.healthdiary.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

internal data class RetainedFlowValue<T>(val value: T)

/** Values follow their navigation entry and stay current while its detail page is open. */
internal class RetainedFlowViewModel : ViewModel() {
    private val values = mutableMapOf<Flow<*>, StateFlow<*>>()
    @Suppress("UNCHECKED_CAST")
    fun <T> state(source: Flow<T>): StateFlow<RetainedFlowValue<T>?> = values.getOrPut(source) {
        // Cache source emissions, never a caller's placeholder. The same Boolean flow
        // may be read as nullable by a header and non-null by its unread badge.
        source.map { RetainedFlowValue(it) }.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    } as StateFlow<RetainedFlowValue<T>?>
}

/** Restore actual settings with the page, without replaying defaults on every return. */
@Composable
internal fun <T> Flow<T>.collectAsRetainedStateWithLifecycle(initialValue: T): State<T> {
    val holder: RetainedFlowViewModel = viewModel(key = "retained_ui_settings") { RetainedFlowViewModel() }
    val retained by holder.state(this).collectAsStateWithLifecycle()
    val emission = retained
    return rememberUpdatedState(if (emission == null) initialValue else emission.value)
}
