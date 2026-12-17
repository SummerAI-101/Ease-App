package com.healthdiary.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/**
 * 选择器的**弹跳刚度**。
 *
 * 需求写的是「全程 150-200ms」，但弹簧的收敛时间由刚度决定：
 * 用默认的 `StiffnessMedium`（1500）大约要 350ms 才稳住，缩到 200ms 就得把刚度拉到
 * 这个量级——再高过冲就没了，而「弹一下」正是这里要的手感。取 3000 作为折中：
 * 过冲仍然看得见，整段约 250ms。
 */
private const val BOUNCE_STIFFNESS = 3000f

/**
 * 选中时的图标弹跳：**0.9 → 过冲约 1.05 → 回落 1.0**。
 *
 * 只用一个 `Animatable` 就够了——`DampingRatioMediumBouncy`（阻尼比 0.5）从 0.9 弹向 1.0
 * 时本来就会过冲到 1.05 附近再回落，正好就是要的那条曲线；
 * 自己拆成「先到 1.05 再到 1.0」两段反而会弹两次。
 *
 * ⚠️ 只在**选中**（false → true）时播；取消选中直接回到 1.0，不播。
 * 所以 `selected` 必须是个稳定的布尔值，别传每次重组都变的东西。
 */
@Composable
fun rememberSelectionBounce(selected: Boolean): State<Float> {
    val scale = remember { Animatable(1f) }
    LaunchedEffect(selected) {
        if (selected) {
            scale.snapTo(0.9f)
            scale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = BOUNCE_STIFFNESS
                )
            )
        } else {
            scale.snapTo(1f)
        }
    }
    return scale.asState()
}

/**
 * 通用的「选项格子」：emoji 选择器、便便形态/颜色选择器都是它。
 *
 * **未选中态刻意不做灰色块填充**：一排选项如果每个都垫一块浅灰，
 * 整组看起来就是「一堆灰方块」，既沉闷又和已选中的项拉不开差距。
 * 现在未选中只有一圈很浅的细描边（融进卡面），选中才铺强调色浅底 + 加粗描边，
 * 一列扫下来「我选了哪个」是瞬间可辨的。
 *
 * 颜色过渡走 `animateColorAsState(150ms)`，切换时不会「啪」地跳一下。
 */
@Composable
fun SelectorTile(
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val bounce = rememberSelectionBounce(selected)
    val interaction = remember { MutableInteractionSource() }

    // ⚠️ 描边色用主题的 outlineVariant 而不是写死 #EEEEEE：后者在深色主题下
    // 会变成一道刺眼的白线（本项目同时支持暖白/纯白/深色三套）
    val idleBorder = MaterialTheme.colorScheme.outlineVariant
    val borderColor by animateColorAsState(
        targetValue = if (selected) accent else idleBorder,
        animationSpec = tween(150),
        label = "selectorBorder"
    )
    val background by animateColorAsState(
        targetValue = if (selected) accent.copy(alpha = 0.12f) else Color.Transparent,
        animationSpec = tween(150),
        label = "selectorBg"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (selected) 1.5.dp else 1.dp,
        animationSpec = tween(150),
        label = "selectorBorderW"
    )

    Column(
        modifier
            .graphicsLayer {
                scaleX = bounce.value
                scaleY = bounce.value
            }
            .clip(RoundedCornerShape(14.dp))
            .background(background)
            .border(borderWidth, borderColor, RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content
    )
}
