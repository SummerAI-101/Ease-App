package com.healthdiary.app.ui.fasting

import com.healthdiary.app.ui.components.EaseIcon as Icon
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.fasting.EatingWindow
import com.healthdiary.app.ui.components.AppChip
import com.healthdiary.app.ui.components.parseHhmm
import com.healthdiary.app.ui.agenda.TimePickerSheet
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.ui.notify.ReminderAlarm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.ZonedDateTime
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun EatingWindowScreen(container: AppContainer, navController: NavController) {
    val colors = MaterialTheme.colorScheme
    val eatingColor = colors.primary
    val fastingColor = lerp(colors.primary, colors.onSurfaceVariant, .46f)
    val context = LocalContext.current
    val email by container.settingsStore.localOwner.collectAsState(initial = null)
    val owner = email ?: return
    var window by remember(owner) { mutableStateOf(container.eatingWindow.read(owner)) }
    var settingsOpen by remember { mutableStateOf(false) }
    var timePickerOpen by remember(owner) { mutableStateOf(false) }
    var permissionDenied by remember { mutableStateOf(false) }
    var exactAllowed by remember { mutableStateOf(ReminderAlarm.hasExactPermission(context)) }
    LifecycleResumeEffect(context) {
        exactAllowed = ReminderAlarm.hasExactPermission(context)
        permissionDenied = !NotificationManagerCompat.from(context).areNotificationsEnabled()
        onPauseOrDispose { }
    }
    var now by remember { mutableStateOf(ZonedDateTime.now()) }
    val scope = rememberCoroutineScope()
    val writes = remember(owner) { Mutex() }
    fun change(value: EatingWindow) {
        window = value
        scope.launch { writes.withLock { withContext(Dispatchers.IO) { container.eatingWindow.save(owner, value) } } }
    }
    LaunchedEffect(Unit) { while (true) { now = ZonedDateTime.now(); delay(1000) } }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permissionDenied = !granted
        change(window.copy(reminders = granted))
    }
    fun chooseTime() {
        timePickerOpen = true
    }
    val scrollState = rememberScrollState()
    val navBottom = com.healthdiary.app.ui.components.navigationBarBottomInset()
    com.healthdiary.app.ui.components.SubPageGlassScroll(
        title = "轻断食",
        onBack = { navController.popBackStack() },
        scrollState = scrollState,
        actions = {
            IconButton(onClick = { settingsOpen = true }) { Icon(EaseIcons.Tune, "提醒与设置") }
        }
    ) { topInset ->
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val clockSize = (maxHeight - topInset - 246.dp).coerceIn(210.dp, 320.dp)
            Column(Modifier.fillMaxSize().verticalScroll(scrollState).padding(start = 20.dp, top = topInset, end = 20.dp, bottom = 16.dp + navBottom),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        EatingClock(window, now, eatingColor, fastingColor, Modifier.width(clockSize))
                        Row(horizontalArrangement = Arrangement.spacedBy(22.dp), verticalAlignment = Alignment.CenterVertically) {
                            ClockLegend(fastingColor, "空腹 ${24-window.eatingHours}小时")
                            ClockLegend(eatingColor, "进食 ${window.eatingHours}小时")
                        }
                        Spacer(Modifier.height(18.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = .065f))
                        Row(Modifier.fillMaxWidth().clickable(onClickLabel = "调整进食时间") { chooseTime() }
                            .padding(top = 17.dp, bottom = 4.dp, start = 6.dp, end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("开始进食", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(EatingWindow.hm(window.startMinute), fontSize = 24.sp,
                                    fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium)
                            }
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                Text("结束进食${if (window.endMinute < window.startMinute) " · 次日" else ""}",
                                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(EatingWindow.hm(window.endMinute), fontSize = 24.sp,
                                    fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                Button(onClick = { change(window.copy(enabled = !window.enabled)) },
                    modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = if (window.enabled)
                        MaterialTheme.colorScheme.onSurface.copy(alpha = .07f) else eatingColor,
                        contentColor = if (window.enabled) colors.onSurface else colors.onPrimary)) {
                    Icon(if(window.enabled) EaseIcons.Pause else EaseIcons.PlayArrow, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (window.enabled) "暂停" else "开始", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                }
                Text("每天自动循环", modifier = Modifier.padding(top = 10.dp, bottom = 14.dp), fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .7f))
            }
        }
    }
    if (timePickerOpen) TimePickerSheet(
        initial = EatingWindow.hm(window.startMinute),
        onConfirm = { time ->
            val (hour, minute) = parseHhmm(time)
            change(window.copy(startMinute = hour * 60 + minute))
            timePickerOpen = false
        },
        onDismiss = { timePickerOpen = false }
    )
    if (settingsOpen) com.healthdiary.app.ui.components.EaseAlertDialog(onDismissRequest = { settingsOpen = false }, title = { Text("提醒与设置") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("时间安排", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(12, 10, 8).forEach { hours ->
                        AppChip(label = "${24-hours}:$hours", selected = window.eatingHours == hours,
                            onClick = { change(window.copy(eatingHours = hours)) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("开始与结束提醒", modifier = Modifier.weight(1f))
                    Switch(checked = window.reminders, modifier = Modifier.semantics { contentDescription = "窗口提醒开关" },
                        onCheckedChange = { enabled ->
                            if (!enabled) change(window.copy(reminders = false))
                            else if (Build.VERSION.SDK_INT >= 33 && androidx.core.content.ContextCompat.checkSelfPermission(
                                    context, Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
                                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            else {
                                permissionDenied = !NotificationManagerCompat.from(context).areNotificationsEnabled()
                                change(window.copy(reminders = true))
                            }
                        })
                }
                if (window.reminders || permissionDenied) {
                    Text(when {
                        permissionDenied -> "通知未开启。"
                        !exactAllowed -> "允许精确闹钟后，休眠时也可以按设定时间提醒。"
                        else -> "已启用准时提醒。锁屏显示可在系统通知设置中调整。"
                    }, style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (Build.VERSION.SDK_INT >= 31 && !exactAllowed) TextButton(onClick = {
                            runCatching { context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                Uri.fromParts("package", context.packageName, null))) }
                        }) { Text("允许精确闹钟") }
                        TextButton(onClick = { context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)) }) { Text("通知设置") }
                    }
                }
                Text("时间盘显示的是计划时段 身体不适请及时进食并暂停 正常饮水、吃够每餐", style = MaterialTheme.typography.bodySmall)
                Text("未成年人、孕哺期、体重过低或有进食障碍者不建议使用；糖尿病、使用降糖药或有其他疾病者 先咨询医生",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }, confirmButton = { TextButton(onClick = { settingsOpen = false }) { Text("完成") } })
}

@Composable
private fun ClockLegend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(Modifier.size(7.dp)) { drawCircle(color) }
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Daily schedule on a quiet 24-hour dial; the small marker shows local wall time. */
@Composable
private fun EatingClock(
    window: EatingWindow,
    now: ZonedDateTime,
    eatingColor: Color,
    fastingColor: Color,
    modifier: Modifier = Modifier
) {
    val status = window.status(now)
    val accent = if (status.eating) eatingColor else fastingColor
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    val face = MaterialTheme.colorScheme.background
    val seconds = status.remainingSeconds
    val countdown = String.format(Locale.ROOT, "%02d:%02d:%02d", seconds / 3600, seconds % 3600 / 60, seconds % 60)
    val label = if (!window.enabled) "准备开始" else if (status.eating) "进食中" else "空腹中"
    BoxWithConstraints(modifier.aspectRatio(1f).semantics(mergeDescendants = true) {
        contentDescription = "24小时时间盘，进食${EatingWindow.hm(window.startMinute)}到${EatingWindow.hm(window.endMinute)}，$label"
    }, contentAlignment = Alignment.Center) {
        val numberSize = (maxWidth.value * .135f).coerceIn(28f, 40f).sp
        Canvas(Modifier.fillMaxSize()) {
            val radius = size.minDimension * .424f
            val middle = center
            val stroke = size.minDimension * .029f
            fun point(angle: Double, r: Float) = Offset(middle.x+cos(angle).toFloat()*r, middle.y+sin(angle).toFloat()*r)
            drawCircle(Brush.radialGradient(listOf(face, fastingColor.copy(alpha = .035f)), center, radius), radius-stroke, middle)
            drawCircle(ink.copy(alpha = .045f), radius+stroke*1.65f, middle, style = Stroke(.65.dp.toPx()))
            drawCircle(fastingColor.copy(alpha = .16f), radius, middle, style = Stroke(stroke))
            drawArc(Brush.sweepGradient(listOf(eatingColor.copy(alpha = .72f), eatingColor, eatingColor.copy(alpha = .72f)),middle),
                window.startMinute / 1440f * 360 - 90 + 1.5f, window.eatingHours / 24f * 360 - 3,
                false, Offset(middle.x-radius,middle.y-radius), Size(radius*2,radius*2), style = Stroke(stroke, cap = StrokeCap.Round))
            for (tick in 0..47) {
                val angle=tick/48.0*Math.PI*2-Math.PI/2
                val major=tick%6==0
                drawLine(ink.copy(alpha=if(major) .28f else .11f),point(angle,radius-stroke*1.8f),
                    point(angle,radius-stroke*(if(major) 2.65f else 2.25f)),.75.dp.toPx(),StrokeCap.Round)
            }
            val paint=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                this.color=android.graphics.Color.argb(145,(ink.red*255).toInt(),(ink.green*255).toInt(),(ink.blue*255).toInt())
                textSize=10.sp.toPx();textAlign=android.graphics.Paint.Align.CENTER
                typeface=android.graphics.Typeface.create("sans-serif",android.graphics.Typeface.NORMAL)
            }
            for(hour in listOf(0,6,12,18)) {
                val p=point(hour/24.0*Math.PI*2-Math.PI/2,radius-stroke*4.1f)
                drawContext.canvas.nativeCanvas.drawText(if(hour==0) "24" else hour.toString(),p.x,p.y-(paint.ascent()+paint.descent())/2,paint)
            }
            if(window.enabled) {
                val angle=(now.hour*60+now.minute+now.second/60f)/1440f*Math.PI*2-Math.PI/2
                val p=point(angle,radius)
                drawCircle(face,stroke*.95f,p)
                drawCircle(accent,stroke*.6f,p)
                drawCircle(face,stroke*.2f,p)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(shape = RoundedCornerShape(20.dp), color = if(window.enabled) accent.copy(alpha=.09f) else ink.copy(alpha=.055f)) {
                Text(label, modifier=Modifier.padding(horizontal=10.dp,vertical=4.dp),fontSize=11.sp,
                    fontWeight=FontWeight.Medium,color=if(window.enabled) accent else ink)
            }
            Text(if(window.enabled) countdown else String.format(Locale.ROOT,"%02d:00:00",24-window.eatingHours),
                fontSize=numberSize,fontWeight=FontWeight.Medium,fontFamily=FontFamily.SansSerif,letterSpacing=(-.8).sp,
                modifier=Modifier.padding(top=11.dp,bottom=5.dp),style=MaterialTheme.typography.headlineLarge.copy(fontFeatureSettings="tnum"))
            Text(if(!window.enabled) "计划空腹时长" else if(status.eating) "距离进食结束" else "距离开始进食",
                fontSize=10.sp,color=ink.copy(alpha=.75f))
        }
    }
}
