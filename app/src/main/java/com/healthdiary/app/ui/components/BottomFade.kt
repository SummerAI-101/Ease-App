package com.healthdiary.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.theme.LocalEaseTokens

/** 底部渐隐带的高度（规格：28dp） */
val BottomFadeHeight = 28.dp

/** 渐隐带底端的最大不透明度（规格：92%） */
const val BottomFadeMaxAlpha = 0.92f

/**
 * 贴底栏顶部的一层**渐隐**：从「页面底色 0%」渐到「页面底色 92%」。
 *
 * 用途是让滚动内容在撞到底栏之前化开，而不是被底栏的顶边一刀切断。
 *
 * ## 为什么写成 `Modifier` 而不是一个 `Box`
 *
 * 它**往上多画 28dp，但不占布局高度**（`drawWithContent` 允许画出边界，父级也没裁）。
 * 摆成一个真的 28dp `Box` 会同时做错两件事：
 * 1. 底栏整体被顶高 28dp，内容跟着被推上去，衔接处**还是硬的**（只是硬在更高的位置）；
 * 2. 覆盖内容这件事根本没发生 —— 那 28dp 是底栏自己的地盘。
 *
 * ## 颜色
 *
 * 取当前主题的 `pageBottomColor`（页面背景渐变最底下那一档），**不是写死的白**。
 * 底色那端（92%）因此正好接上底栏背后透出来的页面底色，不会有第二道分界。
 *
 * ⚠️ 只有绘制、没有 `pointerInput`，所以**不拦截触摸** —— 这只防「滚动内容被切断」，
 * 不该顺手把底栏上面那一条变成点不到的。
 */
@Composable
fun Modifier.bottomFadeScrim(): Modifier {
    // A photo has no uniform page-bottom colour to fade into. Drawing outside the
    // bar here washed out the photo above it (92% theme fill over 28dp).
    if (com.healthdiary.app.ui.theme.LocalCustomWallpaper.current != null) return this
    val pageBottom = LocalEaseTokens.current.pageBottomColor
    return this.drawWithContent {
        drawContent()
        val h = BottomFadeHeight.toPx()
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    pageBottom.copy(alpha = 0f),
                    pageBottom.copy(alpha = BottomFadeMaxAlpha)
                ),
                startY = -h,
                endY = 0f
            ),
            topLeft = Offset(0f, -h),
            size = Size(size.width, h)
        )
    }
}
