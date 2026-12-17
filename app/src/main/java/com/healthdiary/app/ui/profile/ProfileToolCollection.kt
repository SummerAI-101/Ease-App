@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.healthdiary.app.ui.profile

import com.healthdiary.app.ui.navigation.openTool
import com.healthdiary.app.ui.components.collectAsRetainedStateWithLifecycle
import com.healthdiary.app.ui.components.EaseActionButton
import com.healthdiary.app.ui.components.EaseText as Text

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.util.DateUtils
import kotlinx.coroutines.launch

/** Recent real notes are the focus; every existing tool still has a reachable entry. */
@Composable
internal fun ProfileToolCollection(section: ToolSection, hidden: Set<String>, order: Map<String, Int>,
    navController: NavController, unread: Int, container: AppContainer,
    notes: List<com.healthdiary.app.data.entity.NoteEntity>?) {
    if (section == ToolSection.RECORD) {
        com.healthdiary.app.ui.theme.WallpaperColumn(strong = true) {
            ProfileSectionHeader("生活手记") {
                EaseActionButton("全部", EaseIcons.AllNotes, onClick = { navController.navigate(Routes.NOTES) })
            }
            when {
                notes == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                notes!!.isEmpty() -> TextButton(onClick = { navController.navigate(Routes.noteEdit(-1, DateUtils.today())) }) { Text("留下一段今天") }
                else -> notes!!.take(2).forEach { note ->
                    key(note.id) {
                        Column(Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(14.dp))
                            .then(if (com.healthdiary.app.ui.theme.LocalCustomWallpaper.current != null) Modifier else Modifier.background(MaterialTheme.colorScheme.surface)).clickable { navController.navigate(Routes.noteEdit(note.id, note.date)) }
                            .padding(14.dp)) {
                            Text(DateUtils.display(note.date), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(note.content.lineSequence().firstOrNull().orEmpty(), style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(top = 5.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (note.content.contains('\n')) Text(note.content.substringAfter('\n'), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
            }
            // ⚠️ 2026-10-14：这里原本还有一行「身体数据 / 喝水 / 睡眠」的快捷入口。
            // 它挂在「生活手记」标题底下，属于**别的工具混进了手记区**——
            // 手记区现在只留标题 + 全部 + 最近手记三样（需求原文）。
            //
            // 那三个入口没有消失：它们仍在 `ToolCatalog` 里（睡眠本来就在
            // [DefaultToolIds]，2026-10-14 又把 body / water 也放了进去），
            // 所以默认就出现在上面的「常用工具」网格里，也能在「全部工具」里找到。
            // 同一个功能不再在两个地方各出现一次。
        }
        return
    }
    val tools = remember(order) { ToolCatalog.filter { it.inGrid }.sortedBy { order[it.id] ?: 999 } }
    val storedDiscovery by container.settingsStore.discoveryTools.collectAsRetainedStateWithLifecycle(initialValue = null)
    val suggestions = discoverySelection(tools.map { it.id }, hidden, storedDiscovery).mapNotNull(::toolById)
    var allTools by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    // 「全部工具」这一列的**独立顺序**。和常用工具的 `allToolIds` 是两份数据，互不干扰
    val storedAllOrder by container.settingsStore.allToolsOrder.collectAsRetainedStateWithLifecycle(initialValue = null)
    var localAllOrder by remember { mutableStateOf<List<String>?>(null) }
    com.healthdiary.app.ui.theme.WallpaperColumn(strong = true) {
        ProfileSectionHeader("发现更多") {
            EaseActionButton("全部工具", EaseIcons.AllTools, onClick = { allTools = true })
        }
        suggestions.forEach { tool -> key(tool.id) {
            com.healthdiary.app.ui.components.DesignRow(tool.icon, androidx.compose.ui.res.stringResource(tool.labelRes), tool.sub,
                if (tool.id == "buddy" && unread > 0) "${unread}条未读" else null) { navController.openTool(container, tool.route) }
        } }
        if (suggestions.isEmpty()) Text("工具已加入常用 可从上方直接打开", style = MaterialTheme.typography.bodySmall)
    }
    if (allTools) AllToolsSheet(
        order = localAllOrder ?: storedAllOrder,
        onOrderChange = { ids ->
            val previous = localAllOrder
            localAllOrder = ids
            scope.launch {
                try {
                    container.settingsStore.setAllToolsOrder(ids)
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    if (localAllOrder == ids) localAllOrder = previous
                    com.healthdiary.app.ui.components.EaseToast.showError("工具顺序未保存 请重试")
                }
            }
        },
        onPick = { tool -> allTools = false; navController.openTool(container, tool.route) },
        onDismiss = { allTools = false },
        discoverySelection = suggestions.map { it.id },
        onSaveDiscovery = container.settingsStore::setDiscoveryTools
    )
}
