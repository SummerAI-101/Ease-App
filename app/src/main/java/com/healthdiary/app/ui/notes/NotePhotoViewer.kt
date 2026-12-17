package com.healthdiary.app.ui.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.components.EaseDialog as Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
internal fun NotePhotoViewer(paths: List<String>,initial: Int,onClose: () -> Unit) {
    val pager=rememberPagerState(initialPage=initial.coerceIn(0,paths.lastIndex),pageCount={paths.size})
    Dialog(onDismissRequest=onClose,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Column(Modifier.fillMaxSize().background(Color(0xFF191919)).systemBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                Text("${pager.currentPage+1} / ${paths.size}",color=Color.White)
                TextButton(onClick=onClose) { Text("关闭",color=Color.White) }
            }
            HorizontalPager(pager,Modifier.fillMaxWidth().weight(1f)) { page ->
                NotePhoto(paths[page],Modifier.fillMaxSize().padding(12.dp),background=Color.Transparent)
            }
        }
    }
}
