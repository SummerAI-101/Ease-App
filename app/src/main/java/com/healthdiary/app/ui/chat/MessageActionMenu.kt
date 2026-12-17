package com.healthdiary.app.ui.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import com.healthdiary.app.ui.icons.EaseGlyph
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.theme.LocalDarkTheme
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties

/**
 * 长按菜单里的一项动作。
 *
 * 用户消息支持重新编辑、重新发送和删除；助手消息支持删除。
 */
data class MessageAction(
    val label: String,
    val icon: EaseGlyph,
    /** 破坏性动作（删除）用偏红的字色，和普通动作拉开区别 */
    val destructive: Boolean = false,
    val onSelect: () -> Unit
)

/**
 * 深色胶囊浮层。
 *
 * ## 为什么不是一个白色方块菜单
 *
 * 白底菜单贴在气泡旁边，看起来像「页面上多出来一块内容」——用户第一眼不会意识到
 * 那是个**悬浮的操作层**。豆包/微信那类应用的做法是：接近黑色的半透明胶囊压在上面，
 * 白字，带阴影，紧贴被长按的那条。视觉上一眼就能分清「这是弹出来的、点别处就没了」。
 *
 * 透明度取 0.92（需求要求 ≥0.85）：再高就看不见下面的内容、失去「浮在之上」的观感，
 * 再低则白字在浅色背景上会发灰、读不清。
 */
// ⚠️ 2026-10-11：这三个原来是写死的 `#1F1F1F` / 白 / 浅红。
//
// 写死的后果是**切主题这块菜单纹丝不动**——纸感主题下页面上全是暖白纸面，
// 长按消息却弹出一块冷黑胶囊，一眼就看得出它不属于这套界面（用户报的
// 「部分浮层或菜单仍保留旧颜色」就是这类）。
//
// 现在底色取 `colorScheme.inverseSurface`：它在浅色主题下是**该主题自己的深色**
// （纸感 → 暖棕黑，暖白/玻璃 → 蓝灰黑），深色主题下反过来是浅色面板。
// 内容色取 `inverseOnSurface`，和底色永远是一对由主题保证对比度的搭档。
//
// 「深色胶囊 + 白字」这个**设计**没变（见上面那段为什么不做白色方块菜单），
// 变的只是「深色由谁来定」。

/** 菜单内容色（图标）。在液态玻璃表面上保持清晰高对比度 */
@Composable
private fun menuContent(): Color = MaterialTheme.colorScheme.onSurface

/**
 * 破坏性动作（删除）的着色。
 */
@Composable
private fun menuDanger(): Color = MaterialTheme.colorScheme.error

/**
 * 把菜单放在被长按元素的**正上方**、水平居中对齐；上方空间不够就翻到下方。
 *
 * 位置由 [PopupPositionProvider] 算，而不是把菜单塞进列表项里：
 * 列表项在 LazyColumn 里会被裁剪，靠 `offset` 挪出去的浮层会被裁掉一半。
 * `calculatePosition` 能拿到 `popupContentSize`，所以宽度是量出来的、不是猜的——
 * 以后菜单多一项，「居中」依然准。
 */
private class AboveBelowPositionProvider(
    private val anchor: IntRect,
    private val gapPx: Int
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset = menuPosition(anchor, windowSize, popupContentSize, gapPx)
}

/**
 * 菜单该放在哪儿。**抽成纯函数是为了能测**——「位置对不对」在这台机器上
 * 只能靠人眼看截图，而这个函数是整块交互里最容易写错、也最容易悄悄错的部分
 * （居中差几十像素、该翻上去却压在屏幕外，肉眼扫一眼未必看得出来）。
 *
 * 规则：
 * 1. 水平**居中于锚点**；
 * 2. 优先放锚点**正上方**；上方放不下就翻到下方；
 * 3. 两头都放不下（菜单比可视区还高，理论上不会发生）就贴住底边——
 *    能看见比看不见强。
 */
internal fun menuPosition(
    anchor: IntRect,
    windowSize: IntSize,
    popupContentSize: IntSize,
    gapPx: Int
): IntOffset {
    val maxX = (windowSize.width - popupContentSize.width).coerceAtLeast(0)
    val x = (anchor.center.x - popupContentSize.width / 2).coerceIn(0, maxX)

    val above = anchor.top - popupContentSize.height - gapPx
    val y = if (above >= 0) {
        above
    } else {
        (anchor.bottom + gapPx).coerceAtMost((windowSize.height - popupContentSize.height).coerceAtLeast(0))
    }
    return IntOffset(x, y)
}

/**
 * 长按后弹出的胶囊菜单。
 *
 * @param expanded 由外部的「当前长按的是哪一条」驱动
 * @param anchor   被长按元素在**窗口**坐标系里的位置，由调用方用 `onGloballyPositioned` 抓
 * @param actions  要显示的动作，横向排列
 */
@Composable
fun MessageActionMenu(
    expanded: Boolean,
    anchor: IntRect,
    onDismiss: () -> Unit,
    actions: List<MessageAction>
) {
    val appear = remember { MutableTransitionState(false) }
    LaunchedEffect(expanded) { appear.targetState = expanded }
    if (!appear.currentState && !appear.targetState) return
    val gap = with(LocalDensity.current) { 8.dp.roundToPx() }
    Popup(popupPositionProvider = AboveBelowPositionProvider(anchor, gap), onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true, dismissOnClickOutside = true, dismissOnBackPress = true)) {
        AnimatedVisibility(visibleState = appear,
            enter = scaleIn(tween(160), initialScale = 0.86f) + fadeIn(tween(160)),
            exit = scaleOut(tween(140), targetScale = 0.92f) + fadeOut(tween(140)), label = "messageMenu") {
            com.healthdiary.app.ui.components.LiquidGlassSurface(
                shape = RoundedCornerShape(50),
                elevation = 12.dp,
                fillAlpha = .58f,
                blurRadius = 12.dp,
                refraction = 10.dp,
                showRim = true
            ) {
                Row(
                    Modifier.height(46.dp).padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    actions.forEachIndexed { index, action ->
                        if (index > 0) Spacer(
                            Modifier.width(1.dp).fillMaxHeight(.42f).background(menuContent().copy(alpha = .14f))
                        )
                        MenuActionItem(action)
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuActionItem(action: MessageAction) {
    val tap = remember { MutableInteractionSource() }
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .clickable(interactionSource = tap, indication = null) { action.onSelect() }
            .size(44.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        val tint = if (action.destructive) menuDanger() else menuContent()
        Icon(
            action.icon,
            action.label,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
    }
}
