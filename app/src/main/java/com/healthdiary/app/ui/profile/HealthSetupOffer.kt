package com.healthdiary.app.ui.profile

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.navigation.Routes
import kotlinx.coroutines.flow.first

/** Keep Home out of the first frame until the local profile has been checked. */
@Composable
internal fun HealthSetupOffer(container: AppContainer, navController: NavController, currentRoute: String?): Boolean {
    var resolved by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(currentRoute) {
        if (resolved || currentRoute == null) return@LaunchedEffect
        if (currentRoute == Routes.HOME) {
            val settings = container.settingsStore
            val identity = settings.healthSetupOffer.first()
            if (identity != null && container.repository.profileDao.get()?.isComplete != true) {
                settings.markHealthProfileOffered(identity)
                if (navController.currentDestination?.route == Routes.HOME) {
                    navController.navigate(Routes.WELCOME) { launchSingleTop = true }
                    return@LaunchedEffect
                }
            }
        }
        resolved = true
    }
    return !resolved
}
