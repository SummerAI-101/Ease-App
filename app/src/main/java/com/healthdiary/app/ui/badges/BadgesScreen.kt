package com.healthdiary.app.ui.badges

import com.healthdiary.app.ui.components.EaseActivityDots
import com.healthdiary.app.ui.components.EaseLazyVerticalGrid as LazyVerticalGrid
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.components.*
import com.healthdiary.app.util.DateUtils
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BadgesScreen(container: AppContainer, navController: NavController) {
    val vm: BadgesViewModel = viewModel { BadgesViewModel(container.repository, container.settingsStore) }
    val progress by vm.progress.collectAsStateWithLifecycle()
    val loading by vm.loading.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()

    // ---- 佩戴列表：**有序、数量不限** ----
    //
    // 拖动的顺序先落在 `localWorn`（这一帧就按新顺序画），松手才写 DataStore。
    // 和「常用工具」的拖动同一套做法：写库失败只影响「下次进来还在不在」，
    // 不影响这一次拖动，所以不在失败时回滚。
    val storedWorn by container.settingsStore.wornBadgeIds
        .collectAsStateWithLifecycle(initialValue = emptyList())
    var localWorn by remember { mutableStateOf<List<String>?>(null) }
    val wornIds = localWorn ?: storedWorn
    val wornBadges = wornIds.mapNotNull { id -> BadgeCatalog.all.firstOrNull { it.id == id } }
    val drag = rememberWornBadgeDrag()

    val seen by container.settingsStore.badgeAlbumSeen.collectAsStateWithLifecycle(initialValue = null)
    val collectedIds = remember(progress, seen) {
        BadgeCatalog.collectedIds(progress, seen?.second.orEmpty())
    }
    val scope = rememberCoroutineScope()
    fun saveWorn(ids: List<String>) {
        localWorn = ids
        scope.launch { container.settingsStore.setWornBadgeIds(ids) }
    }
    val motion = rememberMotionEnabled()
    val haptic = LocalHapticFeedback.current
    var selected by remember { mutableStateOf<Badge?>(null) }
    val dates by vm.dates.collectAsStateWithLifecycle()
    val achievedOn = selected?.let { dates[it.id] }
    var flipped by remember { mutableStateOf<String?>(null) }

    var celebrating by remember { mutableStateOf(false) }
    val reveal = remember { Animatable(1f) }
    LaunchedEffect(Unit) { vm.refresh() }
    LaunchedEffect(progress, loading, seen) {
        val known = seen ?: return@LaunchedEffect
        if (loading || error != null) return@LaunchedEffect
        val earned = BadgeCatalog.all.filter { it.unlockedIn(progress) }.map { it.id }.toSet()
        if (known.first) {
            val fresh = BadgeCatalog.all.lastOrNull { it.id in earned && it.id !in known.second }
            if (fresh != null) { selected = fresh; celebrating = true }
        }
        if (!known.first || earned.any { it !in known.second }) {
            container.settingsStore.setBadgeAlbumSeen(known.second + earned)
        }
    }
    LaunchedEffect(selected) {

        if (celebrating && selected != null) {
            if (motion) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                reveal.snapTo(.78f)
                reveal.animateTo(1f, tween(420))
            } else reveal.snapTo(1f)
        } else reveal.snapTo(1f)
    }
    val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    val navBottom = com.healthdiary.app.ui.components.navigationBarBottomInset()
    com.healthdiary.app.ui.components.SubPageGlassScroll(
        title = "成就收藏册",
        onBack = { navController.popBackStack() },
        gridState = gridState
    ) { topInset ->
        when {
            loading -> Unit
            error != null -> Column(Modifier.padding(start = 20.dp, top = topInset, end = 20.dp, bottom = 20.dp)) {
                Text(error.orEmpty()); TextButton(onClick = vm::refresh) { Text("重新读取") }
            }
            else -> LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Adaptive(96.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, top = topInset, end = 20.dp, bottom = 24.dp + navBottom),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // ---- 已佩戴 + 已收藏统计同行排布（不再单独占上方一整行空间）----
                item(key = "worn_section", span = { GridItemSpan(maxLineSpan) }) {
                    WornBadgeSection(
                        badges = wornBadges,
                        collectedCount = collectedIds.size,
                        totalCount = BadgeCatalog.all.size,
                        drag = drag,
                        onDraft = { localWorn = it },
                        onCommit = { saveWorn(wornIds) },
                        onClickBadge = { b -> celebrating = false; selected = b }
                    )
                }

                BadgeCatalog.grouped.forEach { (group, badges) ->
                        item(key = "group_" + group.name, span = { GridItemSpan(maxLineSpan) }) {
                            Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(group.label, style = MaterialTheme.typography.titleMedium)
                                Text("${badges.count { it.id in collectedIds }} / ${badges.size}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        items(badges, key = { it.id }) { badge ->
                            val earned = badge.id in collectedIds
                            val onBack = flipped == badge.id
                            val angle by androidx.compose.animation.core.animateFloatAsState(
                                if (onBack) 180f else 0f,
                                if (motion) androidx.compose.animation.core.spring(dampingRatio = .69f, stiffness = 155f)
                                else androidx.compose.animation.core.snap(), label = "badgeFlip")
                            val tint = badge.theme.ink
                            val colors = MaterialTheme.colorScheme
                            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.fillMaxWidth().height(108.dp).clickable(onClickLabel = "翻转徽章") {
                                    if (motion) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    flipped = if (onBack) null else badge.id
                                }.graphicsLayer {
                                    val lift = kotlin.math.sin(Math.toRadians(angle.toDouble())).toFloat()
                                    cameraDistance = 16f * density
                                    rotationY = angle
                                    rotationZ = lift * (if (BadgeCatalog.indexOf(badge) % 2 == 0) 7f else -7f)
                                    translationY = -10.dp.toPx() * lift
                                    scaleX = 1f + .12f * lift
                                    scaleY = scaleX
                                }, contentAlignment = Alignment.Center) {
                                    if (angle < 90f) BadgeArt(badge, BadgeTier.FULL, 94.dp,
                                        ink = if (earned) tint else tint.copy(alpha = .4f))
                                    else Box(Modifier.fillMaxSize().graphicsLayer { rotationY = 180f },
                                        contentAlignment = Alignment.Center) {
                                        androidx.compose.foundation.Image(
                                            androidx.compose.ui.res.painterResource(badge.stampRes), null,
                                            Modifier.size(104.dp).graphicsLayer { scaleX = -1f },
                                            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(tint.copy(alpha = .24f)))
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            BadgeArt(badge, BadgeTier.SIMPLE, 36.dp)
                                            Text(badge.description, style = MaterialTheme.typography.labelSmall, maxLines = 2,
                                                textAlign = TextAlign.Center)
                                            val left = (badge.threshold - badge.progressIn(progress)).coerceAtLeast(0)
                                            Text(if (earned) dates[badge.id] ?: "日期未记录"
                                                else when (badge.theme) {
                                                    BadgeTheme.WEIGHT -> "还差 ${left / 10f} kg"
                                                    BadgeTheme.TOTAL, BadgeTheme.STREAK, BadgeTheme.WEEK5, BadgeTheme.WATER -> "还差 $left 天"
                                                    else -> "还差 $left 次"
                                                }, style = MaterialTheme.typography.labelMedium,
                                                color = colors.onSurface, modifier = Modifier
                                                    .background(colors.surface.copy(alpha = .92f), RoundedCornerShape(8.dp))
                                                    .padding(horizontal = 5.dp, vertical = 2.dp))
                                        }
                                    }
                                }
                                Text(if (badge.id in wornIds) "✦ " + badge.name else badge.name,
                                    style = MaterialTheme.typography.labelLarge, maxLines = 2, textAlign = TextAlign.Center,
                                    color = if (badge.id in wornIds) colors.primary else colors.onSurface,
                                    modifier = Modifier.fillMaxWidth().clickable { celebrating = false; selected = badge }
                                        .padding(vertical = 8.dp))
                            }
                        }
                }
            }
        }
    }
    selected?.let { badge ->
        val earned = badge.id in collectedIds
        val isWorn = badge.id in wornIds
        AppBottomSheet(onDismiss = { selected = null; celebrating = false }, scrollable = true) {
            SheetHeader(if (celebrating) "收下一份坚持" else badge.name, { selected = null })
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp)) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    BadgeArt(badge, BadgeTier.FULL, 144.dp, modifier = Modifier.graphicsLayer {
                        scaleX = reveal.value; scaleY = reveal.value; alpha = if (celebrating) reveal.value else 1f
                    }, ink = if (earned) badge.theme.ink else badge.theme.ink.copy(alpha = .4f))
                }
                Spacer(Modifier.height(16.dp))
                Text(badge.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp))
                Text(if (!earned) if (badge.theme == BadgeTheme.WEIGHT) "当前进度 ${badge.progressIn(progress)/10f} / ${badge.threshold/10} kg" else "当前进度 " + badge.progressIn(progress) + " / " + badge.threshold
                    else achievedOn?.let { "获得于 " + DateUtils.display(it) } ?: "已获得 · 原记录未保存首次获得日期",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 14.dp))
                if (!earned) LinearProgressIndicator(progress = { badge.ratioIn(progress) }, modifier = Modifier.fillMaxWidth())
                else {
                    // ⚠️ 这里**不再有「头像角 / 昵称旁 / 头像框」三个位置**。
                    // 2026-10-14 起佩戴徽章是**一个有序列表、数量不限**，
                    // 「戴在哪儿」这个概念没了——顺序本身就说明了位置。
                    // 所以这里只剩一个「戴上 / 摘下」的开关，**点了不关面板**：
                    // 用户往往要连着戴好几枚，每戴一枚就把他弹回列表会很烦。
                    Text("佩戴", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "可以同时佩戴多枚 · 想戴几枚都行。顺序在「成就收藏册」顶部长按拖动调整",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp, bottom = 10.dp)
                    )
                    EasePrimaryButton(
                        label = if (isWorn) "摘下这枚" else "戴上这枚",
                        onClick = { saveWorn(if (isWorn) wornIds - badge.id else wornIds + badge.id) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}

/**
 * 「我的佩戴」预览浮层（从个人空间点头像旁的徽章区进来）。
 *
 * 现在是**有序列表**：数量不限，按佩戴顺序排，超出宽度自动折行。
 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun WornBadgePreview(worn: List<String>, onDismiss: () -> Unit, onManage: () -> Unit) {
    val badges = worn.mapNotNull { id -> BadgeCatalog.all.firstOrNull { it.id == id } }
    AppBottomSheet(onDismiss = onDismiss, scrollable = true) {
        SheetHeader("我的佩戴", onDismiss)
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            if (badges.isEmpty()) {
                Text(
                    "还没有佩戴徽章 · 去收藏册里挑几枚戴上",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            } else {
                androidx.compose.foundation.layout.FlowRow(
                    Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    badges.forEach { b ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            BadgeArt(b, BadgeTier.FULL, 64.dp)
                            Text(b.name, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
            }
        }
        EasePrimaryButton("管理佩戴", onManage, Modifier.fillMaxWidth().padding(horizontal = 20.dp))
        Spacer(Modifier.height(24.dp))
    }
}
