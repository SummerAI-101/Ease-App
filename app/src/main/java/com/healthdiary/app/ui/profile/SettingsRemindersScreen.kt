package com.healthdiary.app.ui.profile

import com.healthdiary.app.ui.components.collectAsRetainedStateWithLifecycle
import com.healthdiary.app.ui.components.EaseText as Text

import com.healthdiary.app.ui.icons.EaseIcons

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import com.healthdiary.app.ui.components.DesignSection
import com.healthdiary.app.ui.components.DesignRow
import com.healthdiary.app.ui.privacy.PrivacyLockSheet
import com.healthdiary.app.ui.privacy.PrivacyScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Modifier
import com.healthdiary.app.ui.icons.EaseGlyph
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.Lifecycle
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.BuildConfig
import com.healthdiary.app.R
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.EasePrimaryButton
import com.healthdiary.app.ui.components.SheetHeader
import com.healthdiary.app.ui.components.Stepper
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.ui.notify.AgendaReminder
import com.healthdiary.app.ui.notify.StudyReminder
import com.healthdiary.app.ui.notify.EatingWindowReminder
import com.healthdiary.app.ui.notify.ReminderChannels
import com.healthdiary.app.ui.notify.XiaoyiCare
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch

/** All notification controls share one destination. */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun SettingsRemindersScreen(container: AppContainer, navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // ---- 每日行程提醒 ----
    // ⚠️ **必须三态**（null = DataStore 还没读出来），这里不只是"闪一下"的问题：
    // 兜底 `false` 会让下面那个 LaunchedEffect 直接 `cancelAll()` ——
    // 也就是**冷启动进一次设置页，用户已排好的提醒全被撤掉**。
    val reminderOn by container.settingsStore.reminderEnabled
        .collectAsRetainedStateWithLifecycle(initialValue = null)
    var showPermissionSheet by rememberSaveable { mutableStateOf(false) }
    var enableAgendaOnGrant by rememberSaveable { mutableStateOf(false) }
    var notificationsAllowed by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    var exactAllowed by remember { mutableStateOf(AgendaReminder.hasExactPermission(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        notificationsAllowed = NotificationManagerCompat.from(context).areNotificationsEnabled()
        val exact = AgendaReminder.hasExactPermission(context)
        if (exact != exactAllowed) container.refreshReminderAlarms()
        exactAllowed = exact
    }

    // ⚠️ **排期由状态驱动，不在点击回调里手排。**
    // 在回调里排的话，改时间那次要记得重排、关开关那次要记得取消，
    // 迟早漏一个（漏了就会在旧时刻和新时刻各响一次）。这样写只有一处真相。
    LaunchedEffect(reminderOn) {
        // 只认**明确读到 false**。null 时什么都不做 —— 撤提醒是不可逆的，
        // 不能拿一个"还不知道"的值去触发它
        when (reminderOn) {
            false -> AgendaReminder.cancelAll(context)
            true -> AgendaReminder.ensureChannel(context)
            null -> Unit
        }
    }

    fun permissionReturned() {
        val allowed = NotificationManagerCompat.from(context).areNotificationsEnabled()
        notificationsAllowed = allowed
        val enableAgenda = enableAgendaOnGrant
        enableAgendaOnGrant = false
        if (allowed) scope.launch {
            if (enableAgenda) container.settingsStore.setReminderEnabled(true)
            container.refreshReminderAlarms()
            XiaoyiCare.changed(context.applicationContext)
        }
    }

    val notifPerm = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { permissionReturned() }
    val systemSettings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { permissionReturned() }
    val settingsIntent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val navBottom = com.healthdiary.app.ui.components.navigationBarBottomInset()
    com.healthdiary.app.ui.components.SubPageGlassScroll(
        title = "提醒与通知",
        onBack = { navController.popBackStack() },
        listState = listState
    ) { topInset ->
        if (reminderOn != null) LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = topInset, bottom = 32.dp + navBottom)
        ) {
            item { DesignSection("横幅与锁屏") }
            item {
                DesignRow(EaseIcons.NotificationsActive, "系统通知权限",
                    if (notificationsAllowed) "已允许 · 可管理锁屏显示" else "已关闭") {
                    if (notificationsAllowed) systemSettings.launch(settingsIntent)
                    else showPermissionSheet = true
                }
            }
            item {
                val channels = listOf(
                    "行程提醒" to { AgendaReminder.ensureChannel(context) },
                    "学习提醒" to { StudyReminder.ensureChannel(context) },
                    "进食窗口" to { EatingWindowReminder.ensureChannel(context) },
                    "小易的关心" to { XiaoyiCare.ensureChannel(context) }
                )
                Column {
                    channels.forEach { (label, channel) ->
                        DesignRow(EaseIcons.NotificationsActive, "${label}的通知样式", "横幅、锁屏与声音") {
                            context.startActivity(ReminderChannels.settings(context, channel()))
                        }
                    }
                }
            }
            if (Build.VERSION.SDK_INT >= 31) item {
                DesignRow(EaseIcons.Alarm, "允许准时提醒", if (exactAllowed) "已允许" else "未允许 · 锁屏时可能延迟") {
                    runCatching { context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.fromParts("package", context.packageName, null))) }
                }
            }
            item { DesignSection("行程提醒") }
            item { com.healthdiary.app.ui.theme.WallpaperGroup {
                if (reminderOn != null) {
                    ToggleSettingRow(
                        EaseIcons.NotificationsActive,
                        stringResource(R.string.set_agenda_reminder),
                        checked = reminderOn == true,
                        onCheckedChange = { want ->
                            // 还没读出来时点击不算数：这一下 `want` 是拿兜底的 false 取反来的
                            if (reminderOn == null) {
                                // 忽略
                            } else if (!want) {
                                scope.launch { container.settingsStore.setReminderEnabled(false) }
                            } else if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
                                enableAgendaOnGrant = true
                                showPermissionSheet = true
                            } else {
                                scope.launch { container.settingsStore.setReminderEnabled(true) }
                            }
                        }
                    )
                    val powerMgr = context.getSystemService(android.os.PowerManager::class.java)
                    val batteryOk = powerMgr?.isIgnoringBatteryOptimizations(
                        context.packageName
                    ) ?: true
                    if (reminderOn == true && !batteryOk) {
                        CardDivider()
                        ActionSettingRow(
                            EaseIcons.BatterySaver,
                            stringResource(R.string.set_allow_background),
                            stringResource(R.string.set_allow_background_sub)
                        ) {
                            runCatching {
                                // 先试直达本 App 的详情页（省电策略/自启动都在那儿），
                                // 跳不过去再退回电池优化总列表 —— 各 ROM 支持的 action 不一样
                                context.startActivity(
                                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                        data = Uri.fromParts("package", context.packageName, null)
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                )
                            }.onFailure {
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            }
                        }
                    }
                }
            } }
            item { DesignSection("学习提醒") }
            item { DesignRow(EaseIcons.NotificationsActive, "学习提醒", "每天与计划截止提醒") { navController.navigate(Routes.STUDY_REMINDER) } }

            item { com.healthdiary.app.ui.components.DesignNotice("按需提醒", "行程按每项设置的时间提醒；学习提醒可单独设置频率。系统通知权限与后台运行权限会影响提醒送达。") }
        }
    }
    if (showPermissionSheet) {
        val history = remember(context) { context.getSharedPreferences("xiaoyi_notification_permission", Context.MODE_PRIVATE) }
        val permission = Manifest.permission.POST_NOTIFICATIONS
        val canRequest = Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED &&
            (!history.getBoolean("requested", false) || context.notificationActivity()?.shouldShowRequestPermissionRationale(permission) == true)
        val dismiss = { showPermissionSheet = false; enableAgendaOnGrant = false }
        AppBottomSheet(onDismiss = dismiss) {
            SheetHeader(stringResource(R.string.notification_request_title), dismiss)
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(stringResource(R.string.notification_request_body), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextButton(onClick = dismiss, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.notification_request_later), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    EasePrimaryButton(
                        label = stringResource(if (canRequest) R.string.notification_request_allow else R.string.notification_request_settings),
                        modifier = Modifier.weight(1.6f),
                        onClick = {
                            showPermissionSheet = false
                            if (canRequest) {
                                history.edit().putBoolean("requested", true).apply()
                                notifPerm.launch(permission)
                            } else systemSettings.launch(settingsIntent)
                        }
                    )
                }
            }
        }
    }
}

private tailrec fun Context.notificationActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.notificationActivity()
    else -> null
}
