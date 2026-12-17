package com.healthdiary.app.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.healthdiary.app.R
import com.healthdiary.app.ui.icons.EaseGlyph
import com.healthdiary.app.ui.icons.TabIcons
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.ui.theme.LocalMemberSkin

private data class MainTabSpec(
    val route: String,
    val labelRes: Int,
    val icon: EaseGlyph,
    val filledIcon: EaseGlyph
)

private val mainTabs = listOf(
    MainTabSpec(Routes.HOME, R.string.nav_home, TabIcons.HomeOutline, TabIcons.HomeFilled),
    MainTabSpec(Routes.DIET, R.string.nav_diet, TabIcons.DietOutline, TabIcons.DietFilled),
    MainTabSpec(Routes.EXERCISE, R.string.nav_exercise, TabIcons.ExerciseOutline, TabIcons.ExerciseFilled),
    MainTabSpec(Routes.PROFILE, R.string.nav_profile, TabIcons.ProfileOutline, TabIcons.ProfileFilled)
)

@Composable
internal fun DashboardBottomBar(currentRoute: String?, onSelect: (String) -> Unit) {
    val active = mainTabs.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)
    val skin = LocalMemberSkin.current
    val items = mainTabs.map { spec ->
        NavItem(
            label = if (spec.route == Routes.HOME) "今日" else stringResource(spec.labelRes),
            icon = spec.icon,
            selectedIcon = spec.filledIcon,
            skinIcon = skin?.tabIcon(spec.route)
        )
    }
    LiquidGlassBottomBar(
        items = items,
        selectedIndex = active,
        onTabSelected = { index ->
            if (index != active && index in mainTabs.indices) {
                onSelect(mainTabs[index].route)
            }
        },
        includeNavigationBarInsets = true,
        activeTint = MaterialTheme.colorScheme.primary
    )
}
