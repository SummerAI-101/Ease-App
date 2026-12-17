package com.healthdiary.app.ui.collage

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import com.healthdiary.app.ui.components.EaseLazyVerticalGrid as LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.components.EaseText as Text
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.healthdiary.app.ui.theme.InputFieldShape

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ArtworkDraftGrid(entries: List<ArtworkDraft>, deleted: DeletedDrafts?, onUndoDelete: () -> Unit,
    thumbnail: suspend (ArtworkDraft) -> ImageBitmap?, onOpen: (ArtworkDraft) -> Unit,
    onRename: (ArtworkDraft, String) -> Unit, onDelete: (Set<String>) -> Unit) {
    var selected by remember { mutableStateOf(emptySet<String>()) }
    var renaming by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    LaunchedEffect(entries) { selected = selected.intersect(entries.map { it.id }.toSet()) }
    Column(Modifier.fillMaxSize()) {
        if (deleted != null) Row(Modifier.fillMaxWidth()) {
            Text("已删除 ${deleted.ids.size} 份作品", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
            TextButton(onUndoDelete) { Text("撤销删除") }
        }
        if (selected.isNotEmpty()) Row(Modifier.fillMaxWidth()) {
            Text("已选 ${selected.size} 份", modifier = Modifier.weight(1f))
            TextButton({ onDelete(selected); selected = emptySet() }) { Text("删除") }
            TextButton({ selected = emptySet() }) { Text("取消") }
        }
        if (entries.isEmpty()) Text("还没有保存的作品", modifier = Modifier.padding(12.dp))
        LazyVerticalGrid(GridCells.Fixed(2), Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(entries, key = { it.id }) { entry ->
                // AGP 8.7 Compose lint false positive: value is assigned below (Google issue 368420773).
                @Suppress("ProduceStateDoesNotAssignValue")
                val image by produceState<ImageBitmap?>(null, entry.id, entry.modified) { value = withContext(Dispatchers.IO) { thumbnail(entry) } }
                Column(Modifier.clip(RoundedCornerShape(12.dp))
                    .border(if (entry.id in selected) 1.5.dp else .5.dp,
                        if (entry.id in selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                    .combinedClickable(onClick = {
                        if (selected.isEmpty()) onOpen(entry) else selected = if (entry.id in selected) selected - entry.id else selected + entry.id
                    }, onLongClick = { selected = selected + entry.id }).padding(8.dp)) {
                    Box(Modifier.fillMaxWidth().height(110.dp).background(MaterialTheme.colorScheme.surfaceVariant)) {
                        image?.let { Image(it, entry.name, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                    }
                    if (renaming == entry.id) {
                        OutlinedTextField(name, { name = it.take(60) }, label = { Text("作品名称") }, modifier = Modifier.fillMaxWidth(), shape = InputFieldShape)
                        TextButton({ onRename(entry, name); renaming = null }) { Text("保存名称") }
                    } else {
                        Text(entry.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 6.dp))
                        Text(SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(entry.modified)), style = MaterialTheme.typography.labelSmall)
                        Row {
                            TextButton({ renaming = entry.id; name = entry.name }, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("重命名", style = MaterialTheme.typography.labelSmall) }
                            TextButton({ onDelete(setOf(entry.id)) }, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("删除", style = MaterialTheme.typography.labelSmall) }
                        }
                    }
                }
            }
        }
    }
}
