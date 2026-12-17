package com.healthdiary.app.ui.profile

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.healthdiary.app.ui.privacy.PrivacyLockSheet
import com.healthdiary.app.ui.privacy.PrivacyScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.components.DesignNotice
import com.healthdiary.app.ui.components.DesignRow
import com.healthdiary.app.ui.components.DesignSection
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.ui.navigation.Routes

@Composable
fun SettingsPrivacyScreen(container: AppContainer, navController: NavController) {
    var lock by rememberSaveable { mutableStateOf<PrivacyScope?>(null) }
    lock?.let { PrivacyLockSheet(container, it) { lock = null } }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val navBottom = com.healthdiary.app.ui.components.navigationBarBottomInset()
    com.healthdiary.app.ui.components.SubPageGlassScroll(
        title = "私密记录",
        onBack = { navController.popBackStack() },
        listState = listState
    ) { topInset ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = topInset, bottom = 32.dp + navBottom)
        ) {
            item { DesignSection("私密记录") }
            item {
                DesignRow(EaseIcons.FavoriteBorder, PrivacyModuleLabel, "默认不常驻工具区 · 记录双人同房与单人自慰") {
                    navController.navigate(Routes.INTIMACY)
                }
            }
            item {
                DesignRow(EaseIcons.Loop, PeriodModuleLabel, "回看生理期与每天的记录") {
                    navController.navigate(Routes.PERIOD)
                }
            }
            item { DesignSection("进入验证") }
            item { DesignRow(EaseIcons.Lock, "性生活进入验证", "使用本机锁屏凭证解锁") { lock = PrivacyScope.INTIMACY } }
            item { DesignRow(EaseIcons.Lock, "生理期进入验证", "单独设置，独立验证") { lock = PrivacyScope.PERIOD } }
            item {
                DesignNotice(
                    "本机私密记录",
                    "性生活文字记录可随备份保存，备注照片仅在本机加密保存。"
                )
            }
        }
    }
}
