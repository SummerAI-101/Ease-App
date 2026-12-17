@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.healthdiary.app.ui.life

import com.healthdiary.app.ui.components.EaseActivityDots
import android.content.Intent
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.healthdiary.app.ui.components.EaseIcon as Icon
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import com.healthdiary.app.ui.components.EasePrimaryButton
import com.healthdiary.app.ui.components.EaseSecondaryButton
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.SheetHeader
import com.healthdiary.app.ui.icons.EaseGlyph
import com.healthdiary.app.ui.icons.EaseIcons
import kotlinx.coroutines.*

private data class WidgetTabMeta(
    val kind: String,
    val title: String,
    val sizeBadge: String,
    val subtitle: String,
    val icon: EaseGlyph
)

@Composable
internal fun LifeWidgetsScreen(store: LifeStore, openDays: () -> Unit) {
    val changes by LifeStore.changes.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val design = remember(changes) { widgetDesign(store) }
    var days by remember { mutableStateOf(emptyList<ImportantDay>()) }
    var failed by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<String?>(null) }
    var previewKind by rememberSaveable { mutableStateOf("life") }

    val tabs = remember {
        listOf(
            WidgetTabMeta("life", "生活快捷", "4×2 宽卡", "一键记饮食、喝水、运动与心情", EaseIcons.AutoAwesome),
            WidgetTabMeta("agenda", contentWidgetNames["agenda"] ?: "今日行程", "2×2 方卡", "桌面直看今日待办与时间安排", EaseIcons.EventNote),
            WidgetTabMeta("food", contentWidgetNames["food"] ?: "饮食记录", "2×2 方卡", "随时掌握今日热量摄入与餐食", EaseIcons.Restaurant),
            WidgetTabMeta("exercise", contentWidgetNames["exercise"] ?: "运动记录", "2×2 方卡", "追踪今日运动消耗与活力状态", EaseIcons.DirectionsRun),
            WidgetTabMeta("ai", contentWidgetNames["ai"] ?: "AI助手", "4×2 宽卡", "桌面直达小易，随时记录或提问", EaseIcons.SkinChat),
            WidgetTabMeta("day", "重要日子", "3×2 纪念卡", "将倒数或纪念日放上主屏幕", EaseIcons.ImportantDays)
        )
    }
    val currentTab = tabs.firstOrNull { it.kind == previewKind } ?: tabs.first()

    LaunchedEffect(changes) {
        try {
            days = withContext(Dispatchers.IO) { store.days() }
            failed = false
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed = true
        }
    }

    val topInset = com.healthdiary.app.ui.components.LocalGlassHeaderTopInset.current
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, top = topInset, end = 20.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. 横向可滚动组件分类胶囊栏
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tabs.forEach { tab ->
                    val active = tab.kind == previewKind
                    Row(
                        Modifier
                            .clip(CircleShape)
                            .background(if (active) colors.primary else colors.surfaceContainerLow)
                            .border(
                                width = 0.8.dp,
                                color = if (active) colors.primary else colors.outlineVariant.copy(alpha = 0.45f),
                                shape = CircleShape
                            )
                            .clickable { previewKind = tab.kind }
                            .padding(horizontal = 13.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            tab.icon,
                            null,
                            Modifier.size(15.dp),
                            tint = if (active) colors.onPrimary else colors.onSurfaceVariant
                        )
                        Text(
                            tab.title,
                            fontSize = 13.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (active) colors.onPrimary else colors.onSurface
                        )
                    }
                }
            }
        }

        // 2. 主题色卡（直观色圆点 + 名称）
        item {
            val designSwatches = listOf(
                Triple(0, "经典蓝", Color(0xFFEAF2FD) to Color(0xFF4B83D8)),
                Triple(1, "暖木橙", Color(0xFFFDF2E7) to Color(0xFFDF7E43)),
                Triple(2, "森系绿", Color(0xFFEBF6F0) to Color(0xFF448E6D))
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "组件配色风格",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurfaceVariant
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    designSwatches.forEach { (idx, label, pair) ->
                        val active = design == idx
                        Row(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) colors.primaryContainer.copy(alpha = 0.55f) else colors.surfaceContainerLow)
                                .border(
                                    width = if (active) 1.5.dp else 0.8.dp,
                                    color = if (active) colors.primary else colors.outlineVariant.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    scope.lifeJob {
                                        withContext(Dispatchers.IO) {
                                            store.preference("widget_design", idx)
                                            LifeCompanion.refresh(context)
                                        }
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally)
                        ) {
                            Box(
                                Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(pair.first)
                                    .border(2.dp, pair.second, CircleShape)
                            )
                            Text(
                                label,
                                fontSize = 12.5.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (active) colors.primary else colors.onSurface
                            )
                        }
                    }
                }
            }
        }

        // 3. 预览舞台与操作区
        if (previewKind != "day") {
            item {
                WidgetStageCard(
                    title = currentTab.title,
                    sizeBadge = currentTab.sizeBadge,
                    subtitle = currentTab.subtitle,
                    kind = previewKind,
                    store = store,
                    day = null,
                    actionLabel = "配置并添加到桌面",
                    onAction = { selected = previewKind }
                )
            }
        } else {
            if (failed) item { LifeHint("日子暂不可用，原文件已保留") }
            if (days.isEmpty() && !failed) {
                item {
                    WidgetStageCard(
                        title = "重要日子卡片",
                        sizeBadge = "3×2 纪念卡",
                        subtitle = "先添加一个纪念日或倒计时 再放到主屏幕",
                        kind = "day",
                        store = store,
                        day = null,
                        actionLabel = "去添加重要日子",
                        onAction = openDays
                    )
                }
            }
            items(days, key = { it.id }) { day ->
                val (cap, dist) = day.caption()
                WidgetStageCard(
                    title = day.title.ifBlank { "重要日子" },
                    sizeBadge = if (dist == 0L) cap else "$cap $dist 天",
                    subtitle = dayDateLabel(day),
                    kind = "day",
                    store = store,
                    day = day,
                    actionLabel = "添加到桌面",
                    onAction = { selected = day.id }
                )
            }
        }
    }

    selected?.let { id ->
        val day = days.firstOrNull { it.id == id }
        if (id == "life" || id in contentWidgetNames || day != null) {
            WidgetAddSheet(if (day != null) "day" else id, store, day) { selected = null }
        }
    }
}

@Composable
private fun WidgetStageCard(
    title: String,
    sizeBadge: String,
    subtitle: String,
    kind: String,
    store: LifeStore,
    day: ImportantDay?,
    actionLabel: String,
    onAction: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val stageBg = Brush.verticalGradient(
        listOf(
            colors.primary.copy(alpha = 0.08f),
            colors.tertiary.copy(alpha = 0.06f),
            colors.surfaceContainerLow
        )
    )
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(colors.surfaceContainerLow)
            .border(0.8.dp, colors.outlineVariant.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            Spacer(Modifier.width(8.dp))
            Surface(shape = CircleShape, color = colors.primary.copy(alpha = 0.12f)) {
                Text(
                    sizeBadge,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.primary
                )
            }
        }

        // 模拟手机主屏预览舞台
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(stageBg)
                .padding(horizontal = 14.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            val previewMod = if (kind == "life" || kind == "ai") {
                Modifier.fillMaxWidth()
            } else {
                Modifier.widthIn(max = 220.dp).fillMaxWidth()
            }
            Box(previewMod) {
                WidgetPreview(kind, store, day)
            }
        }

        EasePrimaryButton(
            label = actionLabel,
            onClick = onAction,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun WidgetPreview(kind: String, store: LifeStore, day: ImportantDay?) {
    val context = LocalContext.current
    val changes by LifeStore.changes.collectAsState()
    var views by remember(kind, day) { mutableStateOf<RemoteViews?>(null) }
    var failed by remember(kind, day) { mutableStateOf(false) }
    LaunchedEffect(kind, day, changes) {
        try {
            views = withContext(Dispatchers.IO) {
                when (kind) {
                    "day" -> ImportantDayWidget.views(context, store, day)
                    "life" -> LifeWidget.views(context)
                    else -> ContentWidgets.views(context, kind)
                }
            }
            failed = false
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed = true
        }
    }
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(
                when (kind) {
                    "day" -> 240f / 170f
                    "life", "ai" -> 320f / 150f
                    else -> 1f
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        val loaded = views
        if (loaded != null) key(loaded) {
            AndroidView(
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        addView(loaded.apply(ctx, this))
                        fun disable(view: android.view.View) {
                            view.setOnClickListener(null)
                            if (view is android.view.ViewGroup) for (i in 0 until view.childCount) disable(view.getChildAt(i))
                        }
                        disable(this)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        } else if (failed) Text("预览暂不可用 仍可从桌面添加", style = MaterialTheme.typography.bodySmall)
        else EaseActivityDots(Modifier.size(22.dp))
    }
}

@Composable
internal fun WidgetAddSheet(kind: String, store: LifeStore, day: ImportantDay?, dismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val change by WidgetPins.changes.collectAsState()
    var resume by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf("idle") }
    var supported by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var showGuide by remember { mutableStateOf(false) }

    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) resume++ }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(change, resume, kind, day?.id) {
        supported = WidgetPins.supported(context)
        status = withContext(Dispatchers.IO) { runCatching { WidgetPins.reconcile(context, kind, day?.id.orEmpty()) }.getOrDefault("failed") }
    }

    val title = when {
        kind == "day" -> "把「${day?.title?.ifBlank { "重要日子" } ?: "重要日子"}」放到桌面"
        kind == "life" -> "添加生活快捷小组件"
        else -> "添加${contentWidgetNames[kind]}小组件"
    }

    com.healthdiary.app.ui.components.AppBottomSheet(onDismiss = { if (!busy) dismiss() }, scrollable = true) {
        SheetHeader(title, { if (!busy) dismiss() })
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(14.dp),
                contentAlignment = Alignment.Center
            ) {
                val previewMod = if (kind == "life" || kind == "ai") Modifier.fillMaxWidth() else Modifier.widthIn(max = 210.dp).fillMaxWidth()
                Box(previewMod) { WidgetPreview(kind, store, day) }
            }

            WidgetAppearanceControls(kind, store, day)

            val message = when {
                status == "placed" -> "已添加到桌面"
                status == "removed" -> "已从桌面移除"
                !supported || status == "unsupported" -> "当前桌面需手动添加小组件"
                status == "failed" -> "添加失败"
                status == "requested" -> "等待桌面确认"
                else -> null
            }
            if (message != null) Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            ) {
                Text(
                    message,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (supported) {
                EasePrimaryButton(
                    label = if (busy) "正在准备…" else if (status == "placed") "再添加一张" else if (status == "requested" || status == "failed") "重试添加到桌面" else "一键添加到桌面",
                    onClick = {
                        scope.lifeJob {
                            busy = true
                            try {
                                WidgetPins.request(context, kind, day)
                                resume++
                            } finally { busy = false }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy
                )
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                EaseSecondaryButton(
                    onClick = { showGuide = !showGuide },
                    modifier = Modifier.weight(1f)
                ) { Text(if (showGuide) "收起手动步骤" else "如何手动添加") }
                EaseSecondaryButton(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_MAIN)
                                    .addCategory(Intent.CATEGORY_HOME)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) { Text("前往桌面") }
            }

            AnimatedVisibility(visible = showGuide) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Text(
                        "1. 长按手机桌面空白处\n2. 点击「小组件 / 小部件 / 服务卡片」\n3. 找到 Ease，选择「${if (kind == "day") "重要日子" else if (kind == "life") "生活快捷" else contentWidgetNames[kind]}」拖放到桌面",
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
