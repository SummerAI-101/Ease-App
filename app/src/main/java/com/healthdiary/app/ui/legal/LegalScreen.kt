package com.healthdiary.app.ui.legal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.components.EaseSegmentedTabs
import com.healthdiary.app.ui.components.SubTopBar
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext

/**
 * 隐私政策 + 使用条款，**一页两个标签**。
 *
 * 两页内容都不长，原来是设置页里的两行（各带一句灰说明）。
 * 合并之后设置页只占一行，两个文本仍然都在，且进去就能来回切着看。
 *
 * 老路由 [com.healthdiary.app.ui.navigation.Routes.PRIVACY] /
 * [com.healthdiary.app.ui.navigation.Routes.TERMS] 分别落到对应的标签页上。
 */
@Composable
// The producer assigns value; the Compose lint detector misses this setter.
@android.annotation.SuppressLint("ProduceStateDoesNotAssignValue")
fun LegalScreen(container: AppContainer, navController: NavController, initialTab: Int = 0) {
    var tab by rememberSaveable { mutableIntStateOf(initialTab) }
    val context = LocalContext.current
    val documents = rememberLegalDocuments()
    var selectedNotice by rememberSaveable { mutableStateOf("COMPONENTS.txt") }
    val notices = remember(context) { context.assets.list("licenses").orEmpty().sorted() }
    val paragraphs by androidx.compose.runtime.produceState<List<String>>(emptyList(), tab, selectedNotice) {
        value = emptyList()
        if (tab == 2 && selectedNotice in notices) {
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                context.assets.open("licenses/$selectedNotice").bufferedReader().use { it.readText().chunked(2400) }
            }
        }
    }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val navBottom = com.healthdiary.app.ui.components.navigationBarBottomInset()
    com.healthdiary.app.ui.components.SubPageGlassScroll(
        title = "隐私与条款",
        onBack = { navController.popBackStack() },
        listState = listState
    ) { topInset ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = topInset, bottom = 24.dp + navBottom),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "legal_tabs") {
                LegalTabs(documents.map { it.first } + "开源许可", tab) { tab = it }
            }
            if (tab != 2) {
                documents[tab].second.lines().filter { it.isNotBlank() }.forEachIndexed { idx, para ->
                    item(key = "doc_${tab}_$idx") {
                        Text(
                            para, translate = false,
                            style = if (idx == 0) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
                            color = if (idx == 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                notices.forEach { name ->
                    item(key = name) {
                        val label = when (name) {
                            "COMPONENTS.txt" -> "组件与许可概览"
                            "Runtime-components.txt" -> "发布版依赖与版本"
                            "Runtime-notices.txt" -> "第三方原始声明"
                            else -> name
                        }
                        Text((if (selectedNotice == name) "−  " else "+  ") + label,
                            modifier = Modifier.fillMaxWidth().clickable {
                                selectedNotice = if (selectedNotice == name) "" else name
                            }.padding(vertical = 8.dp),
                            style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    if (selectedNotice == name) {
                        items(paragraphs.size) { index ->
                            Text(paragraphs[index], style = MaterialTheme.typography.bodySmall,
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Default, translate = false)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun rememberLegalDocuments(): List<Pair<String, String>> {
    val context = LocalContext.current
    val english = LocalConfiguration.current.locales[0]?.language == "en"
    return remember(context, english) {
        fun document(asset: String, chinese: String): String =
            if (english) context.assets.open(asset).bufferedReader().use { it.readText() } else chinese
        listOf("隐私政策" to document("privacy_en.txt", PRIVACY_TEXT),
            "使用条款" to document("terms_en.txt", TERMS_TEXT))
    }
}

@Composable
internal fun LegalTabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 4.dp)) {
        EaseSegmentedTabs(labels, selected, onSelect)
    }
}

/** 隐私政策（本地文本渲染，无需联网）。单独路由仍然可用 */
@Composable
fun PrivacyPolicyScreen(container: AppContainer, navController: NavController) {
    LegalScreen(container, navController, initialTab = 0)
}

/** 使用条款（本地文本渲染，无需联网）。单独路由仍然可用 */
@Composable
fun TermsScreen(container: AppContainer, navController: NavController) {
    LegalScreen(container, navController, initialTab = 1)
}

internal val PRIVACY_TEXT = "记录保存在本机。请妥善保管导出的备份文件。使用自行配置的 AI 服务时，相关输入、所选照片和分析所需记录会发送给所选服务商。汇率等联网查询会访问第三方服务。"
internal val TERMS_TEXT = "本应用用于个人记录。数据估算与 AI 建议仅供参考，不能替代专业诊疗。请定期导出备份。"
