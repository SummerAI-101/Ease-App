package com.healthdiary.app.ui.intimacy

import com.healthdiary.app.ui.components.EaseToolbarButton

import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.material3.TextButton
import com.healthdiary.app.ui.components.DesignRow
import com.healthdiary.app.ui.components.EasePrimaryButton
import com.healthdiary.app.ui.components.ConfirmDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.DurationOptions
import com.healthdiary.app.data.entity.FeelingOptions
import com.healthdiary.app.data.entity.IntimacyRecordEntity
import com.healthdiary.app.data.entity.intimacyOptionLabel
import com.healthdiary.app.ui.components.MonthCalendar
import com.healthdiary.app.ui.components.SectionTitle
import com.healthdiary.app.ui.components.SoftCard
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.components.enterStagger
import com.healthdiary.app.ui.components.rememberEnterProgressState
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.ui.theme.MistPurple
import com.healthdiary.app.util.DateUtils

/**
 * 亲密记录主页 = **月历**。
 */
@Composable
fun IntimacyCalendarScreen(container: AppContainer, navController: NavController) {
    val vm: IntimacyCalendarViewModel = viewModel { IntimacyCalendarViewModel(container) }
    IntimacyCalendarContent(vm = vm, navController = navController, container = container)
}

@Composable
private fun IntimacyCalendarContent(
    vm: IntimacyCalendarViewModel,
    navController: NavController,
    container: AppContainer
) {
    val monthAnchor by vm.monthAnchor.collectAsStateWithLifecycle()
    val dayCounts by vm.dayCounts.collectAsStateWithLifecycle()
    val selectedDate by vm.selectedDate.collectAsStateWithLifecycle()
    val selectedRecords by vm.selectedRecords.collectAsStateWithLifecycle()

    val enter = rememberEnterProgressState(identity = monthAnchor)

    var editing by remember { mutableStateOf<IntimacyRecordEntity?>(null) }
    var deleting by remember { mutableStateOf<IntimacyRecordEntity?>(null) }

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val navBottom = com.healthdiary.app.ui.components.navigationBarBottomInset()
    com.healthdiary.app.ui.components.SubPageGlassScroll(
        title = "性生活",
        onBack = { navController.popBackStack() },
        listState = listState,
        actions = {
            EaseToolbarButton(EaseIcons.BarChart, "统计", { navController.navigate(Routes.INTIMACY_STATS) })
        }
    ) { topInset ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = topInset, bottom = 24.dp + navBottom),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 日历 + 展开详情放在同一个 item 里：拆开会多出一份 spacedBy 的固定间距，
            // 展开时看起来像先空一块再跳一下
            item {
                Column {
                    Column(Modifier.fillMaxWidth().enterStagger(enter, index = 0, riseDp = 8.dp)) {
                        MonthCalendar(
                            monthAnchor = monthAnchor,
                            onMonthChange = vm::setMonth,
                            selectedDate = selectedDate,
                            onSelectDate = vm::toggleDate,
                            hasRecord = { dayCounts.containsKey(it) },
                            accent = MistPurple,
                            enter = enter
                        )
                    }

                    AnimatedVisibility(
                        visible = selectedDate != null,
                        enter = expandVertically(tween(200)) + fadeIn(tween(160)),
                        exit = shrinkVertically(tween(160)) + fadeOut(tween(120))
                    ) {
                        Column {
                            Spacer(Modifier.height(14.dp))
                            Column(Modifier.fillMaxWidth()) {
                                SectionTitle(
                                    title = selectedDate?.let { DateUtils.display(it) } ?: "",
                                    trailing = "${selectedRecords.size} 次"
                                )
                                Spacer(Modifier.height(8.dp))
                                if (selectedRecords.isEmpty()) {
                                    Text(
                                        "这天没有记录",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(vertical = 6.dp)
                                    )
                                } else {
                                    val swipe = remember { com.healthdiary.app.ui.components.RecordSwipeState() }
                                    selectedRecords.forEach { r ->
                                        androidx.compose.runtime.key(r.id) {
                                            com.healthdiary.app.ui.components.RecordSwipeRow(r.id.toString(), swipe, { deleting = r }) {
                                                val subtitle = listOfNotNull(
                                                    r.modeLabel,
                                                    r.tagsSummary.takeIf { it.isNotBlank() }
                                                ).joinToString(" · ")
                                                DesignRow(EaseIcons.FavoriteBorder,
                                                    intimacyOptionLabel(DurationOptions, r.durationCode) + " · " + intimacyOptionLabel(FeelingOptions, r.feelingCode),
                                                    subtitle) { editing = r }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    // 先取到局部变量：selectedDate 是 by 委托属性，直接在里面用它
                    // 会因为「可能已被重新赋值」而无法智能转换
                    val picked = selectedDate
                    EasePrimaryButton(
                        onClick = { navController.navigate(Routes.intimacyAdd(picked ?: DateUtils.today())) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .enterStagger(enter, index = 1, riseDp = 8.dp)
                    ) {
                        Text(if (picked != null) "记录 ${DateUtils.display(picked)}" else "记录一次")
                    }

                    DesignRow(EaseIcons.BarChart, "查看统计", "频率、方式与保护措施分布") { navController.navigate(Routes.INTIMACY_STATS) }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "本模块内容不参与AI分析。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.enterStagger(enter, index = 2, riseDp = 8.dp)
                    )
                }
            }
        }
    }

    editing?.let { record -> IntimacyEditSheet(record, loadPhoto = { container.repository.intimacyDao.photo(record.id) }, onSave = { changed, dirty, photo, callback -> vm.update(changed, dirty, photo, callback) }, onDelete = { editing = null; deleting = record }, onDismiss = { editing = null }) }
    deleting?.let { record -> ConfirmDialog(title = "删除这条记录？", message = "删除后不再计入日历与统计", confirmText = "删除", danger = true,
        onConfirm = { vm.delete(record); deleting = null }, onDismiss = { deleting = null }) }
}

@Composable
private fun IntimacyRow(record: IntimacyRecordEntity, onDelete: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 左侧一个中性圆点，不做露骨图标
        Box(
            Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(MistPurple.copy(alpha = 0.55f))
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "时长 ${intimacyOptionLabel(DurationOptions, record.durationCode)} · " +
                    "感受 ${intimacyOptionLabel(FeelingOptions, record.feelingCode)}",
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                if (record.protectionBool) "已采取保护措施" else "未采取保护措施",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            record.note?.takeIf { it.isNotBlank() }?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        IconButton(onClick = onDelete) {
            Icon(
                EaseIcons.DeleteOutline,
                "删除这条记录",
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
