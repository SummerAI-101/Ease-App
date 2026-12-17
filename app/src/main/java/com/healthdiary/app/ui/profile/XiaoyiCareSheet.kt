package com.healthdiary.app.ui.profile

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.healthdiary.app.R
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.components.*
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.notify.XiaoyiCare
import kotlinx.coroutines.launch
import java.time.MonthDay

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun XiaoyiCareSheet(container: AppContainer, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val enabled by container.settingsStore.xiaoyiCareEnabled.collectAsStateWithLifecycle(initialValue = null)
    val birthday by container.settingsStore.xiaoyiBirthday.collectAsStateWithLifecycle(initialValue = null)
    var editingBirthday by rememberSaveable { mutableStateOf(false) }
    var allowed by remember { mutableStateOf(XiaoyiCare.notificationsAllowed(context)) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        allowed = XiaoyiCare.notificationsAllowed(context)
        if (it) XiaoyiCare.changed(context)
    }
    DisposableEffect(lifecycle, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                allowed = XiaoyiCare.notificationsAllowed(context)
                if (allowed) XiaoyiCare.changed(context)
            }
        }
        lifecycle.lifecycle.addObserver(observer)
        onDispose { lifecycle.lifecycle.removeObserver(observer) }
    }
    fun openSettings() {
        XiaoyiCare.ensureChannel(context)
        val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .putExtra(Settings.EXTRA_CHANNEL_ID, XiaoyiCare.CHANNEL)
        runCatching { context.startActivity(intent) }.onFailure {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                )
            }.onFailure { EaseToast.showError("请在系统设置中管理 Ease 的通知") }
        }
    }

    val colors = MaterialTheme.colorScheme

    AppBottomSheet(onDismiss = onDismiss) {
        SheetHeader("小易的关心", onDismiss)
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            XiaoyiCareCard(
                enabled = enabled,
                notificationsAllowed = allowed,
                onToggle = { on ->
                    scope.launch { container.settingsStore.setXiaoyiCareEnabled(on) }
                },
                onAllowNotifications = {
                    if (Build.VERSION.SDK_INT >= 33 && androidx.core.content.ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) != android.content.pm.PackageManager.PERMISSION_GRANTED
                    ) {
                        permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else openSettings()
                }
            )

            // 合并后的统一关心说明卡（生活提醒已整体纳入主动关心，取消子开关；问候次数不设限，按每天情况自然出发）
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.surfaceContainerLow)
                    .border(0.75.dp, colors.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CareSettingText(
                    label = "随心陪伴 · 统一关心",
                    detail = "不设固定次数上限，小易会根据你每天的饮食、运动、饮水、作息和聊天互动情况自然问候，所有生活关心一并包含其中。"
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    listOf("日常问候", "饮食搭配", "运动活动", "喝水提醒", "睡前放松", "打卡鼓励").forEach { tag ->
                        Text(
                            tag,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (enabled == true) colors.primary else colors.onSurfaceVariant,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (enabled == true) colors.primary.copy(alpha = 0.10f)
                                    else colors.surfaceVariant.copy(alpha = 0.55f)
                                )
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
                HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.45f))
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val detail = birthday?.let { stringResource(R.string.care_birthday_date, it.monthValue, it.dayOfMonth) }
                        ?: stringResource(R.string.care_occasion_detail)
                    CareSettingText(stringResource(R.string.care_occasion_title), detail, Modifier.weight(1f))
                    TextButton(onClick = { editingBirthday = true }) { Text(if (birthday == null) "设置生日" else "修改") }
                }
            }

            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (allowed) "系统通知已允许" else stringResource(R.string.care_notification_detail),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
                TextButton(onClick = ::openSettings) { Text("系统通知设置") }
            }
        }
    }

    if (editingBirthday) {
        var month by rememberSaveable { mutableStateOf(birthday?.monthValue?.toString().orEmpty()) }
        var day by rememberSaveable { mutableStateOf(birthday?.dayOfMonth?.toString().orEmpty()) }
        var saving by remember { mutableStateOf(false) }
        val date = runCatching { MonthDay.of(month.toInt(), day.toInt()) }.getOrNull()
        fun saveBirthday(value: MonthDay?) {
            saving = true
            scope.launch {
                try {
                    container.settingsStore.setXiaoyiBirthday(value)
                    editingBirthday = false
                    XiaoyiCare.changed(context)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    EaseToast.showError("生日没能保存 请稍后再试")
                } finally {
                    saving = false
                }
            }
        }
        EaseAlertDialog(
            onDismissRequest = { if (!saving) editingBirthday = false },
            title = { Text("设置公历生日") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val keyboard = KeyboardOptions(keyboardType = KeyboardType.Number)
                        AppTextField(
                            month, { month = it.filter(Char::isDigit).take(2) }, "月份",
                            Modifier.weight(1f), suffix = "月", keyboardOptions = keyboard
                        )
                        AppTextField(
                            day, { day = it.filter(Char::isDigit).take(2) }, "日期",
                            Modifier.weight(1f), suffix = "日", keyboardOptions = keyboard
                        )
                    }
                    if (date == MonthDay.of(2, 29)) Text("平年会在 2 月 28 日收到生日问候")
                    else if (month.isNotBlank() && day.isNotBlank() && date == null) Text("请输入有效的月和日")
                    if (birthday != null) TextButton(onClick = { saveBirthday(null) }, enabled = !saving) { Text("清除生日") }
                }
            },
            confirmButton = { TextButton(onClick = { date?.let(::saveBirthday) }, enabled = date != null && !saving) { Text("保存") } },
            dismissButton = { TextButton(onClick = { editingBirthday = false }, enabled = !saving) { Text("取消") } }
        )
    }
}

@Composable
private fun CareSettingText(label: String, detail: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, translate = false)
    }
}
