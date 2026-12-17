@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.healthdiary.app.ui.intimacy

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.healthdiary.app.data.entity.*
import com.healthdiary.app.ui.components.*
import com.healthdiary.app.ui.theme.LotusPink
import com.healthdiary.app.ui.theme.MistPurple

@Composable
internal fun IntimacyEditSheet(
    record: IntimacyRecordEntity,
    loadPhoto: suspend () -> ByteArray?,
    onSave: (IntimacyRecordEntity, Boolean, ByteArray?, (Boolean) -> Unit) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    var date by remember(record.id) { mutableStateOf(record.date) }
    var mode by remember(record.id) { mutableStateOf(if (record.isSolo) "solo" else "partner") }
    var protection by remember(record.id) { mutableStateOf(if (record.protectionBool) "yes" else "no") }
    var soloTags by remember(record.id) {
        mutableStateOf(if (record.isSolo) record.tagList.toSet() else emptySet())
    }
    var partnerTags by remember(record.id) {
        mutableStateOf(if (!record.isSolo) record.tagList.toSet() else emptySet())
    }
    var duration by remember(record.id) { mutableStateOf(record.durationCode) }
    var feeling by remember(record.id) { mutableStateOf(record.feelingCode) }
    var note by remember(record.id) { mutableStateOf(record.note.orEmpty()) }
    var photo by remember(record.id) { mutableStateOf<ByteArray?>(null) }
    var loaded by remember(record.id) { mutableStateOf(false) }
    var changed by remember(record.id) { mutableStateOf(false) }
    var processing by remember { mutableStateOf(false) }
    LaunchedEffect(record.id) { photo = loadPhoto(); loaded = true }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    AppBottomSheet(onDismiss = { if (!saving) onDismiss() }, scrollable = true) {
        SheetHeader("编辑记录", { if (!saving) onDismiss() })
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            DesignDateField(date, { date = it })
            EmojiOptionRow("方式", IntimacyModeOptions, mode, { mode = it }, MistPurple)
            if (mode == "solo") {
                IntimacyTagGroupSelector(
                    title = "方式与器具",
                    groups = SoloTagGroups,
                    selectedTags = soloTags,
                    onToggle = { code -> soloTags = if (code in soloTags) soloTags - code else soloTags + code },
                    onAddCustom = { code -> soloTags = soloTags + code },
                    accent = MistPurple
                )
            } else {
                EmojiOptionRow("保护措施", ProtectionOptions, protection, { protection = it }, MistPurple)
                IntimacyTagGroupSelector(
                    title = "玩法与情趣",
                    groups = PartnerTagGroups,
                    selectedTags = partnerTags,
                    onToggle = { code -> partnerTags = if (code in partnerTags) partnerTags - code else partnerTags + code },
                    onAddCustom = { code -> partnerTags = partnerTags + code },
                    accent = LotusPink
                )
            }
            EmojiOptionRow("时长", DurationOptions, duration, { duration = it }, MistPurple)
            EmojiOptionRow("感受", FeelingOptions, feeling, { feeling = it }, LotusPink)
            AppTextField(note, { note = it.take(200) }, "备注（选填）", Modifier.fillMaxWidth(), singleLine = false)
            if (loaded) PrivatePhotoEditor(photo, !saving, { photo = it; changed = true }, { processing = it })
            if (error) Text("保存失败 · 修改内容已保留", color = MaterialTheme.colorScheme.error)
            EasePrimaryButton(onClick = {
                saving = true
                val code = when {
                    mode == "solo" -> 2
                    protection == "yes" -> 1
                    else -> 0
                }
                val activeTags = if (mode == "solo") soloTags else partnerTags
                onSave(
                    record.copy(
                        date = date,
                        protection = code,
                        durationCode = duration,
                        feelingCode = feeling,
                        note = note.trim().takeIf { it.isNotBlank() },
                        tags = encodeIntimacyTags(activeTags)
                    ),
                    changed,
                    photo
                ) { ok ->
                    saving = false; error = !ok
                    if (ok) { EaseToast.showSuccess("已保存"); onDismiss() }
                }
            }, enabled = !saving && !processing && loaded, modifier = Modifier.fillMaxWidth()) { Text("保存修改") }
            TextButton(onDelete, enabled = !saving, modifier = Modifier.fillMaxWidth()) { Text("删除记录", color = MaterialTheme.colorScheme.error) }
        }
    }
}
