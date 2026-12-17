package com.healthdiary.app.ui.navigation

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.profile.ReportsViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private class ToolRequest : ViewModel() {
    var route: String? = null
    var job: Job? = null
}

// Prepare only after a tap. Hand the same model to the destination before its first
// composition so the normal page transition already contains the actual data.
internal fun NavController.openTool(container: AppContainer, route: String, singleTop: Boolean = false) {
    val source = currentBackStackEntry ?: return
    if (route != Routes.REPORTS && route != Routes.WEEKLY_REPORT) {
        navigate(route) { launchSingleTop = singleTop }
        return
    }
    val request = ViewModelProvider(source, viewModelFactory { initializer { ToolRequest() } })[ToolRequest::class.java]
    if (request.job?.isActive == true && request.route == route) return
    request.job?.cancel()
    request.route = route
    request.job = source.lifecycleScope.launch {
        val pending = coroutineContext[Job]!!
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) pending.cancel()
        }
        source.lifecycle.addObserver(observer)
        val model = ReportsViewModel(container.repository, container)
        var attached = false
        try {
            // A failed or stalled read must not leave a delayed navigation behind.
            val ready = withTimeoutOrNull(15000L) {
                model.report.first { it != null }
                true
            }
            if (currentBackStackEntry !== source) return@launch
            // A quick second visit can begin during the previous pop transition.
            source.lifecycle.currentStateFlow.first { it == Lifecycle.State.RESUMED }
            if (currentBackStackEntry !== source) return@launch
            if (ready == null) {
                com.healthdiary.app.ui.components.EaseToast.showError("这次没能打开，请再试一次")
                return@launch
            }
            source.lifecycle.removeObserver(observer)
            navigate(route) { launchSingleTop = singleTop }
            val target = currentBackStackEntry ?: return@launch
            if (target === source || target.destination.route != route) return@launch
            attached = ViewModelProvider(target, viewModelFactory {
                    initializer { model }
                })[ReportsViewModel::class.java] === model
        } finally {
            source.lifecycle.removeObserver(observer)
            if (!attached) model.viewModelScope.cancel()
        }
    }
}
