@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.healthdiary.app.ui.intimacy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.data.entity.DurationOptions
import com.healthdiary.app.data.entity.FeelingOptions
import com.healthdiary.app.data.entity.intimacyOptionLabel
import com.healthdiary.app.data.entity.intimacyTagLabel
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.R
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.DesignSegments
import com.healthdiary.app.ui.components.CalorieBarChart
import com.healthdiary.app.ui.components.DesignRow
import com.healthdiary.app.ui.components.DesignSection
import com.healthdiary.app.ui.components.EmptyArt
import com.healthdiary.app.ui.components.EmptyStateArt
import com.healthdiary.app.ui.components.RollingNumber
import com.healthdiary.app.ui.components.SheetHeader
import com.healthdiary.app.ui.components.enterStagger
import com.healthdiary.app.ui.components.fillRange
import com.healthdiary.app.ui.components.rememberEnterProgressState
import com.healthdiary.app.ui.theme.MistPurple
import com.healthdiary.app.util.DateUtils

@Composable
fun IntimacyStatsScreen(container: AppContainer, navController: NavController) {
    IntimacyStatsContent(container = container, navController = navController)
}

@Composable
private fun IntimacyStatsContent(container: AppContainer, navController: NavController) {
    val vm: IntimacyStatsViewModel = viewModel { IntimacyStatsViewModel(container) }
    val rangeDays by vm.rangeDays.collectAsStateWithLifecycle()
    val rangeRecords by vm.rangeRecords.collectAsStateWithLifecycle()
    val monthCount by vm.monthCount.collectAsStateWithLifecycle()
    val emptyMessage = stringResource(R.string.intimacy_stats_empty)
    val records = rangeRecords?.takeIf { it.days == rangeDays }?.records
    val modeGroups = remember(records) { records.orEmpty().groupBy { it.protection } }
    val tagCounts = remember(records) {
        records.orEmpty().flatMap { it.tagList }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(10)
    }
    var selectedMode by remember(rangeDays) { mutableStateOf<Int?>(null) }

    val enter = rememberEnterProgressState(identity = rangeDays)

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val navBottom = com.healthdiary.app.ui.components.navigationBarBottomInset()
    com.healthdiary.app.ui.components.SubPageGlassScroll(
        title = "统计",
        onBack = { navController.popBackStack() },
        listState = listState
    ) { topInset ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = topInset, bottom = 24.dp + navBottom),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                DesignSegments(
                    labels = listOf("近 30 天", "近 90 天"),
                    selected = if (rangeDays == 30) 0 else 1,
                    onSelect = { vm.setRangeDays(if (it == 0) 30 else 90) },
                    modifier = Modifier.enterStagger(enter, index = 0, riseDp = 8.dp)
                )
            }

            if (records != null) {
                val rangeCount = records.size
                item {
                    Text("本时段记录", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.Bottom) {
                        RollingNumber(
                            rangeCount.toDouble(),
                            identity = rangeDays,
                            formatter = { it.toInt().toString() },
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(" 次", fontSize = 11.sp, modifier = Modifier.padding(bottom = 6.dp))
                    }
                    Text("本月累计 $monthCount 次", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (records.isEmpty()) {
                    item {
                        EmptyStateArt(
                            art = EmptyArt.MOON,
                            text = emptyMessage,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp)
                                .enterStagger(enter, index = 1, riseDp = 8.dp),
                            accent = MistPurple
                        )
                    }
                } else {
                    item {
                        val series = remember(records, rangeDays) {
                            fillRange(rangeDays, records.groupingBy { it.date }.eachCount())
                        }
                        CalorieBarChart(
                            daily = series,
                            target = -1f,
                            grow = enter.value,
                            barColor = MistPurple,
                            emptyMessage = emptyMessage
                        )
                    }
                    item {
                        DesignSection("方式与保护措施分布")
                        listOf(
                            1 to "双人 · 已采取保护措施",
                            0 to "双人 · 未采取保护措施",
                            2 to "单人自慰"
                        ).forEach { (code, label) ->
                            modeGroups[code]?.let { group ->
                                val count = group.size
                                DesignRow(EaseIcons.FavoriteBorder, label, "$count 次 · ${count * 100 / rangeCount}%") {
                                    selectedMode = code
                                }
                            }
                        }
                    }
                    if (tagCounts.isNotEmpty()) {
                        item {
                            DesignSection("玩法与偏好分布")
                            tagCounts.forEach { (code, count) ->
                                DesignRow(
                                    EaseIcons.AutoAwesome,
                                    intimacyTagLabel(code),
                                    "$count 次 · 占记录 ${count * 100 / rangeCount}%"
                                ) {}
                            }
                        }
                    }
                }
            }
        }
    }
    selectedMode?.let { code ->
        val group = modeGroups[code] ?: return@let
        val title = when (code) {
            2 -> "单人自慰"
            1 -> "双人 · 已采取保护措施"
            else -> "双人 · 未采取保护措施"
        }
        AppBottomSheet(onDismiss = { selectedMode = null }, scrollable = true) {
            SheetHeader(title, { selectedMode = null })
            Column(Modifier.padding(horizontal = 20.dp)) {
                group.forEach { record ->
                    DesignSection(DateUtils.display(record.date))
                    Text(
                        intimacyOptionLabel(DurationOptions, record.durationCode) + " · " + intimacyOptionLabel(FeelingOptions, record.feelingCode),
                        fontSize = 12.sp
                    )
                    record.tagsSummary.takeIf { it.isNotBlank() }?.let {
                        Text(
                            it,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    record.note?.takeIf { it.isNotBlank() }?.let { Text(it, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp)) }
                }
            }
        }
    }
}
