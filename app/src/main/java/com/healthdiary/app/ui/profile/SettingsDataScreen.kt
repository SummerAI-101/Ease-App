package com.healthdiary.app.ui.profile

import androidx.compose.foundation.layout.padding
import com.healthdiary.app.ui.components.DesignSection
import com.healthdiary.app.ui.components.DesignRow
import com.healthdiary.app.ui.components.DesignNotice
import com.healthdiary.app.ui.components.MessageDialog
import com.healthdiary.app.ui.icons.EaseIcons

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.healthdiary.app.data.healthconnect.HealthConnectAvailability
import com.healthdiary.app.data.healthconnect.HealthConnectManager
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.R
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.components.ConfirmDialog
import com.healthdiary.app.ui.components.EaseToast
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.util.DateUtils
import kotlinx.coroutines.launch

/**
 * 「数据 → 数据管理」二级页。
 *
 * 导出 / 导入 / 重置三件事从设置首页搬到这里——它们都是**低频且不可逆**的操作，
 * 摆在一级页面上被误点的风险远大于便利。重置那行仍然是红的 + 二次确认。
 */
@Composable
fun SettingsDataScreen(container: AppContainer, navController: NavController) {
    val vm: SettingsViewModel = viewModel { SettingsViewModel(container) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var confirmImportUri by remember { mutableStateOf<Uri?>(null) }
    var showScope by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var hcSyncing by remember { mutableStateOf(false) }
    var hcGrantedCount by remember { mutableStateOf(0) }
    val hcLastSyncMs by container.settingsStore.healthConnectLastSyncMs.collectAsStateWithLifecycle(initialValue = 0L)
    val hcAvailability = remember { HealthConnectManager.availability(context) }

    LaunchedEffect(hcAvailability) {
        if (hcAvailability == HealthConnectAvailability.AVAILABLE) {
            hcGrantedCount = HealthConnectManager.grantedPermissions(context).count { it in HealthConnectManager.READ_PERMISSIONS }
        }
    }

    fun runHealthConnectSync() {
        if (hcSyncing) return
        hcSyncing = true
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                HealthConnectManager.syncRecentDays(context, container.repository, container.settingsStore)
            }
            hcSyncing = false
            res.onSuccess { EaseToast.showSuccess(it.toDisplayText()) }
                .onFailure { EaseToast.showError(it.message ?: "Health Connect 同步失败") }
        }
    }

    val hcPermissionLauncher = rememberLauncherForActivityResult(
        HealthConnectManager.permissionContract()
    ) { granted ->
        hcGrantedCount = granted.count { it in HealthConnectManager.READ_PERMISSIONS }
        if (hcGrantedCount > 0) {
            runHealthConnectSync()
        } else {
            EaseToast.showError("未授予读取权限 可在系统 Health Connect 中重新开启")
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        // 备份现在是 zip 容器（manifest + 图片），不再是纯 JSON
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = container.backupManager.exportTo(uri, context)
                if (ok) EaseToast.showSuccess(context.getString(R.string.toast_exported))
                else EaseToast.showError(context.getString(R.string.err_export_failed))
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) confirmImportUri = uri
    }

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val navBottom = com.healthdiary.app.ui.components.navigationBarBottomInset()
    com.healthdiary.app.ui.components.SubPageGlassScroll(
        title = "备份与恢复",
        onBack = { navController.popBackStack() },
        listState = listState
    ) { topInset ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = topInset, bottom = 28.dp + navBottom)
        ) {
            item { DesignSection("系统健康同步（Health Connect）") }
            item {
                val lastText = if (hcLastSyncMs > 0L) {
                    "上次同步 " + Instant.ofEpochMilli(hcLastSyncMs).atZone(ZoneId.systemDefault())
                        .format(DateTimeFormatter.ofPattern("MM-dd HH:mm"))
                } else "同步近 7 天步数、体重、睡眠、运动、血糖与血压"
                val statusLabel = when {
                    hcSyncing -> "同步中…"
                    hcAvailability == HealthConnectAvailability.NOT_SUPPORTED -> "设备不支持"
                    hcAvailability == HealthConnectAvailability.NOT_INSTALLED_OR_UPDATE_REQUIRED -> "去安装"
                    hcGrantedCount > 0 -> "立即同步"
                    else -> "去授权"
                }
                DesignRow(EaseIcons.DirectionsRun, "Android Health Connect", lastText, statusLabel) {
                    when (hcAvailability) {
                        HealthConnectAvailability.NOT_SUPPORTED ->
                            EaseToast.showError("当前系统版本或设备未内置 Health Connect")
                        HealthConnectAvailability.NOT_INSTALLED_OR_UPDATE_REQUIRED ->
                            HealthConnectManager.openHealthConnectSettings(context)
                        HealthConnectAvailability.AVAILABLE -> {
                            if (hcGrantedCount > 0) runHealthConnectSync()
                            else hcPermissionLauncher.launch(HealthConnectManager.READ_PERMISSIONS)
                        }
                    }
                }
            }
            item { DesignSection("备份与恢复") }
            item { DesignRow(EaseIcons.Download, "导出备份", "全部记录、图片附件、自定义内容与设置") { exportLauncher.launch(context.getString(R.string.set_backup_file, DateUtils.today())) } }
            item { DesignRow(EaseIcons.FileOpen, "导入备份", "选择文件后先确认 · 再恢复记录") { importLauncher.launch(arrayOf("application/zip", "application/json", "text/plain", "*/*")) } }
            item { DesignNotice("本地备份", "换机或重置前，请导出备份并妥善保存。", Modifier.padding(vertical = 17.dp)) }
            item { DesignSection("需要慎重的操作") }
            item { DesignRow(EaseIcons.RestartAlt, "重置本机数据", "清除前需要再次确认", danger = true) { confirmReset = true } }
            item { DesignRow(EaseIcons.Lock, "查看数据保留范围", "查看完整内容与设备凭证的区别") { showScope = true } }
        }
    }

    if (showScope) {
        MessageDialog(title = "数据保留范围", message = "完整备份包含本机记录、图片和偏好设置，请妥善保管。", onDismiss = { showScope = false })
    }

    confirmImportUri?.let { uri ->
        ConfirmDialog(
            title = stringResource(R.string.set_import_title),
            message = stringResource(R.string.set_import_body),
            confirmText = stringResource(R.string.set_import_confirm),
            danger = true,
            onConfirm = {
                confirmImportUri = null
                scope.launch {
                    val result = container.backupManager.importFrom(uri, context)
                    // Only legacy backups need derived check-ins and missing built-in data rebuilt.
                    if (result.success && !result.complete) {
                        container.repository.rebuildCheckins()
                        // 备份里的 food 表是「备份那一刻」的快照，导入时整表覆盖：
                        // 老备份会把后来新增的内置食物（食堂外卖那批）一并抹掉，按名字补回来
                        container.repository.seedMissingBuiltInFoods()
                    }
                    if (result.success) EaseToast.showSuccess(result.message)
                    else EaseToast.showError(result.message)
                }
            },
            onDismiss = { confirmImportUri = null }
        )
    }

    if (confirmReset) {
        ConfirmDialog(
            title = stringResource(R.string.set_reset),
            message = stringResource(R.string.set_reset_body),
            confirmText = stringResource(R.string.set_reset_confirm),
            danger = true,
            onConfirm = {
                confirmReset = false
                vm.resetAllData()
                EaseToast.showSuccess(context.getString(R.string.toast_reset_done))
            },
            onDismiss = { confirmReset = false }
        )
    }

}
