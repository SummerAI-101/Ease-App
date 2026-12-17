package com.healthdiary.app.ui.profile

import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.sp
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.DesignSection
import com.healthdiary.app.ui.components.DesignRow
import com.healthdiary.app.ui.components.DesignToggle
import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.R
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.navigation.Routes

/**
 * 「AI 与识别 → AI 设置」二级页。
 *
 * 原来这一组是设置首页最长的一块（六个设置项 + 两行动态出现的系统权限引导）。
 * 现在首页只留一行入口，细节都在这儿。
 * 「AI 反馈参考经期状态」也归到这儿——它是**本模块唯一会让数据离开设备的地方**
 * 这个开关控制周期记录页的 AI 点评。
 */
@Composable
fun SettingsAiScreen(container: AppContainer, navController: NavController) {
    val vm: SettingsViewModel = viewModel { SettingsViewModel(container) }
    val aiAdvice by container.settingsStore.aiAdvice.collectAsStateWithLifecycle(initialValue = null)
    val photoScan by container.settingsStore.photoScan.collectAsStateWithLifecycle(initialValue = null)
    val periodInAi by container.settingsStore.periodInAi.collectAsStateWithLifecycle(initialValue = null)
    if (aiAdvice == null || photoScan == null || periodInAi == null) return
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val navBottom = com.healthdiary.app.ui.components.navigationBarBottomInset()
    com.healthdiary.app.ui.components.SubPageGlassScroll(
        title = stringResource(R.string.set_ai_and_scan),
        onBack = { navController.popBackStack() },
        listState = listState
    ) { topInset ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = topInset, bottom = 24.dp + navBottom)
        ) {
            item { DesignSection("服务与功能") }
            item { DesignRow(EaseIcons.Settings, stringResource(R.string.set_ai_service), "配置服务商、API Key 和模型") { navController.navigate(Routes.AI_SETTINGS) } }
            item { DesignToggle("AI建议", "发送相应数据摘要 · 关闭后使用本地参考", aiAdvice == true, vm::setAiAdvice) }
            item { DesignToggle("食物拍照识别", "选择照片后自动发送至所选视觉服务", photoScan == true, vm::setPhotoScan) }
            item { DesignSection("识别与隐私") }
            item { DesignRow(EaseIcons.PhotoCamera, "识别反馈", "统计你手动标记的问题") { navController.navigate(Routes.SCAN_FEEDBACK) } }
            item { DesignSection("数据使用") }
            item { DesignToggle("AI参考生理期状态", if (periodInAi == true) "开启时发送相应经期摘要" else "关闭时生理期记录不会用于AI反馈", periodInAi == true, vm::setPeriodInAi) }
            item { Text("食物识别与食物抠图是两条链路 抠图优先本机处理；已配置云服务时 回退可能发送照片", fontSize = 10.sp, lineHeight = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 10.dp, bottom = 24.dp)) }
        }
    }
}
