package com.healthdiary.app.ui.components

import com.healthdiary.app.ui.theme.SkinHeading
import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import com.healthdiary.app.ui.icons.EaseGlyph
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.ui.theme.LocalEaseTokens

/**
 * 底部面板的**统一件**（2026-10-01 用户定稿）。
 *
 * 三个「+」面板（首页「记一笔」、饮食「添加食物」、运动「添加运动」）原来各写各的，
 * 视觉上彼此不像一家人。这里把**壳、标题行、行容器、行、格子、主按钮、胶囊**
 * 一次抽出来，三个面板只负责填内容。
 *
 * ## 2026-10-11：这一套原来**完全不跟主题**
 *
 * 在这之前，这一层的颜色全是写死的：图标固定 `#4C6FE0`、行容器固定冷灰
 * `SubtleFill`、文字固定冷灰 `TextPrimary`。后果就是用户报的那件事——
 * **页面已经切到纸感 / 玻璃，点开「+」面板还是原来那套冷白灰**，两块东西不像一个 App。
 *
 * 现在每一档都从主题令牌取（[LocalOverlayStyle] 由 `AppBottomSheet` 提供）：
 *
 * | 元素 | 取色 |
 * |---|---|
 * | 行容器 / 格子底 | 浮层的 `tile`（纸感是暖灰、玻璃是冷蓝、中性是浅灰） |
 * | 标题 / 副标题 | `colorScheme.onSurface / onSurfaceVariant` |
 * | 分隔线 / 拖动条 | 浮层的 `divider` |
 * | 图标 / 胶囊 / 主按钮 | `LocalCardTone.accentNow` |
 *
 * ## 硬规则（改的时候别破）
 *
 * - **面板内部只有一个强调色**：图标、胶囊、主按钮全部走 `LocalCardTone`。
 *   ⚠️ 2026-10-11 之前图标用的是写死的 `#4C6FE0`，而胶囊/主按钮早就跟着 tone 走了——
 *   于是运动页那个面板是「蓝图标 + 绿胶囊 + 绿按钮」，同一块面板里两个色系。
 *   现在统一成一个；
 * - 行容器与格子圆角 16dp；
 * - 标题 16sp 中等、副标题 13sp，**都只用 `FontWeight.Medium`**——
 *   中文在 700 字重下会被系统伪粗，边缘发毛（见 `Type.kt` 的说明）。
 */

private val SheetRowShape = RoundedCornerShape(16.dp)

/** 浮层内部那块「浅底」的实色；不在浮层里时退回主题的 `wellFill` */
@Composable
private fun fillColor(): Color =
    LocalOverlayStyle.current?.tile ?: LocalEaseTokens.current.wellFill

/** 主文字。走 `colorScheme`，纸感的暖字、深色的亮字都在里面 */
@Composable
private fun titleColor(): Color = MaterialTheme.colorScheme.onSurface

/** 副文字 */
@Composable
private fun subColor(): Color = MaterialTheme.colorScheme.onSurfaceVariant

/** 浮层内部的分隔线 / 拖动条。纸感是暖灰、玻璃是冷蓝灰 */
@Composable
private fun dividerColor(): Color =
    LocalOverlayStyle.current?.divider ?: MaterialTheme.colorScheme.outlineVariant

/** 面板内的强调色（图标 / 胶囊 / 主按钮）。见上面「只有一个强调色」那条 */
@Composable
private fun accentColor(): Color = LocalCardTone.current.accentNow

/** 面板的左右边距（用户指定 20dp） */
private val SheetPadH = 20.dp

/** 行高（用户指定 64dp） */
private val RowHeight = 64.dp

/** 网格格子高（用户指定 88dp） */
private val CellHeight = 88.dp

/** Material 的最小触控目标。看得见的东西可以比它小，「能点到」的区域不行 */
private val TouchTarget = 48.dp

@Composable
private fun Modifier.sheetPress(onClick: () -> Unit): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val motion = rememberMotionEnabled()
    val scale by animateFloatAsState(
        targetValue = if (motion && pressed) .975f else 1f,
        animationSpec = tween(110, easing = CubicBezierEasing(.23f, 1f, .32f, 1f)),
        label = "sheetItemPress"
    )
    return clickable(interactionSource = interaction, indication = androidx.compose.material3.ripple(), onClick = onClick)
        .graphicsLayer { scaleX = scale; scaleY = scale }
}

/**
 * 面板的拖动条：36dp × 4dp。
 *
 * 传 `AppBottomSheet(dragHandle = ...)` 用。**尺寸固定 36×4**（三个面板才长得一模一样），
 * 颜色跟随主题的浮层分隔线（2026-10-11 之前写死 #D5D9E2，在暖纸面板上会显出一圈冷调）。
 */
@Composable
fun sheetDragHandle(): @Composable () -> Unit = {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .width(36.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(dividerColor())
        )
    }
}

/**
 * 底部弹层标题。标题与正文之间留出统一间距。
 *
 * ⚠️ **右上角那枚关闭图标 2026-10-01 已按用户要求去掉**——面板只靠
 * 「点面板外区域」和「下滑」关闭。`onClose` 参数保留，是因为调用方还要用它
 * 做「选完某一项后自动收起」；只是界面上不再画那枚叉。
 */
@Composable
fun SheetHeader(title: String, onClose: () -> Unit) {
    SheetHeaderWithAction(title, action = null)
}

@Composable
internal fun SheetHeaderWithAction(title: String, @androidx.annotation.DrawableRes art: Int? = null, action: (@Composable () -> Unit)?) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = SheetPadH, end = 12.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SkinHeading(Modifier.weight(1f, fill = action == null), art) { titleModifier ->
            Text(
                title,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 21.sp),
                fontWeight = FontWeight.SemiBold,
                color = titleColor(),
                modifier = titleModifier,
                maxLines = if (action == null) 1 else 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        action?.invoke()
    }
}

/** 面板正文的左右边距。底部让出系统手势区 + 16dp 由 `AppBottomSheet` 的 insets 负责 */
val SheetBodyPadding = Modifier.padding(start = SheetPadH, end = SheetPadH)

/**
 * 一整块圆角容器：浮层内的浅底、16dp 圆角，里面若干行。
 *
 * 行与行之间用 [SheetRowDivider] 隔开，**不要每行各套一张卡**——
 * 那样一列下来会变成「五张灰卡」，而不是「一块列表」。
 */
@Composable
fun SheetRowGroup(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(SheetRowShape)
            .background(fillColor()),
        content = content
    )
}

/** 行之间的 1dp 浅分割线。左边缩进 20dp，别顶到圆角上 */
@Composable
fun SheetRowDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = 20.dp)
            .height(1.dp)
            .background(dividerColor())
    )
}

/**
 * 列表里的一行：左侧**强调色线条图标**（不带彩色底）、中间标题 + 一行副标题、右侧灰箭头。
 *
 * [trailing] 非空时用它替掉箭头（「今日打卡」已打卡时那枚绿对勾走这里）。
 * [enabled] = false 时整行仍然可点（需求：已打卡那行「点击没有反应也不要变灰」），
 * 只是不进 [onClick]——所以是 `onClick` 里自己判，不用 `clickable(enabled=false)`。
 */
@Composable
fun SheetRow(
    icon: EaseGlyph,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(RowHeight)
            .sheetPress(onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = accentColor(), modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = titleColor(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = subColor(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        if (trailing != null) trailing() else Icon(
            EaseIcons.KeyboardArrowRight,
            null,
            tint = subColor(),
            modifier = Modifier.size(18.dp)
        )
    }
}

/**
 * 2×2 网格里的一格：中性底、圆角 16dp、88dp 高。
 * 图标（24dp 蓝）在左上，标题 + 一行副标题在下方。
 */
@Composable
fun SheetCell(
    icon: EaseGlyph,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier
            .height(CellHeight)
            .clip(SheetRowShape)
            .background(fillColor())
            .sheetPress(onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Icon(icon, null, tint = accentColor(), modifier = Modifier.size(24.dp))
        Spacer(Modifier.weight(1f))
        Text(
            title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = titleColor(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(1.dp))
        Text(
            subtitle,
            style = MaterialTheme.typography.labelMedium,
            color = subColor(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * 面板底部的主操作按钮：整行宽、48dp 高、20dp 圆角、**tone.accent 实心 + 白字**。
 * **始终可点**（需求），校验不通过时由调用方决定点下去做什么。
 *
 * 2026-10-02：底色从写死的 `SheetBlue` 改成当前面板的 tone.accent（面板跟随所在页面的 tone），
 * 圆角 24 → 20dp（和卡片一套语汇）。
 */
@Composable
fun SheetPrimaryButton(label: String, onClick: () -> Unit) {
    // 2026-10-02：实现挪到 EaseButtons.kt 的 EasePrimaryButton——面板里的主按钮和
    // 页面里的主按钮是同一件东西，不能两处各写一份配色（改一处会漂）
    EasePrimaryButton(
        label = label,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    )
}

/**
 * 面板里的一枚胶囊：选中蓝底白字，未选中中性底深灰字。
 *
 * **看得见的药丸是 36dp 高，可点区域是 48dp 高**——外面那层透明的 Box 专门用来
 * 把触摸区补到 Material 的最小触控目标（规格四：触摸区 ≥48dp）。药丸本身做到 48dp
 * 就太胖了，面板里一排胶囊会显得很笨重，所以只能这样「视觉 36 / 触区 48」。
 *
 * 水波纹挂在外层，圆角取和药丸同一个 18dp：不这么写的话，波纹会比药丸高出 6dp
 * 而且是个直角矩形，看起来像点错了控件。
 *
 * 文字 13sp 单行。
 */
@Composable
fun SheetChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier
            .defaultMinSize(minHeight = TouchTarget)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .defaultMinSize(minHeight = 36.dp)
                .clip(RoundedCornerShape(18.dp))
                // 2026-10-02：跟着当前 tone 走。未选中不再是「浅灰块」——
                // 一排未选中的胶囊就是一片灰，正是这个 App 反复要消灭的那个模式
                .background(
                    if (selected) LocalCardTone.current.accentNow
                    else LocalCardTone.current.accentNow.copy(alpha = 0.15f)
                )
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp),
                fontWeight = FontWeight.Medium,
                color = if (selected) Color.White else LocalCardTone.current.accentNow,
                maxLines = 1
            )
        }
    }
}

/** 胶囊之间统一的横向间距 */
val SheetChipGap = Arrangement.spacedBy(8.dp)
