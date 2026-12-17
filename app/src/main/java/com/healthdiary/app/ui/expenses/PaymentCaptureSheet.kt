package com.healthdiary.app.ui.expenses

import com.healthdiary.app.ui.components.EaseToolbarButton

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.payments.*
import com.healthdiary.app.ui.components.*
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.notify.PaymentCaptureNotifications
import com.healthdiary.app.ui.notify.PaymentNotificationListener
import com.healthdiary.app.ui.notify.AlipaySuccessService
import com.healthdiary.app.ui.notify.PaymentPageAccess
import kotlinx.coroutines.launch

@Composable
internal fun AutoPaymentEntry(container: AppContainer, open: () -> Unit) {
    val config by container.paymentCapture.state.collectAsStateWithLifecycle()
    val identity by container.settingsStore.paymentLedgerIdentity.collectAsStateWithLifecycle(initialValue = null)
    val active = config.enabled && identity != null && config.owner == paymentOwnerKey(identity!!)
    EaseToolbarButton(com.healthdiary.app.ui.icons.EaseIcons.Payments, "自动记账", open,
        emphasized = active,
        modifier = Modifier.semantics { stateDescription = if (active) "已开启" else "未开启" })
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun PaymentCaptureSheet(container: AppContainer, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val config by container.paymentCapture.state.collectAsStateWithLifecycle()
    val failure by container.paymentCapture.lastFailure.collectAsStateWithLifecycle()
    val pageStatus by container.paymentCapture.lastPageStatus.collectAsStateWithLifecycle()
    val identity by container.settingsStore.paymentLedgerIdentity.collectAsStateWithLifecycle(initialValue = null)
    var access by remember { mutableStateOf(PaymentCaptureNotifications.accessGranted(context)) }
    var banners by remember { mutableStateOf(PaymentCaptureNotifications.bannerEnabled(context)) }
    val pageAccess by remember(context) { AlipaySuccessService.observeAccess(context.applicationContext) }
        .collectAsStateWithLifecycle(initialValue = null)
    fun refreshPermissions() {
        access = PaymentCaptureNotifications.accessGranted(context)
        banners = PaymentCaptureNotifications.bannerEnabled(context)
    }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refreshPermissions() }
    DisposableEffect(lifecycle, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshPermissions()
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
    fun openReminders() {
        PaymentCaptureNotifications.prepare(context)
        if (Build.VERSION.SDK_INT >= 33 &&
            androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else runCatching { context.startActivity(PaymentCaptureNotifications.settingsIntent(context)) }.onFailure {
            runCatching { context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)) }
                .onFailure { EaseToast.showError("请在系统设置中允许 Ease 的横幅通知") }
        }
    }
    fun configure(change: (PaymentCaptureConfig) -> PaymentCaptureConfig) {
        scope.launch(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { container.paymentCapture.update(change) }.onFailure { EaseToast.showError("设置未保存 请重试") }
        }
    }
    val active = config.enabled && identity != null && config.owner == paymentOwnerKey(identity!!)
    var section by remember { mutableIntStateOf(0) }
    AppBottomSheet(onDismiss = onDismiss) {
        Column(Modifier.fillMaxWidth().heightIn(max = 620.dp).padding(vertical = 8.dp)) {
            SheetHeader("自动记账", onDismiss)
            androidx.compose.material3.TabRow(selectedTabIndex = section, modifier = Modifier.padding(horizontal = 20.dp)) {
                listOf("页面识别", "付款通知").forEachIndexed { index, title ->
                    androidx.compose.material3.Tab(selected = section == index, onClick = { section = index }, text = { Text(title) })
                }
            }
            key(section) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)
                .padding(top = 16.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (section == 1) {
                Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primary.copy(alpha = .065f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("自动记录收支", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                            Text("收付款成功后先记金额", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                        }
                        Switch(active, { on ->
                            configure { it.copy(enabled = on, owner = identity?.let(::paymentOwnerKey).orEmpty(),
                                alipayPage = it.alipayPage && it.owner == identity?.let(::paymentOwnerKey),
                                enabledAt = if (on) System.currentTimeMillis() else it.enabledAt) }
                            if (on && !access) openAccess()
                        }, enabled = identity != null)
                    }
                }
                if (identity == null) Text("当前账本只读 请重新打开页面", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                PaymentSettingsGroup("付款来源") {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("微信支付", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Switch(config.wechat, { checked -> configure { it.copy(wechat = checked) } }, enabled = identity != null)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .35f))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("支付宝", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Switch(config.alipay, { checked -> configure { it.copy(alipay = checked) } }, enabled = identity != null)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .35f))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("银行扣款短信", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Switch(config.bankSms, { checked -> configure { it.copy(bankSms = checked) } }, enabled = identity != null)
                    }
                }
                PaymentSettingsGroup("通知设置") {
                    PaymentPermissionRow("通知读取", if (access) "已允许" else "用于识别付款成功通知", if (access) "管理" else "去授权", ::openAccess)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .35f))
                    PaymentPermissionRow("横幅提醒", if (banners) "点击提醒，补充分类和备注" else "开启后可在屏幕顶部弹出", if (banners) "设置" else "去开启", ::openReminders)
                }
                } else {
                PaymentSettingsGroup("账单页") {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("识别当前页面", style = MaterialTheme.typography.bodyMedium)
                            Text("识别收付款页、账单详情、已付款订单和银行短信", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(config.alipayPage && config.owner == identity?.let(::paymentOwnerKey), { checked -> configure {
                            if (it.owner == identity?.let(::paymentOwnerKey)) it.copy(alipayPage = checked)
                            else it.copy(alipayPage = checked, enabled = false, owner = identity?.let(::paymentOwnerKey).orEmpty())
                        } }, enabled = identity != null)
                    }
                    if (config.alipayPage && config.owner == identity?.let(::paymentOwnerKey)) {
                        val accessLabel = when (pageAccess) {
                            PaymentPageAccess.READY -> "已授权，服务已连接"
                            PaymentPageAccess.CONNECTING -> "已授权，等待系统连接"
                            PaymentPageAccess.OFF -> "请开启 Ease 页面账单识别"
                            null -> "正在检查授权"
                        }
                        PaymentPermissionRow("无障碍授权", accessLabel,
                            if (pageAccess == PaymentPageAccess.OFF) "去授权" else "管理") {
                            runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                                .onFailure { EaseToast.showError("请在系统设置中打开无障碍") }
                        }
                    }
                }
                PaymentSettingsGroup("在账单页触发") {
                    Text("控制中心 · 添加「识别账单」", Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.bodyMedium)
                    Text("无障碍快捷方式 · 选择「Ease 页面账单识别」", Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.bodyMedium)
                }
                pageStatus?.let { Text("上次识别 · $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                failure?.takeIf { it.first == identity?.let(::paymentOwnerKey) }?.let { issue ->
                    Text(issue.second, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { container.paymentCapture.clearFailure() }) { Text("我已核对这笔账") }
                }
            }
            }
        }
    }
}

@Composable
private fun PaymentSettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column {
        Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
        Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .32f), RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 4.dp), content = content)
    }
}

@Composable
private fun PaymentPermissionRow(title: String, detail: String, action: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 6.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 3.dp))
        }
        TextButton(onClick = onClick, contentPadding = PaddingValues(horizontal = 6.dp)) {
            Text(action, style = MaterialTheme.typography.labelMedium)
        }
    }
}
