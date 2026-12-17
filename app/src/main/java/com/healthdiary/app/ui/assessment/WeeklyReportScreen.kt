package com.healthdiary.app.ui.assessment

import androidx.compose.runtime.Composable
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.profile.ReportsScreen

/**
 * 旧版周月报告路由已统一收口至新版 [ReportsScreen]，
 * 保留此转发入口以兼容既有深链与测试引用，避免两套报告界面重复维护。
 */
@Composable
fun WeeklyReportScreen(container: AppContainer, navController: NavController) {
    ReportsScreen(container, navController)
}
