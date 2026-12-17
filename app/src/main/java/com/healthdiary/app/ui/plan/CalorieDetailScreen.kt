package com.healthdiary.app.ui.plan

import com.healthdiary.app.ui.components.EaseText as Text

import android.app.Activity
import android.os.Build
import android.graphics.RenderEffect
import android.graphics.Shader
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.components.*
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.ui.navigation.navigateToRecordPage
import com.healthdiary.app.ui.diet.DietNavigation
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.map

/**
 * 面板底部为了让开与手势条而额外留出的一段。**实测值**，不是设计稿上的数 ——
 * 见 `bottomInsetDp` 那段注释。改小会让按钮压到手势条，改大只是多一点空白。
 */
private val BottomClearance = 20.dp

/** Dialog destination keeps the real previous page visible below the animated glass panel. */
@Composable
fun CalorieDetailScreen(container: AppContainer, navController: NavController, date: String) {
    com.healthdiary.app.ui.theme.WallpaperOverlay { CalorieDetailScreenContent(container, navController, date) }
}

@Composable
private fun CalorieDetailScreenContent(container: AppContainer, navController: NavController, date: String) {
    val vm: CalorieDetailViewModel = viewModel { CalorieDetailViewModel(container, date) }
    val state by vm.state.collectAsStateWithLifecycle()
    val year = remember(date) { date.take(4) }
    val coverageFlow = remember(container, year) {
        container.repository.foodRecordDao.observeByRange(year + "-01-01", year + "-12-31").map { records ->
            records.map { it.date }.toSet().groupingBy { it.take(7) }.eachCount()
        }
    }
    val coverage by coverageFlow.collectAsStateWithLifecycle(initialValue = null)
    val motion = rememberMotionEnabled()
    val phase = remember { Animatable(if (motion) 0f else 1f) }
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }
    val dark = com.healthdiary.app.ui.theme.LocalDarkTheme.current
    EdgeToEdgeDialogWindow(
        lightStatusBars = !dark,
        lightNavigationBars = !dark,
        dimBehind = false,
        clearWindowAnimations = true
    )
    val context = LocalContext.current
    fun activity(c: android.content.Context): Activity? = when (c) {
        is Activity -> c
        is android.content.ContextWrapper -> activity(c.baseContext)
        else -> null
    }
    val backgroundView = remember(context) { activity(context)?.window?.decorView }
    val lowRam = remember(context) { (context.getSystemService(android.content.Context.ACTIVITY_SERVICE) as? android.app.ActivityManager)?.isLowRamDevice == true }
    val blurSupported = Build.VERSION.SDK_INT >= 31 && !lowRam && motion
    LaunchedEffect(motion) { if (!closing) { if (motion) phase.animateTo(1f, tween(360)) else phase.snapTo(1f) } }
    DisposableEffect(backgroundView) {
        onDispose { if (Build.VERSION.SDK_INT >= 31) backgroundView?.setRenderEffect(null) }
    }
    SideEffect {
        if (Build.VERSION.SDK_INT >= 31) {
            val radius = if (blurSupported) phase.value * 26f else 0f
            backgroundView?.setRenderEffect(if (radius > .1f) RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP) else null)
        }
    }
    fun dismiss() {
        if (!closing) {
            closing = true
            scope.launch {
                if (motion) phase.animateTo(0f, tween(180))
                navController.popBackStack()
            }
        }
    }
    BackHandler { dismiss() }
    val c = MaterialTheme.colorScheme
    val tokens = com.healthdiary.app.ui.theme.LocalEaseTokens.current
    val navBottom = rememberDialogSystemBarInsets().calculateBottomPadding()
    val maxHeight = LocalConfiguration.current.screenHeightDp.dp * .88f
    val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val sheetSurface = tokens.overlay.fill.copy(alpha = if (dark) 0.96f else 0.95f)
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .08f * phase.value)).clickable { dismiss() })
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().heightIn(max = maxHeight).graphicsLayer {
                alpha = phase.value.coerceIn(0f, 1f)
                translationY = (1f - phase.value) * 96.dp.toPx()
            }.detailSheetSurface(sheetShape, sheetSurface, dark)
        ) {
            // ================= 区域 A：顶部标题 =================
            var drag by remember { mutableFloatStateOf(0f) }
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                Box(Modifier.fillMaxWidth().height(24.dp).pointerInput(Unit) {
                    detectVerticalDragGestures(onDragStart = { drag = 0f }, onDragCancel = { drag = 0f },
                        onDragEnd = { if (drag > 60.dp.toPx()) dismiss(); drag = 0f },
                        onVerticalDrag = { change, delta -> change.consume(); drag += delta })
                }, contentAlignment = Alignment.Center) {
                    Box(Modifier.size(36.dp, 4.dp).clip(RoundedCornerShape(50)).background(c.outlineVariant))
                }
                Text("能量明细", fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                Text(DateUtils.display(date), fontSize = 12.sp, color = c.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
            }

            // ================= 区域 B：可滚动中段 =================
            // `Box(weight(1f))` 吃掉 A / C 之外的全部高度，滚动**发生在这个盒子里**，
            // 所以内容再长也不会顶到下面的操作区，两者物理上不可能重叠。
            Box(Modifier.fillMaxWidth().weight(1f)) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
            ) {
                val s = state
                if (s == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                else if (!s.ready) {
                    Text("完善身高、体重与年龄后 就能查看当天热量组成", style = MaterialTheme.typography.bodyMedium)
                    EasePrimaryButton("完善个人档案", { navController.popBackStack(); navController.navigate(Routes.PROFILE_EDIT) }, Modifier.fillMaxWidth().padding(top = 12.dp))
                } else {
                    val e = s.energy
                    // 缺口大数
                    com.healthdiary.app.ui.components.MetricValue(Format.kcal(kotlin.math.abs(e.gap)), "kcal",
                        style = MaterialTheme.typography.displaySmall)
                    Text(if (e.gap >= 0) "实际热量缺口" else "实际热量盈余", fontSize = 12.sp, color = c.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))

                    // ---- 四项组成：**单行紧凑**（名称左、数值右），行间一条极细分隔线 ----
                    // 上一版每项是「标签 + 说明」两行、行距 8dp，四行就把一屏吃掉了。
                    // 说明照旧保留（口径必须写清楚），只是压到 11sp 挂在标签下面一行。
                    val lines = listOf(
                        Triple("基础代谢", e.bmr, "按现有档案估算"),
                        Triple("全天活动消耗", e.dailyActivityKcal, if (e.dailyFromRecord) "含专项运动 · 不重复相加" else "日常活动估算加专项运动"),
                        Triple("全天总消耗", e.expenditure, "基础代谢加全天活动"),
                        Triple("已摄入", e.intakeKcal, "来自当天饮食记录")
                    )
                    lines.forEachIndexed { i, (label, value, hint) ->
                        Column(Modifier.fillMaxWidth()) {
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 46.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        label,
                                        fontSize = 14.sp,
                                        // 「全天总消耗」是这一组里的结论行，加粗把它从三个分项里拎出来
                                        fontWeight = if (label == "全天总消耗") FontWeight.SemiBold else FontWeight.Normal
                                    )
                                    Text(hint, fontSize = 11.sp, color = c.onSurfaceVariant, modifier = Modifier.padding(top = 1.dp))
                                }
                                Text(
                                    Format.kcal(value) + " kcal",
                                    fontSize = 14.sp,
                                    fontWeight = if (label == "全天总消耗") FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                            // 最后一行不画线：下面紧跟着「目标摄入」那一块，多一条线会像把两段切开
                            if (i < lines.lastIndex) {
                                HorizontalDivider(thickness = 1.dp, color = c.outlineVariant.copy(alpha = .45f))
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // ---- 目标摄入 / 还可摄入：同一行双列 ----
                    Row(Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text("目标摄入", fontSize = 12.sp, color = c.onSurfaceVariant)
                            Spacer(Modifier.height(3.dp))
                            Text(Format.kcal(e.targetIntake) + " kcal", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.primary)
                        }
                        Column(Modifier.weight(1f)) {
                            Text("还可摄入", fontSize = 12.sp, color = c.onSurfaceVariant)
                            Spacer(Modifier.height(3.dp))
                            Text(Format.kcal(e.targetIntake - e.intakeKcal) + " kcal", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.primary)
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }

                // ---- 12 个月记录覆盖 ----
                // 上移：标题的上间距从 12 收到 8，说明文字的下间距从 12 收到 8。
                // 配合上面四行数据从「两行 8dp 行距」压成「单行 50dp」，整块整体上提了约 90dp
                Text(year + "年记录覆盖", fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 8.dp))
                Text("填充表示有饮食记录的天数占比 · 空月不填充", fontSize = 11.sp,
                    color = c.onSurfaceVariant, modifier = Modifier.padding(top = 3.dp, bottom = 8.dp))
                repeat(3) { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(4) { col ->
                            val index = row * 4 + col
                            val month = year + "-" + (index + 1).toString().padStart(2, '0') + "-01"
                            val count = coverage?.get(month.take(7)) ?: 0
                            val fill = remember { Animatable(0f) }
                            LaunchedEffect(count, coverage != null, motion) {
                                if (coverage != null) {
                                    if (motion) { delay(index * 64L); fill.animateTo(count.toFloat() / DateUtils.daysInMonth(month), tween(320, easing = androidx.compose.animation.core.CubicBezierEasing(.34f, 1.18f, .64f, 1f))) }
                                    else fill.snapTo(count.toFloat() / DateUtils.daysInMonth(month))
                                }
                            }
                            Box(Modifier.weight(1f).height(60.dp).clip(RoundedCornerShape(12.dp))
                                .background(c.primary.copy(alpha = .045f)).clickable {
                                    if (!closing) {
                                        closing = true
                                        com.healthdiary.app.ui.calendar.FoodCalendarNavigation.pendingMonth = month
                                        navController.popBackStack()
                                        navController.navigate(Routes.STICKER_CALENDAR) { launchSingleTop = true }
                                    }
                                }) {
                                // 填充高度 = 当月「有饮食记录的天数 ÷ 该月天数」，真数据，不是装饰
                                Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(fill.value.coerceIn(0f, 1f)).background(c.primary.copy(alpha = .16f)))
                                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text((index + 1).toString() + "月", fontSize = 13.sp)
                                    Spacer(Modifier.height(2.dp))
                                    Text(if (coverage == null) "读取中" else if (count == 0) "暂无记录" else count.toString() + "天",
                                        fontSize = 11.sp, color = c.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Spacer(Modifier.height(navBottom + 96.dp))
            }   // ← 滚动内容到此为止

            // 无硬分割线、无生硬底座：柔雾渐隐过渡 + 居中悬浮胶囊主按钮
            DetailSheetFloatingAction(
                label = "去饮食页记一笔",
                surfaceColor = sheetSurface,
                navBottom = navBottom,
                onClick = {
                    if (!closing) {
                        closing = true
                        DietNavigation.pendingDate.value = date
                        navController.popBackStack()
                        navController.navigateToRecordPage(Routes.DIET)
                    }
                }
            )
            }   // ← 区域 B（Box）到此为止
        }
    }
}
