package com.healthdiary.app.ui.profile


import com.healthdiary.app.ui.navigation.openTool
import com.healthdiary.app.ui.components.collectAsRetainedStateWithLifecycle
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.EaseToolbarButton

import com.healthdiary.app.ui.icons.EaseIcons

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.theme.SkinAvatar
import com.healthdiary.app.ui.theme.LocalMemberSkin
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import com.healthdiary.app.ui.icons.EaseGlyph
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.components.ScrollingGlassHeader
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.data.BodyMetrics
import com.healthdiary.app.data.entity.ProfileEntity
import com.healthdiary.app.ui.badges.Badge
import com.healthdiary.app.ui.badges.BadgeArt
import com.healthdiary.app.ui.badges.BadgeCatalog
import com.healthdiary.app.ui.badges.BadgeTier
import com.healthdiary.app.ui.badges.BadgesViewModel
import com.healthdiary.app.ui.components.SectionTitle
import com.healthdiary.app.ui.components.UnreadBadge
import com.healthdiary.app.ui.components.EaseToast
import androidx.compose.ui.res.stringResource
import com.healthdiary.app.ui.components.SoftCard
import com.healthdiary.app.ui.navigation.QuickAddContext
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.util.Format
import com.healthdiary.app.ui.components.CardTone
import com.healthdiary.app.ui.components.EaseAlertDialog
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.animation.core.tween

@Composable
internal fun ProfileScreen(container: AppContainer, navController: NavController) {
    com.healthdiary.app.ui.theme.OpenWallpaperPage { ProfileScreenContent(container, navController) }
}
@Composable
private fun ProfileScreenContent(container: AppContainer, navController: NavController) {
    val vm: ProfileViewModel = viewModel { ProfileViewModel(container) }
    val profile by vm.profile.collectAsStateWithLifecycle()
    val metrics by vm.metrics.collectAsStateWithLifecycle()
    val streak by vm.streak.collectAsStateWithLifecycle()
    val todayLogged by vm.todayLogged.collectAsStateWithLifecycle()
    val checkInMessage by vm.checkInMessage.collectAsStateWithLifecycle()

    // 「我的」页没有日期概念：把底部「+」的记入日期重置回今天。
    // 不重置的话，用户从首页翻到 9/28 再切过来记一笔，会莫名记到 9/28。
    LaunchedEffect(Unit) { QuickAddContext.date.value = DateUtils.today() }

    // 昵称与佩戴徽章（本机 DataStore，与账号体系无关）
    //

    // 拿 `""` / `false` 兜底的话，冷启动首帧已登录用户会先看见**「未登录」+ 默认头像**，
    // 下一帧才跳成自己的昵称和头像 —— 这是这一页最扎眼的一处闪烁。
    val nickname by container.settingsStore.nickname.collectAsRetainedStateWithLifecycle(initialValue = null)
    // 佩戴中的徽章：**有序 id 列表**，数量不限（2026-10-14 从「三个固定位置」改过来）
    val wornBadgeIds by container.settingsStore.wornBadgeIds
        .collectAsRetainedStateWithLifecycle(initialValue = emptyList())
    var showWornBadgePreview by remember { mutableStateOf(false) }
    var showHeightRecords by rememberSaveable { mutableStateOf(false) }

    // 昵称变色：攒够徽章才解锁。复用徽章那套进度聚合，不另算一份口径

    // 是否已登录云端账号：决定昵称/头像能不能改。null = 还没读出来（见上面昵称那段）

    val buddyUnread = 0

    val nicknameColorId by container.settingsStore.nicknameColor
        .collectAsRetainedStateWithLifecycle(initialValue = null)
    // 还没读出来时先不给颜色：昵称会短暂地以主题默认色出现，再跳成用户配的渐变色
    val nicknameColor = nicknameColorId?.let { NicknameColor.fromId(it) }

    // 打卡成功提示；消息来自数据库写入后的结果
    LaunchedEffect(checkInMessage) {
        checkInMessage?.let {
            EaseToast.showSuccess(it)
            vm.clearCheckInMessage()
        }
    }

    val avatarPreview by container.avatarPreview.collectAsStateWithLifecycle()
    val avatarBmp = avatarPreview?.image
    val headerReady = nickname != null && avatarPreview != null
    val scope = rememberCoroutineScope()
    // 选图后先进裁剪页（头像模式：正方形裁剪 + 圆形预览），由裁剪页负责落盘
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            AvatarCropNav.uri = uri.toString()
            navController.navigate(Routes.AVATAR_CROP)
        }
    }

    // 抽屉里的「记录 / 更多记录 / 计划统计」是滚动到主列表区块，需要滚动状态
    val listState = rememberLazyListState()
    val recentNotes by vm.recentNotes.collectAsStateWithLifecycle()
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    // 抽屉条目顺序：本地状态优先——拖拽时立即生效，不等 DataStore 回环；
    // 否则每挪一格都要等一次读写往返，手感会顿。
    val storedShortcutIds by container.settingsStore.profileShortcutIds
        .collectAsRetainedStateWithLifecycle(initialValue = null)
    var localShortcutIds by remember { mutableStateOf<List<String>?>(null) }
    val shortcutIds = localShortcutIds ?: storedShortcutIds ?: DefaultShortcutIds
    val saveShortcuts: (List<String>) -> Unit = { ids ->
        localShortcutIds = ids
        scope.launch { container.settingsStore.setProfileShortcuts(ids) }
    }

    // 「所有工具」图标墙的内容：同样是「本地优先」，编辑后立刻重排，不等 DataStore 回环
    val toolPreferences by container.settingsStore.profileTools.collectAsRetainedStateWithLifecycle(initialValue = null)
    val storedToolsExpanded by container.settingsStore.toolsExpanded.collectAsRetainedStateWithLifecycle(initialValue = null)
    var localToolsExpanded by remember { mutableStateOf<Boolean?>(null) }
    val toolsReady = toolPreferences != null
    val storedToolIds = toolPreferences?.favorites
    LaunchedEffect(container) {
        try { container.settingsStore.ensureLifeToolEntrypoints(DefaultToolIds, NewFavoriteToolIds) }
        catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) { com.healthdiary.app.ui.components.EaseToast.showError("常用工具暂未更新 原设置已保留") }
    }
    var localToolIds by remember { mutableStateOf<List<String>?>(null) }
    val toolIds = localToolIds ?: storedToolIds ?: DefaultToolIds
    val saveTools: (List<String>) -> Unit = { ids ->
        localToolIds = ids
        scope.launch { container.settingsStore.setAllTools(ids) }
    }

    // 「我的」页分组里那几行的顺序。
    //
    // 三层回退：用户给这一页排过序 → 用他的；没排过 → 用统一顺序（`orderedToolIds`，
    // 也就是「所有工具」那套 + 目录顺序），**老用户升级后看到的顺序和之前完全一样**。
    val storedProfileOrder = toolPreferences?.order
    var localProfileOrder by remember { mutableStateOf<List<String>?>(null) }
    val profileOrderIds = localProfileOrder ?: storedProfileOrder
    val saveProfileOrder: (List<String>) -> Unit = { ids ->
        // 顺序：**先改本地**（这一帧界面就按新顺序画），再异步落库。
        // 写库失败只影响「下次进来还在不在」，不影响这一次拖动 —— 所以不在这里回滚
        localProfileOrder = ids
        scope.launch { container.settingsStore.setProfileToolOrder(ids) }
    }
    // ⚠️ 放在这里而不是 LazyColumn 的 item 块里 —— 那块是 LazyListScope，**不是 @Composable**，
    // 里面不能调 `remember`
    val toolOrder = remember(toolIds, profileOrderIds) {
        // 我的页自己的顺序优先；不在里面的（新加的功能、或从没排过的）按统一顺序接在后面
        val unified = toolOrderIndex(toolIds)
        val profile = profileOrderIds.orEmpty().withIndex().associate { (i, id) -> id to i }
        ToolCatalog.associate { it.id to (profile[it.id] ?: (1000 + (unified[it.id] ?: 999))) }
    }
    // 已经被收进「所有工具」的 id：分组都按它摘掉那些行（同一个功能不在一页出现两次）
    val hiddenTools = toolIdSet(toolIds)
    // ---- 「我的」页排序：**默认看不到任何排序控件** ----
    // 长按任意一行即进入拖动（`ReorderDrag` 用的就是 `detectDragGesturesAfterLongPress`），
    // 松手即落库，点空白 / 返回自动回到普通浏览状态。
    val rowDrag = rememberReorderDrag(ProfileToolRowHeight)
    // 每一组一份本地顺序（拖动期间以它为准），松手后合并写回 DataStore
    val sectionIds = remember { mutableStateMapOf<String, SnapshotStateList<String>>() }
    var wasDragging by remember { mutableStateOf(false) }

    // 「我的」页里实际看得到的那几行，按「我的顺序 → 统一顺序」排好
    val orderedVisibleIds = remember(toolIds, profileOrderIds, hiddenTools) {
        val unified = toolOrderIndex(toolIds)
        val mine = profileOrderIds.orEmpty().withIndex().associate { (i, id) -> id to i }
        ToolCatalog.filter { it.section in GridSections && it.id !in hiddenTools }
            .sortedBy { mine[it.id] ?: (1000 + (unified[it.id] ?: 999)) }
            .map { it.id }
    }
    // ⚠️⚠️ 这里**只能按数据源的变化触发，绝不能把 `draggingId` 也当 key**。
    //
    // 2026-10-09 踩过的坑（用户报「拖完顺序不生效」）：两个 LaunchedEffect 都挂
    // `draggingId` 时，松手那一帧两者同时重启 —— 同步这个（声明在前）先跑，
    // 此刻 `orderedVisibleIds` 还是**旧顺序**（保存还没发生），于是它把 sectionIds
    // 整个盖回旧顺序；紧接着保存那个再把这份被盖过的旧顺序写进 DataStore。
    // 结果就是「拖了等于没拖」，而且连动画都会在松手瞬间弹回原位。
    //
    // 现在它只在**数据源真的变了**时跑（换日期、进/出图标墙、读回用户顺序），
    // 拖动期间由 sectionIds 说了算；松手后保存会同步更新 `localProfileOrder`，
    // 这一块再算出**同一份新顺序**，覆盖成一样的值，等于空操作。
    LaunchedEffect(orderedVisibleIds) {
        // 拖动中数据回流（比如另一处改了图标墙）不覆盖手指下的顺序，等松手后再说
        if (rowDrag.draggingId != null) return@LaunchedEffect
        GridSections.forEach { sec ->
            val ids = orderedVisibleIds.filter { id ->
                ToolCatalog.firstOrNull { it.id == id }?.section == sec
            }
            val list = sectionIds.getOrPut(sec.name) { mutableStateListOf() }
            if (list.toList() != ids) {
                list.clear()
                list.addAll(ids)
            }
        }
    }
    // 拖动结束（非空 → 空）就存一次。不「每移动一格存一次」：拖一次可能跨好几格，
    // 每格都写库既没必要，也让 DataStore 白白忙一场。
    // ⚠️ 存的是**拖动后 sectionIds 里的真实顺序**（onMove 已经就地改过它了），
    // 不是「列表下标」也不是显示名 —— 见 `ReorderDrag.handle` 的 id 语义。
    LaunchedEffect(rowDrag.draggingId) {
        if (rowDrag.draggingId != null) {
            wasDragging = true
        } else if (wasDragging) {
            wasDragging = false
            val known = ToolCatalog.mapTo(mutableSetOf()) { it.id }
            val newOrder = GridSections
                .flatMap { sec -> sectionIds[sec.name]?.toList().orEmpty() }
                // 清理无效 id（功能下线、目录改过），别把垃圾写进配置里
                .filter { it in known }
                .distinct()
            if (newOrder.isNotEmpty()) saveProfileOrder(newOrder)
        }
    }



    // 抽屉从右侧滑出：把外层布局方向临时设成 RTL，Material3 的「start 边」就落在右边。
    // 抽屉内容与主内容都各自还原成 LTR，否则内部布局会整体镜像（图标跑到右边）。
    // 左滑快捷入口已下线：手势关掉后没有别的入口能打开这个抽屉。
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = false,
        scrimColor = Color.Black.copy(alpha = 0.4f),
        drawerContent = {
            if (drawerState.currentValue != DrawerValue.Closed || drawerState.targetValue != DrawerValue.Closed) ProfileShortcutSheet(
                ids = shortcutIds,
                onIdsChange = { saveShortcuts(it) },
                onPick = { shortcut ->
                    // 先关抽屉再执行：跳页/滚动都发生在抽屉收起之后，避免动画打架
                    scope.launch {
                        drawerState.close()
                        when (shortcut) {
                            is RouteShortcut -> navController.openTool(container, shortcut.route)
                            is SectionShortcut -> listState.animateScrollToItem(shortcut.anchor)
                        }
                    }
                }
            )
        }
    ) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    Box(Modifier.fillMaxSize()) {
    ScrollingGlassHeader(
        state = listState,
        heading = {
            com.healthdiary.app.ui.components.PageHeading(
                "个人空间", "", Modifier.heightIn(min = 60.dp).padding(horizontal = 20.dp), compact = true
            ) {
                EaseToolbarButton(EaseIcons.Settings, "设置", { navController.navigate(Routes.SETTINGS) })
            }
        }
    ) { topInset ->
    // Restored scroll must not be measured against an incomplete tool list while DataStore reloads.
    // An initially shorter list clamps the saved position before the real rows arrive.
    if (headerReady && toolsReady && storedToolsExpanded != null && recentNotes != null) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        // 锚点导轨已换成侧滑抽屉，右侧不再需要留宽，恢复对称的 16dp
        // 底部 96dp：让开悬浮出导航栏的圆形「+」，最后一项不能被它压住
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = topInset, bottom = 16.dp + com.healthdiary.app.ui.components.LocalBottomGlassOverlap.current),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            com.healthdiary.app.ui.theme.WallpaperGroup { ProfileHeader(
                profile = profile,
                metrics = metrics,
                avatar = avatarBmp,
                nickname = nickname.orEmpty(),
                nicknameColor = nicknameColor,
                wornBadgeIds = wornBadgeIds,

                loading = !headerReady,
                onEditNickname = { navController.navigate(Routes.PROFILE_EDIT) },
                onPickAvatar = {
                    avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onHeight = { showHeightRecords = true },
                onBadges = { showWornBadgePreview = true },
                onWeight = { navController.navigate(Routes.WEIGHT_CHANGE) },
                onTarget = { navController.navigate(Routes.TARGET_WEIGHT) }
            ) }
        }

        item {
            ProfileCheckInStrip(
                streak, todayLogged,
                onOpen = { navController.navigate(Routes.BADGES) },
                onCheckIn = vm::checkInToday
            ) {
            }
        }

        // ⚠️ 已经被收进「所有工具」的功能，这里就不再出现——同一个功能在页面上出现两次
        // 正是页面显乱的主因。整组被摘空时连分组标题一起隐藏，不留空壳。

        // 分组内容全部来自 ToolCatalog —— 和「所有工具」的编辑弹层是**同一份清单**，
        // 加减功能只改那儿一处，两边自动一致。
        // 每组占 LazyColumn 的一个 item，顺序 = GridSections（ProfileSectionAnchor 的下标据此而定）
        item {
            // 图标墙：默认折叠，点标题才铺开。比一长串行更好扫，平时也不占地方
            if (toolsReady && storedToolsExpanded != null) AllToolsSection(
                ids = toolIds,
                navController = navController,
                onIdsChange = saveTools,
                expanded = localToolsExpanded ?: (storedToolsExpanded == true),
                onExpandedChange = { expanded ->
                    localToolsExpanded = expanded
                    scope.launch { container.settingsStore.setToolsExpanded(expanded) }
                }
            )
        }

        GridSections.forEach { section ->
            item(key = "section_" + section.name) {
                if (toolsReady) ProfileToolCollection(section, hiddenTools, toolOrder, navController, buddyUnread, container, recentNotes)
            }
        }



        item {
            // 隐私政策 / 使用条款已合并进「设置 → 帮助与关于」，不在这里占行。
            // 「设置」不进「所有工具」（ToolCatalog 里 inGrid = false）——它必须永远在固定位置可点。
            ToolSectionContent(
                container = container,
                section = ToolSection.SETTINGS,
                hidden = emptySet(),
                order = toolOrder,
                ids = null,          // 「设置」是固定入口，不参与排序
                drag = rowDrag,
                navController = navController
            )
        }


    }

    }
    }
        if (showWornBadgePreview) com.healthdiary.app.ui.badges.WornBadgePreview(wornBadgeIds, onDismiss = { showWornBadgePreview = false }, onManage = { showWornBadgePreview = false; navController.navigate(Routes.BADGES) })
        if (showHeightRecords) ProfileHeightSheet(container, metrics.heightCm) { showHeightRecords = false }
    }
    }
    }
    }
}

/**
 * 分组：标题放在卡片**外面**上方。
 * 行式卡片的内边距只有 `vertical = 4.dp`，标题塞进去会被挤扁，所以标题不进卡片。
 */
/**
 * 一个分组的内容：从 [ToolCatalog] 里挑出属于该组、且没被「所有工具」摘走的行。
 *
 * 被摘掉的行不渲染，分隔线按**剩下的行**重排（所以不能写成「每行后面跟一条线」）——
 * 整组都被摘空时连标题一起隐藏，页面上不留一个空壳分组。
 */
@Composable
private fun ToolSectionContent(
    container: AppContainer,
    section: ToolSection,
    hidden: Set<String>,
    /** 工具顺序：`我的页自己的顺序 → 统一顺序`。不在表里的（理论不会有）排到最后 */
    order: Map<String, Int>,
    /** 这一组**当前显示顺序**的本地副本（拖动时由它说了算）；null = 还没同步过来 */
    ids: SnapshotStateList<String>?,
    drag: ReorderDrag,
    navController: NavController,
    /** 这一行右侧的未读小胶囊。目前只有「我的搭子」用得上 */
    badgeOf: (String) -> Int = { 0 }
) {
    val fallback = ToolCatalog.filter { it.section == section && it.id !in hidden }
        .sortedBy { order[it.id] ?: Int.MAX_VALUE }
        .map { it.id }
    val ordered = ids?.toList()?.takeIf { it.isNotEmpty() } ?: fallback
    val tools = ordered.mapNotNull { id -> toolById(id)?.takeIf { it.id !in hidden } }
    if (tools.isEmpty()) return
    ProfileSection(section.title) {
        tools.forEachIndexed { index, tool ->
            if (index > 0) MenuDivider()
            // ⚠️ 拖拽的 indexOf / size / onMove 全部读**同一个 SnapshotStateList 实例**，
            // 不能捕获某次组合时的快照：pointerInput 的 key 不变时协程不会重启，
            // 拿旧快照算下标会越拖越乱（见 ReorderDrag 的注释）
            val handle = ids?.let { list ->
                drag.handle(
                    id = tool.id,
                    indexOf = { list.indexOf(tool.id) },
                    size = { list.size },
                    onMove = { from, to -> if (from in list.indices) list.add(to, list.removeAt(from)) }
                )
            } ?: Modifier
            ToolRow(
                tool = tool,
                badge = badgeOf(tool.id),
                dragging = drag.isDragging(tool.id),
                dragModifier = handle
            ) { navController.openTool(container, tool.route) }
        }
    }
}

@Composable
private fun ProfileSection(title: String, content: @Composable () -> Unit) {
    Column {
        SectionTitle(title)
        Spacer(Modifier.height(5.dp))
        SoftCard(tone = CardTone.Blue, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) { content() }
    }
}

@Composable
private fun MenuDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.surfaceVariant,
        thickness = 1.dp,
        modifier = Modifier.padding(horizontal = 12.dp)
    )
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun ProfileHeader(
    profile: ProfileEntity?,
    metrics: BodyMetrics,
    avatar: ImageBitmap?,
    nickname: String,
    /** null = 昵称变色还没读出来，先用主题默认色 */
    nicknameColor: NicknameColor?,
    wornBadgeIds: List<String>,
    loading: Boolean,
    onEditNickname: () -> Unit,
    onPickAvatar: () -> Unit,
    onHeight: () -> Unit,
    onBadges: () -> Unit,
    onWeight: () -> Unit,
    onTarget: () -> Unit
) {
    // 点头像 → 先放大看清现在用的是哪张，再决定换不换。
    // 不把「更换头像」直接摆在卡片上：那是每次看到都会占一行、却很少点的东西。
    var showAvatarDialog by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            SkinAvatar(avatar, 54.dp, Modifier.clickable(enabled = !loading) {
                showAvatarDialog = true
            })
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.heightIn(min = 30.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (loading) "" else nickname.ifBlank { "个人档案" },
                    style = nicknameColor?.brush?.takeIf { com.healthdiary.app.ui.theme.LocalCustomWallpaper.current == null }
                        ?.let { MaterialTheme.typography.titleMedium.copy(brush = it) } ?: MaterialTheme.typography.titleMedium,
                    color = when {
                        com.healthdiary.app.ui.theme.LocalCustomWallpaper.current != null -> MaterialTheme.colorScheme.onSurface
                        nicknameColor?.brush != null -> Color.Unspecified
                        nicknameColor != null -> nicknameColor.color
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                        .clickable(enabled = !loading, onClickLabel = "打开个人档案", onClick = onEditNickname))
                }
                val worn = wornBadgeIds.mapNotNull { badgeById(it) }
                if (worn.isNotEmpty()) FlowRow(Modifier.fillMaxWidth().clickable(onClick = onBadges),
                    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    worn.forEach { BadgeArt(it, BadgeTier.WORN, 24.dp) }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .45f))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HeaderMetric(if (metrics.heightCm > 0f) Format.num(metrics.heightCm, 0) else "—", "cm", "身高", Modifier.weight(1f), onHeight)
            HeaderMetric(if (metrics.weightKg > 0f) Format.weight(metrics.weightKg) else "—", "kg", "体重", Modifier.weight(1f), onWeight)
            HeaderMetric(profile?.targetWeightKg?.takeIf { it > 0f }?.let { Format.weight(it) } ?: "—", "kg", "目标体重", Modifier.weight(1f), onTarget)
        }
    }

    if (showAvatarDialog) {
        EaseAlertDialog(
            onDismissRequest = { showAvatarDialog = false },
            title = { Text("更换头像？") },
            text = {
                Column(
                    Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // 放大来看：小圆头像看不出裁切位置对不对，换之前先确认一下
                    SkinAvatar(avatar, 180.dp)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showAvatarDialog = false
                    onPickAvatar()
                }) { Text("从相册选择") }
            },
            dismissButton = {
                TextButton(onClick = { showAvatarDialog = false }) { Text("取消") }
            }
        )
    }
}

/** 徽章 id → 徽章；未佩戴或找不到返回 null */
private fun badgeById(id: String?): Badge? =
    id?.takeIf { it.isNotEmpty() }?.let { want -> BadgeCatalog.all.firstOrNull { it.id == want } }

/** 头像上的徽章小挂饰：圆形底色 + 图标 */
@Composable
private fun BadgeChip(icon: EaseGlyph, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(20.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(12.dp))
    }
}

/** 头部关键数据：数值（标题字重）+ 单位 + 标签 */
@Composable
private fun HeaderMetric(value: String, unit: String, label: String, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        com.healthdiary.app.ui.components.MetricValue(value, unit, style = MaterialTheme.typography.titleMedium)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * 分组里的一行。
 *
 * 图标 / 名称 / 配色全部来自 [ToolDef]——「所有工具」图标墙用的是同一条定义，
 * 只是那边画成格子。这也是为什么编辑弹层里能看到彩色的图标：它们本来就是同一份。
 */
/**
 * 「我的」页一行工具的高度。**实测值**：真机上相邻两行标题间隔 56dp（密度 3.75 → 210px），
 * 和「所有工具」编辑弹层的行高一致。拖拽换算「走了几格」靠它，改行内边距必须同步改这里。
 */
private val ProfileToolRowHeight = 56.dp

@Composable
private fun ToolRow(
    tool: ToolDef,
    badge: Int = 0,
    /** 正在被拖动。只做「轻微抬起」的反馈：放大一点点 + 一层浅投影 */
    dragging: Boolean = false,
    /** 长按拖拽的手势修饰符（挂在这一行上，没有单独的手柄图标） */
    dragModifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    if (com.healthdiary.app.ui.theme.LocalOpenWallpaper.current && !com.healthdiary.app.ui.theme.LocalWallpaperGroup.current) {
        com.healthdiary.app.ui.theme.OpenWallpaperRegion { ToolRow(tool, badge, dragging, dragModifier, onClick) }
        return
    }
    val lift by animateDpAsState(if (dragging) 6.dp else 0.dp, tween(140), label = "toolRowLift")
    val scale by animateFloatAsState(if (dragging) 1.02f else 1f, tween(140), label = "toolRowScale")
    // 淡色底 + 同色图标：底色是强调色的 14%，够分辨又不至于把整页从「单一蓝」拽成彩虹
    Row(
        Modifier
            .fillMaxWidth()
            .zIndex(if (dragging) 1f else 0f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationY = -lift.toPx()
            }
            // ⚠️ 顺序要紧：拖动在前、clickable 在后。长按之后拖动会消费掉事件，
            // 于是不会误触发跳转；普通点按则原样落到 clickable 上（功能照常打得开）
            .then(dragModifier)
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        com.healthdiary.app.ui.components.IconBadge(tool.icon, tool.accent, size = 38.dp, corner = 12.dp, iconSize = 20.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(tool.labelRes), style = MaterialTheme.typography.bodyLarge)
            Text(
                tool.sub,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        // 未读胶囊挂在箭头左边：它属于「这一行有什么新的」，不该顶到最右边
        UnreadBadge(badge)
        if (badge > 0) Spacer(Modifier.width(8.dp))
        Icon(
            EaseIcons.KeyboardArrowRight,
            null,
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(20.dp)
        )
    }
}

