package com.healthdiary.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.R
import com.healthdiary.app.ui.theme.LocalDarkTheme

/**
 * 极简静止启动页：
 * - 底色与窗口冷启动色（boot_bg / boot_bg_dark）完全一致，无色差跳变；
 * - 无 App 图标、无闪烁/渐变/流光动画，仅安静呈现品牌字标。
 */
@Composable
internal fun EaseLaunchScreen() {
    val dark = LocalDarkTheme.current
    val opening = stringResource(R.string.app_opening)
    val bgColor = if (dark) Color(0xFF1B2030) else Color(0xFFF5F5F9)
    val titleColor = if (dark) Color(0xFFF2F5FA) else Color(0xFF1D232A)
    val subtitleColor = if (dark) Color(0xFF9AA5B6) else Color(0xFF6B7582)

    Box(
        Modifier
            .fillMaxSize()
            .background(bgColor)
            .systemBarsPadding()
            .semantics { stateDescription = opening },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            EaseText(
                "Ease",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = 32.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.6.sp
                ),
                color = titleColor
            )
            EaseText(
                "轻盈记录 · 自在生活",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 12.5.sp,
                    letterSpacing = 2.6.sp,
                    fontWeight = FontWeight.Normal
                ),
                color = subtitleColor
            )
        }
    }
}
