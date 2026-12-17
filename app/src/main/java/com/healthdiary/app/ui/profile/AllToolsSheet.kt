package com.healthdiary.app.ui.profile

import android.view.Gravity
import android.view.WindowManager
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.healthdiary.app.ui.components.EaseIcon
import com.healthdiary.app.ui.components.EaseLazyVerticalGrid
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.EaseToast
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.ui.theme.LocalEaseTokens
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun AllToolsSheet(
    order: List<String>?,
    onOrderChange: (List<String>) -> Unit,
    onPick: (ToolDef) -> Unit,
    onDismiss: () -> Unit,
    discoverySelection: List<String>? = null,
    onSaveDiscovery: suspend (List<String>) -> Unit = {}
) {
    var selection by rememberSaveable { mutableStateOf<List<String>?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val baseOrder = remember(order) {
        val index = toolOrderIndex(order.orEmpty())
        ToolCatalog.sortedBy { index[it.id] ?: Int.MAX_VALUE }.map { it.id }
    }
    val choices = baseOrder.filter { toolById(it)?.inGrid == true }
    val chosen = selection
    val gridState = rememberLazyGridState()
    val drag = remember { ToolGridDrag() }
    ToolGridSheet(
        title = "全部工具",
        onDismiss = onDismiss,
        busy = saving,
        caption = chosen?.let { "选 3 个工具放到「发现更多」 · 已选 ${it.size}/3" },
        actions = {
            if (chosen != null) {
                TextButton(onClick = { selection = null }, enabled = !saving) { Text("取消") }
                TextButton(enabled = chosen.size == 3 && !saving, onClick = {
                    saving = true
                    scope.launch {
                        try {
                            onSaveDiscovery(chosen)
                            onDismiss()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            EaseToast.showError("未能保存 请重试")
                        } finally {
                            saving = false
                        }
                    }
                }) { Text("保存") }
            } else if (discoverySelection != null) {
                TextButton(enabled = drag.id == null, onClick = {
                    selection = discoverySelection
                    scope.launch { gridState.scrollToItem(0) }
                }, contentPadding = PaddingValues(horizontal = 12.dp)) {
                    Text("自定义", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    ) {
        ProfileToolGrid(
            ids = if (chosen == null) baseOrder else choices,
            state = gridState,
            drag = drag,
            modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
            selected = chosen?.toSet(),
            canSelect = !saving && chosen.orEmpty().size < 3,
            enabled = !saving,
            onReorder = onOrderChange.takeIf { chosen == null },
            onPick = { tool ->
                if (chosen == null) onPick(tool)
                else selection = if (tool.id in chosen) chosen - tool.id else chosen + tool.id
            }
        )
    }
}

@Composable
internal fun FavoriteToolsSheet(
    selected: List<String>,
    onConfirm: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var chosen by rememberSaveable { mutableStateOf(selected) }
    val drag = remember { ToolGridDrag() }
    val picked = chosen.toSet()
    val ids = chosen + GridTools.map { it.id }.filterNot(picked::contains)
    ToolGridSheet(
        title = "整理常用工具",
        onDismiss = onDismiss,
        caption = "已选 ${chosen.size} 个",
        actions = {
            TextButton(onClick = onDismiss) { Text("取消") }
            TextButton(onClick = { onConfirm(chosen) }, enabled = drag.id == null) { Text("保存") }
        }
    ) {
        ProfileToolGrid(
            ids = ids,
            drag = drag,
            modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
            selected = picked,
            reorderableCount = chosen.size,
            onReorder = { reordered -> chosen = reordered.take(chosen.size) },
            onPick = { tool ->
                chosen = if (tool.id in picked) chosen - tool.id else chosen + tool.id
            }
        )
    }
}

@Composable
private fun ToolGridSheet(
    title: String,
    onDismiss: () -> Unit,
    busy: Boolean = false,
    caption: String? = null,
    actions: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val maxHeight = LocalConfiguration.current.screenHeightDp.dp * .88f
    val colors = MaterialTheme.colorScheme
    val overlay = LocalEaseTokens.current.overlay
    val density = LocalDensity.current
    val hostInsets = ViewCompat.getRootWindowInsets(LocalView.current)
    val navigationPadding = with(density) {
        val platformBottom = hostInsets?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.navigationBars())?.bottom ?: 0
        maxOf(WindowInsets.navigationBars.getBottom(density), platformBottom).toDp()
    }
    val close = { if (!busy) onDismiss() }

    Dialog(onDismissRequest = close, properties = DialogProperties(
        decorFitsSystemWindows = false,
        dismissOnBackPress = !busy, dismissOnClickOutside = false)) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        val dismiss by rememberUpdatedState(close)
        SideEffect {
            window?.let {
                it.setGravity(Gravity.BOTTOM)
                it.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
                if (android.os.Build.VERSION.SDK_INT >= 30) {
                    it.attributes = it.attributes.apply { fitInsetsTypes = 0 }
                } else {
                    it.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
                }
                it.setDimAmount(.24f)
                @Suppress("DEPRECATION")
                it.navigationBarColor = overlay.fill.toArgb()
                if (android.os.Build.VERSION.SDK_INT >= 29) it.isNavigationBarContrastEnforced = false
                WindowCompat.getInsetsController(it, it.decorView).isAppearanceLightNavigationBars =
                    overlay.fill.luminance() > .5f
            }
        }
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { dismiss() } })
            Surface(Modifier.align(Alignment.BottomCenter).fillMaxWidth().heightIn(max = maxHeight),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp), color = overlay.fill) {
                Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = navigationPadding)) {
                    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold)
                        actions()
                    }
                    caption?.let {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 10.dp))
                    }
                    content()
                }
            }
        }
    }
}

@Composable
internal fun ProfileToolGrid(
    ids: List<String>,
    modifier: Modifier = Modifier,
    state: androidx.compose.foundation.lazy.grid.LazyGridState = rememberLazyGridState(),
    drag: ToolGridDrag = remember { ToolGridDrag() },
    scrollable: Boolean = true,
    selected: Set<String>? = null,
    canSelect: Boolean = true,
    enabled: Boolean = true,
    reorderableCount: Int = ids.size,
    onReorder: ((List<String>) -> Unit)? = null,
    onPick: (ToolDef) -> Unit
) {
    val density = LocalDensity.current
    val minimumCellWidth = (if (scrollable) 76.dp else 74.dp) * density.fontScale.coerceAtLeast(1f)
    val tiles = (if (drag.id == null) ids else drag.order).mapNotNull(::toolById)
    val gap = 6.dp
    val horizontalPadding = if (scrollable) 16.dp else 0.dp
    val verticalPadding = 12.dp
    val probe = "工具\n工具"
    val labelStyle = com.healthdiary.app.ui.components.measuredTextStyle(
        probe, MaterialTheme.typography.labelSmall, weight = FontWeight.Medium)
    val labelHeight = rememberTextMeasurer().measure(probe, style = labelStyle).size.height
    val tileHeight = maxOf(64.dp, with(density) { labelHeight.toDp() } + 38.dp)
    if (scrollable) ToolGridAutoScroll(state, drag)

    BoxWithConstraints(modifier) {
        val columns = if (maxWidth >= minimumCellWidth * 4 + horizontalPadding * 2 + gap * 3) 4 else 2
        val rows = (tiles.size + columns - 1) / columns
        val gridHeight = with(density) {
            (tileHeight.roundToPx() * rows + gap.roundToPx() * (rows - 1).coerceAtLeast(0) +
                verticalPadding.roundToPx() * 2).toDp()
        }
        val gridModifier = if (scrollable) Modifier.fillMaxWidth() else Modifier.fillMaxWidth().height(gridHeight)
        EaseLazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            state = state,
            modifier = gridModifier.onGloballyPositioned { drag.viewport = it },
            userScrollEnabled = scrollable,
            contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = verticalPadding),
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalArrangement = Arrangement.spacedBy(gap)
        ) {
            itemsIndexed(tiles, key = { _, tool -> tool.id }) { index, tool ->
                val checked = selected?.contains(tool.id)
                val dragging = drag.id == tool.id
                val tileEnabled = enabled && (checked != false || canSelect)
                val gestures = if (onReorder != null && index < reorderableCount && tileEnabled) {
                    Modifier.reorderTool(tool.id, state, drag, ids, reorderableCount, onReorder)
                } else Modifier
                AllToolTile(
                    tool = tool,
                    dragging = dragging,
                    checked = checked,
                    enabled = tileEnabled,
                    dragModifier = gestures,
                    onClick = { if (drag.id == null) onPick(tool) },
                    modifier = Modifier.animateItem(placementSpec = if (dragging) null else tween(160))
                        .toolDragOffset(tool.id, state, drag).height(tileHeight)
                )
            }
        }
    }
}

@Composable
private fun AllToolTile(
    tool: ToolDef,
    dragging: Boolean,
    checked: Boolean?,
    enabled: Boolean,
    onClick: () -> Unit,
    dragModifier: Modifier,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    val background = if (checked == true) colors.primaryContainer else LocalEaseTokens.current.overlay.tile
    val iconTint = lerp(colors.primary, tool.accent, .25f)
    val control = if (checked == null) Modifier.clickable(
        interactionSource = null, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
        else Modifier.toggleable(checked, interactionSource = null, indication = null, enabled = enabled,
            role = Role.Checkbox, onValueChange = { onClick() })
    Box(modifier.fillMaxWidth().clip(shape).background(background)
        .toolDragHighlight(dragging, shape).then(control).then(dragModifier)) {
        Column(Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)) {
            EaseIcon(tool.icon, null, Modifier.size(20.dp), tint = if (enabled) iconTint else colors.outline)
            Text(stringResource(tool.labelRes), style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = if (enabled) colors.onSurface else colors.onSurfaceVariant.copy(alpha = .55f),
                textAlign = TextAlign.Center, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (checked == true) {
            EaseIcon(EaseIcons.Check, null, Modifier.align(Alignment.TopEnd).padding(5.dp).size(14.dp),
                tint = colors.primary)
        }
    }
}
