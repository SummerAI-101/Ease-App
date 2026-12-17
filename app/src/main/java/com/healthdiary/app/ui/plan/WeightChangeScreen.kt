package com.healthdiary.app.ui.plan

import com.healthdiary.app.ui.icons.EaseIcons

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
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.healthdiary.app.ui.components.SectionTitle
import com.healthdiary.app.ui.components.SoftCard
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.components.WeightGaugeCard
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.ui.theme.AccentOk
import com.healthdiary.app.ui.theme.AccentTarget
import com.healthdiary.app.ui.theme.AccentWeight
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format

/**
 * 体重变化：初始 → 当前 → 目标 的完整进度。
 *
 * 弧仪表**直接复用首页那张卡的组件**（`components/WeightGauge.kt`）——
 * 两边各画一遍的话，弧的粗细、渐变、圆点行为迟早对不上，
 * 而用户会把它们当成同一个东西。下面是同一份数据的另一种读法：把「走到哪了」
 * 拆成几个能对得上的数。
 */
@Composable
fun WeightChangeScreen(container: AppContainer, navController: NavController) {
    WeightOverviewScreen(container, navController)
}

/** 两段体重之间的差。正数=还要减，负数=已经超出目标 */
@Composable
private fun DeltaRow(label: String, delta: Float, caption: String, accent: Color) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(accent)
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(caption, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            "${if (delta < 0) "↑ " else ""}${Format.weight(kotlin.math.abs(delta))} kg",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (delta < 0) MaterialTheme.colorScheme.error else accent
        )
    }
}

@Composable
private fun ProgressBar(progress: Float, pct: Int) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        if (progress > 0.01f) {
            Box(
                Modifier
                    .fillMaxWidth(progress)
                    .height(10.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(AccentOk)
            )
        }
    }
}
