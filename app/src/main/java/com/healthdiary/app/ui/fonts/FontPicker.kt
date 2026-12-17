package com.healthdiary.app.ui.fonts

import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.fonts.FontRepository
import com.healthdiary.app.data.fonts.BundledFonts
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.ui.components.*
import com.healthdiary.app.ui.components.EaseText as Text
import kotlinx.coroutines.launch

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun FontPicker(selected: String, reading: Boolean, onPreview: (String) -> Unit = {}, compact: Boolean = false,
    curated: Boolean = false, showSamples: Boolean = false, onDeleted: suspend (String) -> Unit = {},
    onSelect: (String) -> Unit) {
    val repository = FontRepository.get(LocalContext.current)
    val version by repository.changes.collectAsState()
    val scope = rememberCoroutineScope()
    val localFonts = remember(version) { repository.localIds() }
    val swipe = remember { RecordSwipeState() }
    var importing by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<String?>(null) }
    var renameTarget by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            importing = true
            try {
                repository.importFont(uri).onSuccess { id ->
                    onPreview(id)
                    onSelect(id)
                    renameTarget = id to true
                }.onFailure { EaseToast.showError(it.message ?: "字体导入失败") }
            } finally { importing = false }
        }
    }
    LaunchedEffect(repository, localFonts) {
        repository.refresh("legacy")
        localFonts.forEach { repository.refresh(it) }
    }
    fun select(id: String) {
        scope.launch {
            if (id == "system" || repository.loadCached(id) != null) {
                onPreview(id)
                onSelect(id)
            } else EaseToast.showError("字体不可用 · 请重新导入")
        }
    }
    fun openImporter() {
        importer.launch(arrayOf("font/*", "application/octet-stream", "application/x-font-ttf",
            "application/vnd.ms-opentype", "application/zip", "application/x-zip-compressed"))
    }
    if (showSamples) {
        DesignSection("内置字体")
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            BundledFonts.choices.forEach { face ->
                FontSampleRow(face.label, selected == face.id, repository.family(face.id), subtitle = face.subtitle) { select(face.id) }
            }
            FontSampleRow("系统字体", selected == "system", FontFamily.Default, subtitle = "跟随系统默认字体") { select("system") }
        }
        DesignSection("我的字体", action = {
            TextButton(enabled = !importing, onClick = ::openImporter) {
                Icon(EaseIcons.Add, null, Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text(if (importing) "正在导入…" else "导入字体")
            }
        })
        if (localFonts.isEmpty()) {
            Text("支持 TTF、OTF 和字体 ZIP 压缩包", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                localFonts.forEach { id ->
                    key(id) {
                        val label = repository.displayName(id)
                        if (id.startsWith("local_")) {
                            RecordSwipeRow(id, swipe, { deleteTarget = id }) {
                                FontSampleRow(
                                    label = label,
                                    selected = selected == id,
                                    family = repository.family(id),
                                    onRename = { renameTarget = id to false }
                                ) { select(id) }
                            }
                        } else {
                            FontSampleRow(
                                label = label,
                                selected = selected == id,
                                family = repository.family(id),
                                onRename = { renameTarget = id to false }
                            ) { select(id) }
                        }
                    }
                }
            }
        }
        renameTarget?.let { (id, isNewImport) ->
            FontRenameDialog(
                title = if (isNewImport) "为导入字体命名" else "重命名字体",
                initialName = repository.customName(id).orEmpty(),
                onDismiss = { renameTarget = null },
                onConfirm = { newName ->
                    renameTarget = null
                    scope.launch {
                        repository.renameImportedFont(id, newName)
                            .onFailure { EaseToast.showError(it.message ?: "字体重命名失败") }
                    }
                }
            )
        }
        deleteTarget?.let { id ->
            ConfirmDialog(
                title = "删除导入字体",
                message = if (selected == id) "删除后，界面会使用系统字体。" else "删除后，如需继续使用，可以重新导入。",
                confirmText = "删除",
                danger = true,
                onDismiss = { deleteTarget = null },
                onConfirm = {
                    deleteTarget = null
                    scope.launch {
                        repository.deleteImportedFont(id).onSuccess { onDeleted(id) }
                            .onFailure { EaseToast.showError(it.message ?: "字体删除失败") }
                    }
                }
            )
        }
        return
    }
    Column(Modifier.fillMaxWidth()) {
        Text("内置字体", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(12.dp))
        androidx.compose.foundation.layout.FlowRow(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            BundledFonts.choices.forEach { face ->
                FontChoice(face.label, selected == face.id, repository.family(face.id)) { select(face.id) }
            }
            FontChoice("系统字体", selected == "system") { select("system") }
        }
        Text("支持 TTF、OTF 和字体 ZIP 压缩包", style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
        TextButton(enabled = !importing, onClick = ::openImporter) { Text(if (importing) "正在导入…" else "导入字体") }
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 440.dp), contentPadding = PaddingValues(horizontal = 12.dp)) {
            items(localFonts, key = { it }) { id ->
                FontChoice(repository.displayName(id),
                    selected == id, repository.family(id)) { select(id) }
            }
        }
        renameTarget?.let { (id, isNewImport) ->
            FontRenameDialog(
                title = if (isNewImport) "为导入字体命名" else "重命名字体",
                initialName = repository.customName(id).orEmpty(),
                onDismiss = { renameTarget = null },
                onConfirm = { newName ->
                    renameTarget = null
                    scope.launch {
                        repository.renameImportedFont(id, newName)
                            .onFailure { EaseToast.showError(it.message ?: "字体重命名失败") }
                    }
                }
            )
        }
    }
}

internal fun importedFontLabel(id: String) =
    if (id.startsWith("local_")) "已导入 · ${id.takeLast(8)}" else "已保留 · $id"

@Composable
private fun FontRenameDialog(
    title: String,
    initialName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember(initialName) { mutableStateOf(initialName) }
    val trimmed = text.trim()
    EaseAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "给这个字体起一个好认的名字，随时可改。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= 32) text = it },
                    singleLine = true,
                    placeholder = { Text("例如：手写圆体") },
                    colors = easeFieldColors(),
                    shape = com.healthdiary.app.ui.theme.InputFieldShape,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(enabled = trimmed.isNotEmpty(), onClick = { onConfirm(trimmed) }) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@Composable
internal fun FontSampleRow(
    label: String,
    selected: Boolean,
    family: FontFamily?,
    subtitle: String = "",
    onRename: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    Row(Modifier.fillMaxWidth().clip(shape)
        .background(if (selected) colors.primaryContainer.copy(alpha = .55f) else colors.surface.copy(alpha = .25f))
        .selectable(selected, role = Role.RadioButton, onClick = onClick).heightIn(min = 52.dp)
        .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.bodyMedium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotBlank()) {
                Text(subtitle, style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Text("日常 123", style = MaterialTheme.typography.titleMedium, fontFamily = family,
            color = if (selected) colors.primary else colors.onSurfaceVariant, maxLines = 1)
        if (onRename != null) {
            IconButton(onClick = onRename, modifier = Modifier.size(32.dp)) {
                Icon(EaseIcons.Edit, "重命名", Modifier.size(16.dp), tint = colors.onSurfaceVariant)
            }
        }
        Box(Modifier.size(16.dp), contentAlignment = Alignment.Center) {
            if (selected) Icon(EaseIcons.Check, null, Modifier.size(16.dp), tint = colors.primary)
        }
    }
}

@Composable
fun AppFontScreen(container: AppContainer, navController: NavController) {
    val stored by container.settingsStore.appFontId.collectAsState(initial = BundledFonts.NEOXIHEI)
    val selected = com.healthdiary.app.data.fonts.FontChoicePolicy.interfaceId(stored)
    val scope = rememberCoroutineScope()
    val appContext = LocalContext.current
    val repository = FontRepository.get(appContext)
    val version by repository.changes.collectAsState()
    val family = remember(selected, version) { repository.family(selected) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val scrollState = rememberScrollState()
    val navBottom = navigationBarBottomInset()
    ScrollingGlassHeader(
        scrollState = scrollState,
        heading = { SubTopBar("APP 字体", { navController.popBackStack() }) }
    ) { topInset ->
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(start = 20.dp, end = 20.dp, top = topInset, bottom = 28.dp + navBottom),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            EaseSegmentedTabs(listOf("界面字体", "分享图字体"), tab, { tab = it }, Modifier.fillMaxWidth())
            if (tab == 0) {
                MaterialTheme(typography = com.healthdiary.app.ui.theme.typographyWithFamily(family, repository.typeface(selected))) {
                    val colors = MaterialTheme.colorScheme
                    Column(Modifier.fillMaxWidth().background(colors.primaryContainer.copy(alpha = .45f), RoundedCornerShape(16.dp))
                        .padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("今天的生活记录", style = MaterialTheme.typography.titleLarge)
                        Text("午餐 · 鸡肉饭和青菜", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                        Text("1,268 kcal · 68.5 kg", style = MaterialTheme.typography.titleMedium, color = colors.primary)
                    }
                }
                FontPicker(selected, reading = true, showSamples = true,
                    onDeleted = { deletedId ->
                        container.settingsStore.resetAppFontIfSelected(deletedId)
                        if (BundledFonts.shareTitleId == deletedId) BundledFonts.saveShareFont(appContext, true, BundledFonts.NEOXIHEI)
                        if (BundledFonts.shareBodyId == deletedId) BundledFonts.saveShareFont(appContext, false, BundledFonts.NEOXIHEI)
                    }) { id ->
                    scope.launch { container.settingsStore.setAppFontId(id) }
                }
            } else {
                ShareFontSettings()
            }
        }
    }
}
