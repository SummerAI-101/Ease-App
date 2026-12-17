package com.healthdiary.app.ui.agenda

import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.data.AgendaDaySummary
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.util.DateUtils

/**
 * 「本周安排」：未来 7 天哪几天有安排、哪几天空着。
 *
 * 这一页存在的唯一理由是**提前规划**——用户在首页或行程页看到
 * 「本周还有 3 天没有安排」，点进来一眼看到是哪几天，再点进去安排。
 * 所以它刻意不做月历（格子里写不下「忙不忙」），也刻意不显示完成状态
 * （那是回看用的，不是规划用的）。
 *
 * ⚠️ 计数**只算用户自己安排的事**，天天都在的常规任务单独标成「仅常规任务」。
 * 把常规任务混进条数的话，每一天都是「2 件事」，这个视图就没有任何信息量了。
 */
@Composable
fun AgendaWeekScreen(container: AppContainer, navController: NavController) {
    val vm: AgendaWeekViewModel = viewModel { AgendaWeekViewModel(container) }
    val days by vm.days.collectAsStateWithLifecycle()

    val scrollState = rememberScrollState()
    val navBottom = com.healthdiary.app.ui.components.navigationBarBottomInset()
    com.healthdiary.app.ui.components.SubPageGlassScroll(
        title = "本周安排",
        onBack = { navController.popBackStack() },
        scrollState = scrollState
    ) { topInset ->
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(start = 20.dp, top = topInset, end = 20.dp, bottom = navBottom)
        ) {
            val range = if (days.size >= 2) {
                "${DateUtils.display(days.first().date)} - ${DateUtils.display(days.last().date)}"
            } else {
                ""
            }
            if (range.isNotBlank()) {
                Text(
                    range,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(2.dp))
            }
            Text(
                "只统计你自己安排的行程，每日的常规任务不计在内",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline
            )

            Spacer(Modifier.height(14.dp))

            days.forEachIndexed { i, day ->
                key(day.date) { WeekRow(day, i) { openDay(navController, day.date) } }
                if (i < days.lastIndex) Hairline()
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}

/**
 * 点某一天 → 进那一天的行程页。
 *
 * `popUpTo(AGENDA_WEEK, inclusive)` 把这一页摘掉：否则返回栈会变成
 * 「行程 → 本周 → 行程」，用户从新那天按返回会退回本周页，再返回才回到原来那天——
 * 中间那层本周页在「已经选好日期」之后就没有用了。
 */
private fun openDay(navController: NavController, date: String) {
    navController.navigate(Routes.agenda(date)) {
        popUpTo(Routes.AGENDA_WEEK) { inclusive = true }
    }
}

@Composable
private fun WeekRow(day: AgendaDaySummary, index: Int, onClick: () -> Unit) {
    val today = DateUtils.today()
    val isToday = day.date == today
    // 每行一次性的淡入错开，没有循环动画
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        appear.animateTo(1f, tween(240, delayMillis = (index * 30).coerceAtMost(180), easing = FastOutSlowInEasing))
    }

    Row(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = appear.value
                translationY = (1f - appear.value) * 8.dp.toPx()
            }
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.width(76.dp)) {
            Text(
                when {
                    isToday -> "今天"
                    day.date == DateUtils.addDays(today, 1) -> "明天"
                    else -> day.weekday
                },
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal,
                color = if (isToday) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface
            )
            Text(
                DateUtils.display(day.date),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline
            )
        }

        // 有安排的日子给一枚小圆点：扫一眼就知道「哪几天是满的」，
        // 不用逐行读右边的文字
        Box(
            Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(
                    if (day.planned > 0) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outlineVariant
                )
        )
        Spacer(Modifier.width(10.dp))

        Text(
            dayLabel(day),
            style = MaterialTheme.typography.bodyMedium,
            color = when {
                day.planned > 0 -> MaterialTheme.colorScheme.onSurface
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.weight(1f)
        )

        Icon(
            EaseIcons.KeyboardArrowRight,
            null,
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(18.dp)
        )
    }
}

/** 「3 件」/「仅常规任务」/「暂无安排」。三档必须分得清，否则「没有安排」会被读成「什么都没有」 */
private fun dayLabel(day: AgendaDaySummary): String = when {
    day.planned > 0 -> "${day.planned} 件"
    day.routineOnly -> "仅常规任务"
    else -> "暂无安排"
}

/** 行程之间的分隔：一条淡到几乎看不见的线，比留白更能表达「这些是一伙的」 */
@Composable
private fun Hairline() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    )
}
