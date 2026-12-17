@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.healthdiary.app.ui.profile

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.badges.BadgeCatalog
import com.healthdiary.app.ui.badges.BadgesViewModel
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.AppTextField
import com.healthdiary.app.ui.components.EaseFilterChip
import com.healthdiary.app.ui.components.EaseIcon as Icon
import com.healthdiary.app.ui.components.EasePrimaryButton
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.EaseToast
import com.healthdiary.app.ui.components.SheetHeader
import com.healthdiary.app.ui.components.WheelNumberPicker
import com.healthdiary.app.ui.components.performSelectionTick
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.util.Format
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val FieldPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 14.dp)

@Composable
internal fun ProfileNameSheet(
    container: AppContainer, value: String, savedColor: String, onDismiss: () -> Unit,
    onSave: suspend (String, String) -> Unit
) {
    var draft by rememberSaveable { mutableStateOf(value) }
    var colorId by rememberSaveable { mutableStateOf(savedColor) }
    var saving by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val badgeVm: BadgesViewModel = viewModel { BadgesViewModel(container.repository, container.settingsStore) }
    val progress by badgeVm.progress.collectAsStateWithLifecycle()
    val seen by container.settingsStore.badgeAlbumSeen.collectAsStateWithLifecycle(initialValue = null)
    val collected = remember(progress, seen) { BadgeCatalog.collectedIds(progress, seen?.second.orEmpty()).size }
    LaunchedEffect(badgeVm) { badgeVm.refresh() }
    val dismiss = { if (!saving) onDismiss() }
    AppBottomSheet(onDismiss = dismiss, scrollable = true) {
        SheetHeader("昵称", dismiss)
        Column(Modifier.fillMaxWidth().padding(FieldPadding), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            AppTextField(draft, { draft = it.take(20) }, "你希望大家怎么称呼你？", Modifier.fillMaxWidth())
            Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("昵称颜色", style = MaterialTheme.typography.titleSmall)
                NicknameColor.entries.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { choice ->
                            val unlocked = choice.id == savedColor || collected >= choice.requiredBadges
                            val selected = choice.id == colorId
                            val colors = MaterialTheme.colorScheme
                            Row(
                                Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) colors.primaryContainer else colors.surfaceContainerLow)
                                    .selectable(selected, enabled = unlocked && !saving, role = Role.RadioButton) {
                                        colorId = choice.id
                                    }.heightIn(min = 48.dp).padding(horizontal = 9.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(Modifier.size(15.dp).clip(CircleShape)
                                    .background(choice.brush ?: SolidColor(colors.onSurfaceVariant)))
                                Column(Modifier.weight(1f)) {
                                    Text(choice.label, style = MaterialTheme.typography.bodyMedium)
                                    if (!unlocked) Text("${choice.requiredBadges} 枚徽章解锁",
                                        style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                                }
                                if (selected) Icon(EaseIcons.Check, null, Modifier.size(15.dp), tint = colors.primary)
                            }
                        }
                    }
                }
            }
            EasePrimaryButton("保存昵称",
                enabled = !saving && (draft.trim() != value || colorId != savedColor),
                modifier = Modifier.fillMaxWidth(), onClick = {
                    val name = draft.trim()
                    val color = colorId
                    focus.clearFocus()
                    saving = true
                    scope.launch {
                        try {
                            onSave(name, color)
                            EaseToast.showSuccess("昵称已保存")
                            onDismiss()
                        } catch (cancel: CancellationException) {
                            throw cancel
                        } catch (_: Exception) {
                            EaseToast.showError("保存失败 请重试")
                        } finally {
                            saving = false
                        }
                    }
                })
        }
    }
}

internal data class ProfileChoice(val value: String, val label: String, val detail: String = "")

@Composable
internal fun ProfileChoiceSheet(
    title: String, choices: List<ProfileChoice>, value: String, onDismiss: () -> Unit, onSave: (String) -> Unit
) {
    var draft by rememberSaveable { mutableStateOf(value) }
    val colors = MaterialTheme.colorScheme
    val view = LocalView.current
    AppBottomSheet(onDismiss = onDismiss, scrollable = true) {
        SheetHeader(title, onDismiss)
        Column(Modifier.fillMaxWidth().padding(FieldPadding).selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(7.dp)) {
            choices.forEach { choice ->
                val selected = draft == choice.value
                val ink = if (selected) colors.onPrimaryContainer else colors.onSurface
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp))
                    .background(if (selected) colors.primaryContainer else colors.surfaceContainerLow)
                    .selectable(selected, role = Role.RadioButton, onClick = {
                        if (!selected) performSelectionTick(view)
                        draft = choice.value
                    }).heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(choice.label, color = ink, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                        if (choice.detail.isNotBlank()) Text(choice.detail, style = MaterialTheme.typography.bodySmall,
                            color = if (selected) ink else colors.onSurfaceVariant)
                    }
                    if (selected) Icon(EaseIcons.Check, null, Modifier.size(18.dp), tint = ink)
                }
            }
            EasePrimaryButton("完成", onClick = { onSave(draft); onDismiss() }, modifier = Modifier.fillMaxWidth(),
                enabled = choices.any { it.value == draft })
        }
    }
}

@Composable
internal fun ProfileAgeSheet(value: Int, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    var draft by rememberSaveable { mutableIntStateOf(value.takeIf { it > 0 } ?: 25) }
    AppBottomSheet(onDismiss = onDismiss) {
        SheetHeader("年龄", onDismiss)
        Column(Modifier.fillMaxWidth().padding(FieldPadding), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            WheelNumberPicker(draft, { draft = it }, 1..maxOf(120, value), MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth(), visibleCount = 5, itemHeight = 37.dp,
                suffix = "岁", editable = true, hapticTicks = true)
            EasePrimaryButton("完成", onClick = { onSave(draft); onDismiss() }, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
internal fun ProfileMetricSheet(
    title: String, value: Float, height: Boolean, onDismiss: () -> Unit, onSave: (Float) -> Unit
) {
    var draft by rememberSaveable { mutableFloatStateOf(value.takeIf { it > 0f } ?: if (height) 170f else 65f) }
    var jin by rememberSaveable { mutableStateOf(false) }
    var typing by rememberSaveable { mutableStateOf(false) }
    var typed by rememberSaveable { mutableStateOf("") }
    val colors = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current
    val unit = if (height) "厘米" else if (jin) "斤" else "公斤"
    val multiplier = if (jin) 2f else 1f
    val typedMetric = typed.toFloatOrNull()?.div(multiplier)?.takeIf { it.isFinite() && it > 0f }
    AppBottomSheet(onDismiss = onDismiss, scrollable = true) {
        SheetHeader(title, onDismiss)
        Column(Modifier.fillMaxWidth().padding(FieldPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!height && !typing) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EaseFilterChip(!jin, { jin = false }, { Text("公斤") })
                EaseFilterChip(jin, { jin = true }, { Text("斤") })
            }
            if (typing) {
                ProfileNumericField(title, typed, unit, { typed = it }, Modifier.fillMaxWidth())
            } else {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(Format.num(draft * multiplier, 1), style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                    Text(unit, Modifier.padding(bottom = 4.dp), color = colors.onSurfaceVariant)
                }
                key(unit) {
                    ProfileMetricRuler(draft, height, multiplier, onValue = { draft = it })
                }
            }
            TextButton(onClick = {
                if (typing) {
                    typedMetric?.let { draft = it }
                    focus.clearFocus()
                } else typed = Format.num(draft * multiplier, 1)
                typing = !typing
            }) { Text(if (typing) "使用滑尺" else "键盘输入") }
            EasePrimaryButton("完成", onClick = {
                val metric = if (typing) typedMetric else draft
                if (metric != null) {
                    focus.clearFocus()
                    onSave(metric)
                    onDismiss()
                }
            }, modifier = Modifier.fillMaxWidth(), enabled = !typing || typedMetric != null)
        }
    }
}

@Composable
internal fun ProfileMetricRuler(value: Float, height: Boolean, multiplier: Float, onValue: (Float) -> Unit) {
    val scale = if (height) 1f else 10f
    val marks = if (height) 10 else 5
    val selectedMark = remember { (value * scale).roundToInt() }
    val minMark = minOf(selectedMark, if (height) 50 else 100)
    val maxMark = maxOf(selectedMark, if (height) 250 else 4000)
    val state = rememberLazyListState(initialFirstVisibleItemIndex = selectedMark - minMark)
    val colors = MaterialTheme.colorScheme
    val view = LocalView.current
    val applyValue by rememberUpdatedState(onValue)
    LaunchedEffect(state) {
        snapshotFlow {
            val info = state.layoutInfo
            val midpoint = (info.viewportStartOffset + info.viewportEndOffset) / 2
            info.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - midpoint) }?.index
        }.filterNotNull().drop(1).collect { index ->
            applyValue((minMark + index) / scale)
            if (state.isScrollInProgress) performSelectionTick(view)
        }
    }
    val gap = 13.dp
    BoxWithConstraints(Modifier.fillMaxWidth().height(67.dp).clip(RoundedCornerShape(13.dp))
        .background(colors.surfaceContainerLow), contentAlignment = Alignment.BottomCenter) {
        LazyRow(state = state, flingBehavior = rememberSnapFlingBehavior(state),
            contentPadding = PaddingValues(horizontal = (maxWidth - gap).coerceAtLeast(0.dp) / 2),
            verticalAlignment = Alignment.Bottom, modifier = Modifier.fillMaxSize()) {
            items(maxMark - minMark + 1) { index ->
                val mark = minMark + index
                val major = mark % marks == 0
                Box(Modifier.width(gap).fillMaxHeight(), contentAlignment = Alignment.BottomCenter) {
                    if (major) Text(Format.num(mark / scale * multiplier, 1),
                        modifier = Modifier.align(Alignment.TopCenter).wrapContentWidth(unbounded = true).padding(top = 7.dp),
                        style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, maxLines = 1)
                    val ink = if (major) colors.onSurfaceVariant else colors.outlineVariant
                    Canvas(Modifier.padding(bottom = 9.dp).size(2.dp, if (major) 25.dp else 14.dp)) {
                        drawLine(ink, Offset(center.x, 0f), Offset(center.x, size.height), strokeWidth = size.width)
                    }
                }
            }
        }
        Box(Modifier.padding(bottom = 6.dp).size(3.dp, 29.dp)
            .background(colors.primary, RoundedCornerShape(2.dp)))
    }
}
