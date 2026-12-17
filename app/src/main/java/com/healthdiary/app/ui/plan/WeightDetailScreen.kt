package com.healthdiary.app.ui.plan

import com.healthdiary.app.ui.components.EaseIcon as Icon
import android.app.Activity
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.components.*
import com.healthdiary.app.ui.components.rememberEnterProgressState
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.ui.theme.LocalGlassTheme
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * 面板底部为了让开手势条而额外留出的一段。**实测值**（和热量透视同一档）。
 */
private val BottomClearance = 20.dp

/**
 * **减重详情**：点首页「减重进度」升起的面板。
 *
 * ## 为什么和「热量透视」长得一模一样
 *
 * 两者是同一类东西——「从底部升起、头部固定、中段能滚、底部按钮钉住」的详情面板。
 * 用户在一个 App 里见过一次之后，第二次不该再学一遍。所以这里的结构、
 * 圆角、拖动条、模糊、动画时长、底部安全区**全部照搬 `CalorieDetailScreen`**：
 *
 * - `Dialog` 目的页（底下保留首页那一层，能看出这是压上来的一层）；
 * - 顶部 20dp 拖动条，下滑 60dp 关闭；
 * - 中段 `Box(weight(1f))` 独立滚动，**底部按钮在滚动区外面**；
 * - 底部安全区从 **Activity 的 decorView** 读（Dialog 窗口里 `navigationBarsPadding()`
 *   读到的是 0，这个坑热量透视那次踩过）。
 *
 * ## 数据
 *
 * 和首页那张卡、和「体重变化」页**读同一份** `WeightDetail`（`WeightDetailViewModel`）：
 * 初始 = 最早一条记录、当前 = 最新一条、目标 = 档案。三处不各自算一遍，
 * 所以新增 / 修改 / 删除体重之后三个地方必然同时变，不需要用户退出重进。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeightDetailScreen(container: AppContainer, navController: NavController) {
    com.healthdiary.app.ui.theme.WallpaperOverlay { WeightDetailScreenContent(container, navController) }
}

@Composable
private fun WeightDetailScreenContent(container: AppContainer, navController: NavController) {
    val vm: WeightDetailViewModel = viewModel { WeightDetailViewModel(container) }
    val s by vm.state.collectAsStateWithLifecycle()
    val records by remember(container) { container.repository.bodyDao.observeAll() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val readOnly by container.readOnly.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    // 记录一变就重算「当前体重」——删掉最新一条之后，当前要落回上一条，
    // 不能还停在刚删掉的那个数上
    LaunchedEffect(records) { vm.load() }

    var range by rememberSaveable { mutableStateOf(WeightTrendRange.WEEK) }
    var recordOpen by remember { mutableStateOf(false) }
    var deletingRecord by remember { mutableStateOf<com.healthdiary.app.data.entity.BodyRecordEntity?>(null) }

    val today = LocalDate.now()
    val from = range.startDate(today)
    val through = today.toString()
    val points = remember(records, from, through) {
        records.filter { it.date in (from ?: "0000-01-01")..through }
            .distinctBy { it.date }
            .map { it.date to it.weightKg }
            .sortedBy { it.first }
    }

    // ---------- 面板外壳（照搬热量透视） ----------
    val motion = rememberMotionEnabled()
    val phase = remember { Animatable(if (motion) 0f else 1f) }
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }
    val context = LocalContext.current

    val dark = com.healthdiary.app.ui.theme.LocalDarkTheme.current
    val dialogWindow = (LocalView.current.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
    EdgeToEdgeDialogWindow(
        lightStatusBars = !dark,
        lightNavigationBars = !dark,
        dimBehind = false,
        clearWindowAnimations = true
    )
    fun activity(c: android.content.Context): Activity? = when (c) {
        is Activity -> c
        is android.content.ContextWrapper -> activity(c.baseContext)
        else -> null
    }
    val backgroundView = remember(context) { activity(context)?.window?.decorView }
    val lowRam = remember(context) {
        (context.getSystemService(android.content.Context.ACTIVITY_SERVICE) as? android.app.ActivityManager)?.isLowRamDevice == true
    }
    val blurSupported = Build.VERSION.SDK_INT >= 31 && !lowRam && motion
    // 浮起曲线：需求给的 cubic-bezier(0.22, 1.15, 0.36, 1) —— 末段那一下轻微过冲
    // 就是「轻盈地弹上来」的来源。400ms，**不做回弹振荡**（0.94→1 的位移很小，
    // 再弹就该晕了）。关闭走的是短促的 180ms 线性收尾，不重复这条曲线。
    val riseEasing = androidx.compose.animation.core.CubicBezierEasing(0.22f, 1.15f, 0.36f, 1f)
    LaunchedEffect(motion) { if (!closing) { if (motion) phase.animateTo(1f, tween(400, easing = riseEasing)) else phase.snapTo(1f) } }
    DisposableEffect(backgroundView) {
        onDispose { if (Build.VERSION.SDK_INT >= 31) backgroundView?.setRenderEffect(null) }
    }
    SideEffect {
        if (Build.VERSION.SDK_INT >= 31) {
            val radius = if (blurSupported) phase.value * 26f else 0f
            backgroundView?.setRenderEffect(
                if (radius > .1f) RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP) else null
            )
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

    // 入场时间轴：标题/体重 → 变化与进度条 → 折线图 → 最近记录，逐段错开。
    // identity = Unit：**只在进这一页时播一次**，滚动、切区间都不重播
    // （重播的话每划一下内容就闪一次，比不做动画还难受）。
    val enter = rememberEnterProgressState(Unit)

    val c = MaterialTheme.colorScheme
    val tokens = com.healthdiary.app.ui.theme.LocalEaseTokens.current
    val navBottom = rememberDialogSystemBarInsets().calculateBottomPadding()
    val maxHeight = LocalConfiguration.current.screenHeightDp.dp * .82f
    val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val sheetSurface = tokens.overlay.fill.copy(alpha = if (dark) 0.96f else 0.95f)

    Box(Modifier.fillMaxSize()) {
        // 和热量透视同一档：背景有真实模糊，纱只是轻轻压一层
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .08f * phase.value)).clickable { dismiss() })
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(max = maxHeight)
                .graphicsLayer {
                    alpha = phase.value.coerceIn(0f, 1f)
                    translationY = (1f - phase.value) * 96.dp.toPx()
                }
                .detailSheetSurface(sheetShape, sheetSurface, dark)
        ) {
            // ================= 区域 A：拖动条 + 标题 + 右上「完整趋势」 =================
            var drag by remember { mutableFloatStateOf(0f) }
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                Box(
                    Modifier.fillMaxWidth().height(24.dp).pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragStart = { drag = 0f }, onDragCancel = { drag = 0f },
                            onDragEnd = { if (drag > 60.dp.toPx()) dismiss(); drag = 0f },
                            onVerticalDrag = { change, delta -> change.consume(); drag += delta }
                        )
                    },
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.size(36.dp, 4.dp).clip(RoundedCornerShape(50)).background(c.outlineVariant))
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .enterStagger(enter, index = 0, riseDp = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "减重详情", fontSize = 22.sp, fontWeight = FontWeight.SemiBold
                    )
                    // 「查看完整趋势」移至标题右侧轻量胶囊，视觉更顺手且不挤占底部主操作区
                    // 同样必须先 popBackStack 再 navigate，避免关闭动画迟到弹出新页
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(c.primary.copy(alpha = if (dark) 0.16f else 0.09f))
                            .clickable {
                                if (!closing) {
                                    closing = true
                                    navController.popBackStack()
                                    navController.navigate(Routes.WEIGHT_CHANGE) { launchSingleTop = true }
                                }
                            }
                            .padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            "完整趋势",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = c.primary
                        )
                        Icon(
                            EaseIcons.KeyboardArrowRight,
                            contentDescription = null,
                            tint = c.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
            }

            // ================= 区域 B：可滚动内容 + 底部柔雾悬浮胶囊主按钮 =================
            Box(Modifier.fillMaxWidth().weight(1f)) {
                Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)
                ) {
                    // ---- 当前体重（入场第 1 段）----
                    Column(Modifier.enterStagger(enter, index = 1, riseDp = 12.dp)) {
                    Text(
                        s.latestRecord?.let { "最近记录 · " + DateUtils.display(it.date, it.timeHhmm) } ?: "还没有记录",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            if (s.currentWeight > 0f) Format.weight(s.currentWeight) else "—",
                            fontSize = 40.sp, fontWeight = FontWeight.SemiBold
                        )
                        Text(" kg", fontSize = 13.sp, color = c.onSurfaceVariant, modifier = Modifier.padding(bottom = 7.dp))
                    }
                    if (s.ready) {
                        Text(
                            // 如实说：减了就是「减少」，涨了就是「增加」
                            if (s.lost >= 0) "较初始体重变化 " + Format.weight(s.lost) + " kg"
                            else "较初始体重变化 +" + Format.weight(-s.lost) + " kg",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (s.lost > 0) c.primary else c.onSurfaceVariant
                        )
                    }

                    }   // ← 当前体重那段到此为止

                    Spacer(Modifier.height(14.dp))

                    WeightTrendRangePicker(range, { range = it }, from ?: points.firstOrNull()?.first,
                        if (from != null) through else points.lastOrNull()?.first)
                    Spacer(Modifier.height(8.dp))
                    WeightLineChart(
                        points,
                        Modifier.fillMaxWidth().heightIn(max = 180.dp),
                        lineColor = c.primary,
                        emptyText = "这个时间段还没有体重记录",
                        rangeIdentity = range,
                        interactive = true,
                        unit = " kg"
                    )
                    Spacer(Modifier.height(14.dp))

                    // ---- 进度概览 ----
                    val progress = s.progress
                    val grow by rememberIntroFloatState(target = progress, identity = Unit)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                        Text("进度", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant, modifier = Modifier.weight(1f))
                        Text("完成 " + (progress * 100).toInt() + "%", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { grow.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                        color = c.primary,
                        trackColor = c.surfaceVariant,
                        strokeCap = androidx.compose.ui.graphics.StrokeCap.Round,
                        gapSize = 0.dp,
                        drawStopIndicator = {}
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth()) {
                        MiniStat("初始", s.initialWeight, Modifier.weight(1f))
                        MiniStat("当前", s.currentWeight, Modifier.weight(1f), emphasized = true)
                        MiniStat("目标", s.targetWeight, Modifier.weight(1f))
                    }

                    Spacer(Modifier.height(16.dp))

                    // ---- 最近记录：点一条直接编辑（入场第 4 段）----
                    Column(Modifier.enterStagger(enter, index = 3, riseDp = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("最近记录", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        // 同样必须先 pop 面板再导航：面板是 dialog 路由，压在栈上，
                        // 不 pop 就导航的话它一直垫在下面，返回时会莫名回到这个面板
                        TextButton({
                            if (!closing) {
                                closing = true
                                navController.popBackStack()
                                navController.navigate(Routes.BODY) { launchSingleTop = true }
                            }
                        }) { Text("管理记录", fontSize = 12.sp) }
                    }
                    val recent = records.take(8)
                    if (recent.isEmpty()) {
                        Text(
                            "还没有记录 · 下面「记录体重」记一笔就行",
                            style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    } else {
                        val swipe = remember { RecordSwipeState() }
                        recent.forEachIndexed { i, r ->
                            key(r.id) {
                                RecordSwipeRow(
                                    key = r.id.toString(),
                                    state = swipe,
                                    onDelete = {
                                        if (readOnly) showCannotEdit() else deletingRecord = r
                                    }
                                ) {
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                // 先 pop 掉面板再导航，加 closing 防连点双弹
                                                if (!closing) {
                                                    closing = true
                                                    navController.popBackStack()
                                                    navController.navigate(Routes.BODY) { launchSingleTop = true }
                                                }
                                            }
                                            .padding(start = 8.dp, end = 2.dp, top = 7.dp, bottom = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(DateUtils.display(r.date, r.timeHhmm), fontSize = 13.sp, modifier = Modifier.weight(1f))
                                        Text(
                                            Format.weight(r.weightKg) + " kg",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = c.onSurfaceVariant
                                        )
                                        if (!readOnly) {
                                            Spacer(Modifier.width(4.dp))
                                            Box(
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .clip(CircleShape)
                                                    .clickable(role = Role.Button, onClickLabel = "删除这条记录") {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        deletingRecord = r
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    EaseIcons.DeleteOutline,
                                                    contentDescription = "删除",
                                                    tint = c.onSurfaceVariant.copy(alpha = 0.56f),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (i != recent.lastIndex) {
                                HorizontalDivider(thickness = 1.dp, color = c.outlineVariant.copy(alpha = .4f))
                            }
                        }
                    }
                    }   // ← 最近记录那段到此为止
                    // 留足底部滚动余量，确保最后一条记录可以完整滚出悬浮按钮上方
                    Spacer(Modifier.height(navBottom + 96.dp))
                }

                // 无硬分割线、无生硬底座：柔雾渐隐过渡 + 居中悬浮胶囊主按钮
                DetailSheetFloatingAction(
                    label = "记录体重",
                    surfaceColor = sheetSurface,
                    navBottom = navBottom,
                    onClick = { recordOpen = true }
                )
            }
        }
    }

    if (recordOpen) {
        QuickWeightSheet(container, DateUtils.today()) { recordOpen = false; vm.load() }
    }

    deletingRecord?.let { rec ->
        ConfirmDialog(
            title = "删除这条体重记录？",
            message = "${DateUtils.display(rec.date, rec.timeHhmm)} · ${Format.weight(rec.weightKg)} kg",
            confirmText = "删除",
            danger = true,
            onConfirm = {
                deletingRecord = null
                scope.launch {
                    runCatching { container.repository.deleteBody(rec) }
                        .onSuccess {
                            EaseToast.showSuccess("已删除")
                            vm.load()
                        }
                        .onFailure {
                            EaseToast.showError(it.message ?: "删除失败 · 请重试")
                        }
                }
            },
            onDismiss = { deletingRecord = null }
        )
    }
}

/**
 * 详情底部面板统一外壳：高纯净实感表面（彻底杜绝底部透出首页导航栏造成发脏发糊），
 * 顶部附 1dp 柔和顶光描边与轻盈投影。
 */
@Composable
internal fun Modifier.detailSheetSurface(
    shape: Shape,
    surfaceColor: Color,
    dark: Boolean
): Modifier = this
    .shadow(
        elevation = if (dark) 0.dp else 18.dp,
        shape = shape,
        clip = false,
        ambientColor = Color(0xFF1F2937).copy(alpha = 0.08f),
        spotColor = Color(0xFF1F2937).copy(alpha = 0.14f)
    )
    .clip(shape)
    .background(surfaceColor, shape)
    .border(
        width = 0.85.dp,
        brush = Brush.verticalGradient(
            0f to Color.White.copy(alpha = if (dark) 0.14f else 0.92f),
            0.18f to Color.White.copy(alpha = if (dark) 0.04f else 0.30f),
            1f to Color.Transparent
        ),
        shape = shape
    )

/**
 * 详情底部面板统一的「柔雾渐隐 + 悬浮胶囊主按钮」：
 * - 去掉硬分割线与厚重矩形底栏，让滚动内容在按钮背后自然柔化；
 * - 胶囊按钮采用克制内收比例（左右 32dp 留白 + 全圆角 + 轻柔主题色光影），悬浮在手势条上方。
 */
@Composable
internal fun BoxScope.DetailSheetFloatingAction(
    label: String,
    surfaceColor: Color,
    navBottom: Dp,
    onClick: () -> Unit,
    accent: Color = MaterialTheme.colorScheme.primary
) {
    val dark = com.healthdiary.app.ui.theme.LocalDarkTheme.current
    val motion = rememberMotionEnabled()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && motion) 0.965f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 560f),
        label = "detailFloatingCtaScale"
    )
    val foreground = if (accent == MaterialTheme.colorScheme.primary) MaterialTheme.colorScheme.onPrimary else Color.White
    val btnBrush = remember(accent, dark) {
        Brush.verticalGradient(
            0f to lerp(accent, Color.White, if (dark) 0.06f else 0.10f),
            1f to accent
        )
    }

    Box(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0f to surfaceColor.copy(alpha = 0f),
                    0.34f to surfaceColor.copy(alpha = 0.86f),
                    0.68f to surfaceColor,
                    1f to surfaceColor
                )
            )
            .padding(
                start = 32.dp,
                end = 32.dp,
                top = 26.dp,
                bottom = navBottom + 18.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 316.dp)
                .fillMaxWidth()
                .height(48.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .shadow(
                    elevation = if (dark) 8.dp else 12.dp,
                    shape = CircleShape,
                    clip = false,
                    ambientColor = accent.copy(alpha = if (dark) 0.30f else 0.24f),
                    spotColor = accent.copy(alpha = if (dark) 0.36f else 0.30f)
                )
                .clip(CircleShape)
                .background(btnBrush, CircleShape)
                .border(
                    width = 0.7.dp,
                    brush = Brush.verticalGradient(
                        0f to Color.White.copy(alpha = 0.32f),
                        1f to Color.White.copy(alpha = 0.04f)
                    ),
                    shape = CircleShape
                )
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = foreground,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.3.sp
            )
        }
    }
}

/** 「初始 / 当前 / 目标」一小格 */
@Composable
private fun MiniStat(label: String, value: Float, modifier: Modifier = Modifier, emphasized: Boolean = false) {
    val c = MaterialTheme.colorScheme
    Column(modifier, horizontalAlignment = if (emphasized) Alignment.CenterHorizontally else Alignment.Start) {
        Text(
            if (value > 0f) Format.weight(value) else "--",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (emphasized) FontWeight.SemiBold else FontWeight.Normal,
            color = if (emphasized) c.primary else c.onSurface
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
    }
}
