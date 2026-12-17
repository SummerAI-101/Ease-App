@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.healthdiary.app.ui.profile

import com.healthdiary.app.ui.components.EaseToolbarButton

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.material3.TextButton
import com.healthdiary.app.ui.components.*
import com.healthdiary.app.ui.icons.EaseIcons
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.components.SectionTitle
import com.healthdiary.app.ui.components.SoftCard
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.components.EaseAlertDialog

/**
 * 「识别反馈」：把用户标过「不对」的识别结果按名称汇总。
 *
 * 存在的意义是**闭环**——标记本身不产生价值，看到「宫保虾球 认错 ×5」之后
 * 才知道该去补数据、还是该换个更强的模型。App 全本地无上报，这是唯一能积累这类结论的地方。
 */
@Composable
fun ScanFeedbackScreen(
    container: AppContainer,
    navController: NavController
) {
    val vm: ScanFeedbackViewModel = viewModel { ScanFeedbackViewModel(container) }
    val groups by vm.groups.collectAsStateWithLifecycle()
    val total by vm.total.collectAsStateWithLifecycle()
    var confirmClear by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<ScanFeedbackGroup?>(null) }

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val navBottom = com.healthdiary.app.ui.components.navigationBarBottomInset()
    com.healthdiary.app.ui.components.SubPageGlassScroll(
        title = "识别反馈",
        onBack = { navController.popBackStack() },
        listState = listState,
        actions = {
            if (total > 0) {
                EaseToolbarButton(EaseIcons.DeleteOutline, "清空", { confirmClear = true }, tint = MaterialTheme.colorScheme.error)
            }
        }
    ) { topInset ->
        if (total == 0) {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(start = 24.dp, top = topInset, end = 24.dp, bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    "还没有标记过",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "在识别结果里点「识别不对？」就能记下来。攒够几条之后，" +
                        "这里会告诉你哪几样最常认错 —— 是该补食物库，还是该换个更强的模型。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@SubPageGlassScroll
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = topInset, bottom = 24.dp + navBottom),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item { Text("这是问题统计 · 不代表AI已经自动学习", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            item { DesignSection("最常标记的问题") }
            items(groups, key = { it.name }) { group ->
                DesignRow(EaseIcons.PhotoCamera, group.name, group.reasons.entries.joinToString(" · ") { it.key + " " + it.value + "次" }, group.count.toString() + "次") { selected = group }
            }
            item { EaseSecondaryButton(onClick = { confirmClear = true }, modifier = Modifier.fillMaxWidth()) { Text("清空反馈") } }

        }
    }

    selected?.let { group -> AppBottomSheet(onDismiss = { selected = null }, scrollable = true) {
        SheetHeader(group.name, { selected = null })
        Column(Modifier.padding(horizontal = 20.dp)) {
            DesignNotice("问题统计", "累计 " + group.count + " 次标记。仅在本机汇总，不会自动训练AI。")
            DesignSection("问题类型")
            group.reasons.forEach { (reason, count) -> Text(reason + " · " + count + "次", fontSize = 12.sp, modifier = Modifier.padding(vertical = 6.dp)) }
            Text(group.matchedName?.let { "曾匹配库内条目：" + it } ?: "尚未匹配库内条目", fontSize = 11.sp, modifier = Modifier.padding(vertical = 10.dp))
            if (group.models.isNotEmpty()) Text("使用过的模型：" + group.models.joinToString("、"), fontSize = 11.sp)
        }
    } }
    if (confirmClear) {
        EaseAlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("清空识别反馈") },
            text = { Text("确定清空全部 $total 条反馈记录吗？") },
            confirmButton = {
                TextButton(onClick = {
                    vm.clearAll()
                    confirmClear = false
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("取消") }
            }
        )
    }
}
