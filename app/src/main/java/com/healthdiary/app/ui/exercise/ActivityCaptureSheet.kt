package com.healthdiary.app.ui.exercise

import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.activity.DailyActivityCaptureConfig
import com.healthdiary.app.data.payments.paymentOwnerKey
import com.healthdiary.app.ui.components.*
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.notify.PaymentCaptureNotifications
import com.healthdiary.app.ui.notify.PaymentNotificationListener
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ActivityCaptureSheet(container: AppContainer, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val config by container.dailyActivityCapture.state.collectAsStateWithLifecycle()
    val status by container.dailyActivityCapture.status.collectAsStateWithLifecycle()
    val identity by container.settingsStore.paymentLedgerIdentity.collectAsStateWithLifecycle(initialValue = null)
    var access by remember { mutableStateOf(PaymentCaptureNotifications.accessGranted(context)) }
    val owner = identity?.let(::paymentOwnerKey)
    val enabled = config.enabled && config.owner == owner
    DisposableEffect(lifecycle, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                access = PaymentCaptureNotifications.accessGranted(context)
                if (access) PaymentNotificationListener.refreshDailyActivity(context)
            }
        }
        lifecycle.lifecycle.addObserver(observer)
        onDispose { lifecycle.lifecycle.removeObserver(observer) }
    }
    fun openAccess() {
        val intent = if (Build.VERSION.SDK_INT >= 30) Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
            .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, ComponentName(context, PaymentNotificationListener::class.java).flattenToString())
        else Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        runCatching { context.startActivity(intent) }.onFailure {
            runCatching { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                .onFailure { EaseToast.showError("请在系统设置中搜索“通知使用权” 允许 Ease") }
        }
    }
    AppBottomSheet(onDismiss = onDismiss) {
        Column(Modifier.fillMaxWidth().heightIn(max = 580.dp).verticalScroll(rememberScrollState())) {
            SheetHeader("自动记录日常活动", onDismiss)
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("华为运动健康", style = MaterialTheme.typography.titleSmall)
                        Text("从通知更新当天步数与活动消耗", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(enabled, { on ->
                        val currentOwner = owner ?: return@Switch
                        scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                            runCatching {
                                container.dailyActivityCapture.save(DailyActivityCaptureConfig(on, currentOwner,
                                    if (on) System.currentTimeMillis() else config.enabledAt))
                                if (on && access) PaymentNotificationListener.refreshDailyActivity(context)
                            }.onFailure { EaseToast.showError("设置未保存 请重试") }
                        }
                        if (on && !access) openAccess()
                    }, enabled = identity != null)
                }
                if (identity == null) Text("当前记录只读 请重新打开页面", style = MaterialTheme.typography.bodySmall)
                HorizontalDivider()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("通知读取", style = MaterialTheme.typography.bodyMedium)
                        Text(if (access) "已允许" else "需要允许 Ease 读取通知", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = ::openAccess) { Text(if (access) "管理" else "去授权") }
                }
                Text("请保持华为运动健康的步数与卡路里通知开启 每次通知更新当天同一条日常记录 不会累加；不计为一次锻炼",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("这里记录的是通知显示的活动消耗；全天总消耗由基础代谢与活动消耗计算 通知只在本机解析 不保存正文",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                status?.takeIf { it.first == owner }?.let {
                    Text(it.second, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}
