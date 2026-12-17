package com.healthdiary.app.ui.notes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.components.*
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.util.DateUtils
import kotlin.math.abs

@Composable
fun NoteBooksScreen(container: AppContainer, navController: NavController) {
    val vm: NoteBooksViewModel = viewModel { NoteBooksViewModel(container.repository, container.settingsStore) }
    val notes by vm.notes.collectAsStateWithLifecycle()
    val earned by vm.earned.collectAsStateWithLifecycle()
    val today = DateUtils.today()
    LaunchedEffect(today) { vm.refresh() }
    LaunchedEffect(earned) { vm.markAllSeen() }
    var annual by remember { mutableStateOf(false) }
    val months = remember(today, earned, notes) { NoteBooks.shelfMonths(today, earned + NoteBooks.countByMonth(notes).keys) }
    val years = remember(today, months) { NoteBooks.shelfYears(today, months) }
    val keys = if (annual) years.map(NoteBooks::yearKey) else months
    val pager = rememberPagerState(pageCount = { keys.size })
    LaunchedEffect(annual) { pager.scrollToPage(0) }
    BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        val leafWidth = minOf(maxWidth - 80.dp, 300.dp)
        Column(Modifier.fillMaxSize()) {
            SubTopBar("我的本子", onBack = { navController.popBackStack() })
            Text("月初送你一本空白本子 慢慢写满自己的生活", modifier = Modifier.padding(horizontal = 24.dp),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.padding(horizontal = 24.dp, vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                EaseFilterChip(selected = !annual, onClick = { annual = false }, label = { Text("每月一本") })
                EaseFilterChip(selected = annual, onClick = { annual = true }, label = { Text("全年合订本") })
            }
            HorizontalPager(pager, Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(horizontal = 40.dp), pageSpacing = 20.dp) { index ->
                val key = keys[index]
                val distance = abs(pager.currentPage - index + pager.currentPageOffsetFraction).coerceAtMost(1f)
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    NoteBookCover(key, false, Modifier.width(leafWidth).aspectRatio(NOTEBOOK_PAGE_ASPECT)
                        .graphicsLayer { scaleX = 1f - distance * .14f; scaleY = scaleX; alpha = 1f - distance * .25f }
                        .clickable { navController.navigate(Routes.noteBookRead(key)) })
                }
            }
            keys.getOrNull(pager.currentPage)?.let { key ->
                val count = NoteBooks.notesOf(key, notes).size
                Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("${key.take(4)}年 · ${if (annual) "全年合订本" else "${monthNumber(key)}月"}", style = MaterialTheme.typography.titleLarge)
                    Text(if (annual) "全年 $count 篇笔记 · 按日期自动收录，随时翻阅" else "$count 篇笔记 · ${monthNumber(key)}月1日已送达",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    EasePrimaryButton(if (count == 0) "翻开本子 · 写下第一篇" else "翻开本子", { navController.navigate(Routes.noteBookRead(key)) }, Modifier.fillMaxWidth())
                    Text("左右滑动挑选本子 · 打开后像纸书一样翻页", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

