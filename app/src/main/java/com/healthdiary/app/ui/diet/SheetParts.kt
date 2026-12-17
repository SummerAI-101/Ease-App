package com.healthdiary.app.ui.diet

import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.ui.components.LocalCardTone
import com.healthdiary.app.ui.components.LocalOverlayStyle

/** 面板正文左右内边距（拖动条和顶部留白由 `AppBottomSheet` 自带） */
internal val SheetSidePadding = 20.dp

/**
 * 面板里几个**不在 `Type.kt` 档位表上**的字号。
 *
 * 就近取值会差 4sp（档位里最接近 30 的是 26），大号数字差 4sp 肉眼一眼看得出来，
 * 所以在这里显式给，而不是硬塞进全局排版表 —— 那会连带影响所有用到该档位的界面。
 */
internal val SheetTitleSize = 18.sp
internal val SheetNumberSize = 30.sp
internal val SheetNoteSize = 13.sp

/**
 * 圆形「−」「＋」按钮。两个面板（数量面板 40dp、已添加面板 28dp）共用一份画法。
 *
 * ## 为什么手画而不是用 `EaseIcons.Add` / `Remove`
 *
 * 那两个图标自带一圈内边距：缩到 11~16dp 之后**实际笔画只有目标的六成左右**，
 * 和同一行里的其他元素不是一个视觉重量；而且它们的线宽是按 24 的视口定死的，
 * 缩放时线宽跟着缩，做不到「图标变小、笔画粗细单独控制」。
 * 这里笔画长度 = [glyphSize]、线宽单独给 [strokeWidth] —— 需求对两个面板分别指定了
 * 16dp/2dp 和 11dp/1.8dp，正是这套参数。
 */
@Composable
internal fun RoundGlyphButton(
    plus: Boolean,
    size: Dp,
    glyphSize: Dp,
    strokeWidth: Dp,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /**
     * 底色。null = 按场景自动取：
     * **在浮层里**用 `overlay.stepButton`（实色 #DDE5FF），浮层外才用 accent 16%。
     */
    background: Color? = null
) {
    val accent = LocalCardTone.current.accentNow
    val overlay = LocalOverlayStyle.current
    val fill = background ?: overlay?.stepButton ?: accent.copy(alpha = 0.16f)
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(fill)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            Modifier
                .size(glyphSize)
                .semantics { this.contentDescription = contentDescription }
        ) {
            val w = this.size.width
            val h = this.size.height
            val s = strokeWidth.toPx()
            // 横线：减号和加号都有
            drawLine(accent, Offset(0f, h / 2f), Offset(w, h / 2f), strokeWidth = s, cap = StrokeCap.Round)
            if (plus) {
                drawLine(accent, Offset(w / 2f, 0f), Offset(w / 2f, h), strokeWidth = s, cap = StrokeCap.Round)
            }
        }
    }
}
