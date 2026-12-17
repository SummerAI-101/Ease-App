package com.healthdiary.app.ui.profile

import com.healthdiary.app.ui.icons.EaseIcons

import androidx.annotation.StringRes
import com.healthdiary.app.R
import androidx.compose.foundation.background
import com.healthdiary.app.ui.components.drawerSurfaceColor
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import com.healthdiary.app.ui.icons.EaseGlyph
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.healthdiary.app.ui.components.EaseAlertDialog

/** 抽屉里的一条快捷入口：要么跳到功能页，要么滚动到「我的」页的某个区块 */
internal sealed interface Shortcut {
    val id: String
    /** 显示名。**存资源 id**——跟语言走（接口属性不能标 @StringRes，注解放在实现类上） */
    val labelRes: Int
    val icon: EaseGlyph
}

/** 跳到某个功能页 */
internal data class RouteShortcut(
    override val id: String,
    override val labelRes: Int,
    override val icon: EaseGlyph,
    val route: String
) : Shortcut

/**
 * 滚动到「我的」页主列表的某个区块，[anchor] 是 LazyColumn 的 item 下标。
 * 下标与 [ProfileScreen] 里 item 的书写顺序一一对应，**改动那边的 item 顺序必须同步这里**。
 */
internal data class SectionShortcut(
    override val id: String,
    override val labelRes: Int,
    override val icon: EaseGlyph,
    val anchor: Int
) : Shortcut

/**
 * 「我的」页 LazyColumn 的 item 下标。
 *
 * 顺序是：0 档案卡 / 1 连续打卡 / 2..3 两个功能分组 / 4 所有工具 / 5 设置 / 6 页脚。
 * ⚠️ 分组那两个数字由 [GridSections] 的顺序和条数决定，改动那边必须同步这里。
 */
internal object ProfileSectionAnchor {
    const val RECORD = 3        // GridSections[0]
    const val PLAN_STATS = 4    // GridSections[1]
}

/**
 * 按 id 从 [ToolCatalog] 取一条跳页快捷入口。
 *
 * 抽屉里的跳页项**不另存一份名称/图标**：同一个功能在抽屉里叫「身体数据」、
 * 在分组里叫别的，是最难查的一类不一致。抽屉要收哪些功能仍然是它自己定的
 * （它还额外有「记录 / 更多记录 / 计划统计」三个滚动锚点）。
 */
private fun toolShortcut(id: String): RouteShortcut {
    val tool = requireNotNull(toolById(id)) { "ShortcutCatalog 引用了 ToolCatalog 里没有的 $id" }
    return RouteShortcut(tool.id, tool.labelRes, tool.icon, tool.route)
}

/** 全部可选快捷入口。用户"添加"时就是从这份目录里挑还没加过的 */
internal val ShortcutCatalog: List<Shortcut> = listOf(
    toolShortcut("plan"),
    toolShortcut("expenses"),
    toolShortcut("body"),
    toolShortcut("water"),
    SectionShortcut("sec_record", R.string.shortcut_section_record, EaseIcons.EventNote, ProfileSectionAnchor.RECORD),
    // 「更多记录」那一组已经撤掉（并入「记录」），这里不再给锚点。
    // 老用户抽屉里存着的 sec_more_record 会在 mapNotNull 那一步被丢掉，不会留个死条目
    SectionShortcut("sec_plan_stats", R.string.shortcut_section_plan_stats, EaseIcons.QueryStats, ProfileSectionAnchor.PLAN_STATS),
    toolShortcut("settings"),
    // 以下为可选补充项，默认不在抽屉里
    toolShortcut("sleep"),
    toolShortcut("sticker_calendar"),
    toolShortcut("foodbook"),
    toolShortcut("collage"),
    toolShortcut("notes"),
    toolShortcut("recipes"),
    toolShortcut("reports"),
    toolShortcut("profile_edit"),
    toolShortcut("badges")
)

/** 抽屉预置条目（用户从未自定义过时用它） */
internal val DefaultShortcutIds: List<String> = listOf(
    "plan", "expenses", "body", "water",
    "sec_record", "sec_plan_stats", "settings"
)

/** 抽屉每行的固定高度。拖拽排序靠它换算位移 → 目标下标，**改高度必须同步消费方**（首页下拉面板也用） */
internal val RowHeight: androidx.compose.ui.unit.Dp
    @Composable get() = adaptiveToolRowHeight(56.dp)

/**
 * 「我的」页的侧滑抽屉内容：快捷入口列表 + 编辑模式。
 *
 * @param ids       当前条目（有序）
 * @param onIdsChange 增删/排序后的新顺序
 * @param onPick    点击某条目（调用方负责跳转或滚动，并关闭抽屉）
 */
@Composable
internal fun ProfileShortcutSheet(
    ids: List<String>,
    onIdsChange: (List<String>) -> Unit,
    onPick: (Shortcut) -> Unit,
    modifier: Modifier = Modifier
) {
    var editing by remember { mutableStateOf(false) }
    var showAdd by remember { mutableStateOf(false) }

    // 目录里已经没有的 id（比如撤掉的「更多记录」锚点）先摘干净。
    // 拖拽排序是**按可见条目算下标**的：`ids` 里混着一条渲染不出来的，
    // 下标就会整体错位一格——拖第一行，第二行跟着动。
    val liveIds = ids.filter { id -> ShortcutCatalog.any { it.id == id } }
    val items = liveIds.mapNotNull { id -> ShortcutCatalog.firstOrNull { it.id == id } }

    // 抽屉从右侧滑出是用「外层 RTL」实现的，这里必须把方向还原，
    // 否则抽屉内部的行会整体镜像（图标跑到右边）。
    // ⚠️ 添加弹窗也要包在里面——AlertDialog 与调用方共享 CompositionLocal，
    // 漏掉它弹窗会被镜像。
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        // 和「记一笔」那个抽屉用同一个透明度，两处看起来才是同一套东西
        ModalDrawerSheet(
            modifier = modifier.width(300.dp),
            drawerContainerColor = drawerSurfaceColor()
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 16.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("快捷入口", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (editing) "长按右侧手柄拖动排序" else "左滑本页任意位置可唤出",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = { editing = !editing }) {
                    Text(if (editing) "完成" else "编辑")
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

            if (items.isEmpty()) {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        "还没有快捷入口 · 点右上角「编辑」添加",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                ShortcutReorderList(
                    ids = liveIds,
                    items = items,
                    editing = editing,
                    onIdsChange = onIdsChange,
                    onPick = onPick,
                    modifier = Modifier.weight(1f)
                )
            }

            if (editing) {
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(RowHeight)
                        .clickable { showAdd = true }
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        EaseIcons.Add, "添加快捷入口",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "添加快捷入口",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        if (showAdd) {
            AddShortcutDialog(
                existing = ids,
                onAdd = { id -> onIdsChange(ids + id) },
                onDismiss = { showAdd = false }
            )
        }
    }
}

/**
 * 快捷入口行列表（图标 + 文字）。[editing] 为真时每行右侧出现「置顶 / 删除 / 拖拽手柄」。
 *
 * **抽屉和首页下拉面板共用这一份**——拖拽排序的换算逻辑只写一次，
 * 免得两边各有一份、改了一边忘了另一边。
 */
@Composable
internal fun ShortcutReorderList(
    ids: List<String>,
    items: List<Shortcut>,
    editing: Boolean,
    onIdsChange: (List<String>) -> Unit,
    onPick: (Shortcut) -> Unit,
    modifier: Modifier = Modifier
) {
    val drag = rememberReorderDrag(RowHeight)
    // 手势协程在重排时**不会**重启（pointerInput 的 key 是固定的 id），所以闭包里
    // 必须读最新的列表，而不是这次组合时捕获的那一份快照——否则拖第二格时
    // 会拿旧顺序去算，越拖越乱
    val liveIds by rememberUpdatedState(ids)
    val liveChange by rememberUpdatedState(onIdsChange)

    LazyColumn(modifier, contentPadding = PaddingValues(vertical = 4.dp)) {
        itemsIndexed(items, key = { _, item -> item.id }) { _, item ->
            val dragging = drag.isDragging(item.id)
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(RowHeight)
                    .zIndex(if (dragging) 1f else 0f)
                    // 位移只走渲染层，不触发列表重组
                    .graphicsLayer { translationY = if (dragging) drag.delta else 0f }
                    .background(
                        if (dragging) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent
                    )
                    .clickable(enabled = !editing) { onPick(item) }
                    .padding(start = 20.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    item.icon, null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    stringResource(item.labelRes),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f)
                )
                if (editing) {
                    IconButton(onClick = { onIdsChange(listOf(item.id) + ids.filter { it != item.id }) }) {
                        Icon(
                            EaseIcons.VerticalAlignTop, "置顶",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = { onIdsChange(ids.filter { it != item.id }) }) {
                        Icon(
                            EaseIcons.DeleteOutline, "删除",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    // 拖拽手柄：key 只用稳定 id（用下标会在重排时重启手势、打断拖拽）
                    Box(
                        drag.handle(
                            id = item.id,
                            indexOf = { liveIds.indexOf(item.id) },
                            size = { liveIds.size },
                            onMove = { from, to -> liveChange(liveIds.moved(from, to)) }
                        ).padding(horizontal = 10.dp, vertical = 16.dp)
                    ) {
                        Icon(
                            EaseIcons.DragHandle, "拖动排序",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else {
                    Icon(
                        EaseIcons.KeyboardArrowRight, null,
                        tint = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

/** 「添加快捷入口」选择弹窗：列目录里还没加过的项 */
@Composable
internal fun AddShortcutDialog(
    existing: List<String>,
    onAdd: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val remaining = ShortcutCatalog.filter { it.id !in existing }
    EaseAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("添加快捷入口") },
        text = {
            if (remaining.isEmpty()) {
                Text("全部功能都已经在抽屉里了", style = MaterialTheme.typography.bodyMedium)
            } else {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    remaining.forEach { shortcut ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onAdd(shortcut.id) }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                shortcut.icon, null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                stringResource(shortcut.labelRes),
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                EaseIcons.Add, "添加",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("完成") } }
    )
}
