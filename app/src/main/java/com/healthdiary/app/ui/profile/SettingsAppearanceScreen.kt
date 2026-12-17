package com.healthdiary.app.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.R
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.SettingsStore
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.DesignRow
import com.healthdiary.app.ui.components.DesignSection
import com.healthdiary.app.ui.components.DesignSegments
import com.healthdiary.app.ui.components.DesignToggle
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.SheetHeader
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.ui.theme.wallpaperTextProtection
import com.healthdiary.app.util.AppLanguage
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsAppearanceScreen(container: AppContainer, navController: NavController) {
    val vm: SettingsViewModel = viewModel { SettingsViewModel(container) }
    val mode by vm.themeMode.collectAsStateWithLifecycle()
    val activeSkin by container.activeMemberSkin.collectAsStateWithLifecycle()
    val reducedMotion by container.settingsStore.reducedMotion.collectAsStateWithLifecycle(initialValue = false)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val observedLanguage by AppLanguage.changes.collectAsStateWithLifecycle()
    val language = observedLanguage ?: remember(context) { AppLanguage.current(context) }
    val languages = listOf(AppLanguage.SYSTEM, AppLanguage.ZH, AppLanguage.EN)
    val modeTitle = stringResource(R.string.set_appearance_mode)
    var showModePicker by rememberSaveable { mutableStateOf(false) }

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val navBottom = com.healthdiary.app.ui.components.navigationBarBottomInset()
    com.healthdiary.app.ui.components.SubPageGlassScroll(
        title = stringResource(R.string.set_appearance),
        onBack = { navController.popBackStack() },
        listState = listState
    ) { topInset ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, top = topInset, end = 20.dp, bottom = 28.dp + navBottom)
        ) {
            item { DesignSection("外观") }
            item {
                DesignRow(EaseIcons.Nightlight, modeTitle, "浅色、深色或跟随系统", value = themeModeLabel(mode), iconTint = Color(0xFF4B74F5)) {
                    showModePicker = true
                }
            }
            item { DesignSection("字体与语言") }
            item {
                DesignRow(EaseIcons.TextFields, "字体", "界面字体与分享图字体", iconTint = Color(0xFF8B6EF3)) {
                    navController.navigate(Routes.APP_FONT)
                }
            }
            item {
                Text("显示语言", style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 8.dp, bottom = 8.dp).wallpaperTextProtection())
                DesignSegments(listOf("跟随系统", "简体中文", "English"), languages.indexOf(language), { index ->
                    val next = languages[index]
                    if (next != language) {
                        AppLanguage.set(context, next)
                    }
                })
            }
            item { DesignSection("动效") }
            item {
                DesignToggle("减少动态效果", "减弱页面切换和界面动画", reducedMotion) {
                    scope.launch { container.settingsStore.setReducedMotion(it) }
                }
            }
        }
    }
    if (showModePicker) {
        AppearanceModeSheet(modeTitle, mode, onDismiss = { showModePicker = false }) {
            vm.setThemeMode(it)
            showModePicker = false
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppearanceModeSheet(title: String, mode: String, onDismiss: () -> Unit, onSelect: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val modes = listOf(SettingsStore.ThemeMode.SYSTEM, SettingsStore.ThemeMode.LIGHT, SettingsStore.ThemeMode.DARK)
    val shape = RoundedCornerShape(12.dp)
    AppBottomSheet(onDismiss = onDismiss, scrollable = true) {
        SheetHeader(title, onDismiss)
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            modes.forEach { choice ->
                val selected = choice == mode
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(shape)
                        .then(if (selected) Modifier.background(colors.primaryContainer.copy(alpha = .5f)) else Modifier)
                        .selectable(selected, role = Role.RadioButton) { onSelect(choice) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(themeModeLabel(choice), style = MaterialTheme.typography.bodyMedium,
                        color = if (selected) colors.onPrimaryContainer else colors.onSurface)
                }
            }
        }
    }
}
