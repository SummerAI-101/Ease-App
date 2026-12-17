package com.healthdiary.app.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.components.EaseHomeBrand
import com.healthdiary.app.ui.components.ScrollingGlassHeader
import com.healthdiary.app.ui.components.UnifiedDateBar

private val HomeToolbarHeight = 58.dp
internal const val HomeDateItemKey = "home-date-strip"

@Composable
internal fun HomeScrollLayout(
    state: LazyListState,
    date: String,
    onDate: (String) -> Unit,
    onChat: () -> Unit,
    horizontalPadding: Dp,
    dayProgress: (String) -> Float? = { null },
    content: @Composable (topInset: Dp, dateStrip: @Composable () -> Unit) -> Unit
) {
    ScrollingGlassHeader(
        state, minimumHeight = HomeToolbarHeight,
        heading = {
            Box(Modifier.fillMaxWidth().height(HomeToolbarHeight).padding(horizontal = horizontalPadding)) {
                Box(Modifier.align(Alignment.CenterStart)) { EaseHomeBrand(compact = true) }
                HomeXiaoyiGreeting(onChat, Modifier.align(Alignment.CenterEnd))
            }
        }
    ) { topInset ->
        content(topInset) { UnifiedDateBar(date, onDate, dayProgress = dayProgress) }
    }
}
