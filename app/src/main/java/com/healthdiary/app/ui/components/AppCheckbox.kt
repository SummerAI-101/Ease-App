package com.healthdiary.app.ui.components

import com.healthdiary.app.ui.icons.EaseIcons
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 勾选框：圆角方形 + 主题蓝勾选态。
 *
 * **刻意不用 M3 的 `Checkbox`**：那是系统原生外观（近直角、勾选时走一套自己的
 * 涟漪与尺寸），和本项目「细描边 + 大圆角 + 实心主题蓝」的语言对不上。
 *
 * 勾选/取消时勾号会弹一下（0.8 → 1.1 → 1.0，约 170ms）——勾选是个「有去无回」的
 * 确认动作，给一下手感比瞬间切换更容易让人确认自己点到了。
 *
 * @param onCheckedChange 传 null 表示「不自己处理点击」（整行已经可点、或只是展示状态），
 *        这时不带涟漪也不响应触摸，和 M3 `Checkbox` 的语义一致。
 */
@Composable
fun AppCheckbox(
    checked: Boolean,
    modifier: Modifier = Modifier,
    onCheckedChange: ((Boolean) -> Unit)? = null,
    size: Dp = 22.dp,
    /**
     * 画成**圆形**。默认 false（圆角方形，全站默认的那套语言）。
     *
     * 计划页四餐标题行右侧那个「这餐吃了没」的勾选要用圆形：
     * 它在一行文字的末尾，圆形读起来像「打勾」，而方形在一串文字右边会被当成输入框。
     * 加成参数而不是改默认形状——已经用上它的几处都是方形的语义。
     */
    circle: Boolean = false
) {
    val primary = MaterialTheme.colorScheme.primary
    // 圆角取边长的 ~30%：22dp 的框圆角约 7dp，一眼看出是圆角方形而不是圆形
    val shape = if (circle) CircleShape else RoundedCornerShape(size * 0.3f)

    val container by animateColorAsState(
        targetValue = if (checked) primary else Color.Transparent,
        animationSpec = tween(160, easing = FastOutSlowInEasing),
        label = "checkboxBg"
    )
    val border by animateColorAsState(
        targetValue = if (checked) primary else MaterialTheme.colorScheme.outline,
        animationSpec = tween(160, easing = FastOutSlowInEasing),
        label = "checkboxBorder"
    )

    val pop = remember { Animatable(1f) }
    // 首次组合时不要弹：弹层一打开，所有已勾选的行一起蹦一下会很吵
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(checked) {
        if (!settled) {
            settled = true
            pop.snapTo(1f)
        } else if (checked) {
            pop.snapTo(0.8f)
            pop.animateTo(1.1f, tween(80, easing = FastOutSlowInEasing))
            pop.animateTo(
                1f,
                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
            )
        } else {
            pop.snapTo(1f)
        }
    }

    Box(
        modifier
            .size(size)
            .clip(shape)
            .background(container)
            // 描边宽度恒为 2dp（未勾选时只是换个颜色）：宽度也参与测量，
            // 条件式地加减会让勾选前后尺寸差一点，整列复选框会跟着抖
            .border(2.dp, border, shape)
            .then(
                if (onCheckedChange == null) Modifier
                else Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onCheckedChange(!checked) }
            ),
        contentAlignment = Alignment.Center
    ) {
        if (checked) {
            Icon(
                EaseIcons.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .size(size * 0.68f)
                    .graphicsLayer {
                        scaleX = pop.value
                        scaleY = pop.value
                    }
            )
        }
    }
}
