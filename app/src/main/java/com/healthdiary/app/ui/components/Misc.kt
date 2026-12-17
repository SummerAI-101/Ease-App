package com.healthdiary.app.ui.components

import com.healthdiary.app.ui.theme.SkinHeading
import com.healthdiary.app.ui.components.EaseText as Text

import androidx.compose.foundation.layout.heightIn

import com.healthdiary.app.ui.theme.wallpaperTextProtection

import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import com.healthdiary.app.ui.icons.EaseGlyph
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format

/**
 * 虚线圆角边框（自绘，Compose 没有现成的）。
 *
 * 用来圈「可以点、可以往里放东西」的区域：实线框太重、像已经分好组的卡片，
 * 什么都不画又只剩一个孤零零的图标浮在空白里。虚线正好表达「这里还没有内容，但可以操作」。
 *
 * 线宽的半个像素留在内侧：`drawRoundRect` 的描边是以路径为中心向两侧各扩一半，
 * 不留这个 inset 的话外半边会被画布裁掉，看着像线细了一号。
 */
fun Modifier.dashedBorder(
    color: Color,
    corner: Dp = 20.dp,
    strokeWidth: Dp = 1.5.dp,
    dash: Dp = 7.dp,
    gap: Dp = 6.dp
): Modifier = this.drawBehind {
    val stroke = strokeWidth.toPx()
    val inset = stroke / 2f
    drawRoundRect(
        color = color,
        topLeft = Offset(inset, inset),
        size = Size(size.width - stroke, size.height - stroke),
        cornerRadius = CornerRadius(corner.toPx()),
        style = Stroke(
            width = stroke,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash.toPx(), gap.toPx()), 0f)
        )
    )
}

/** 空状态提示 */
@Composable
fun EmptyState(
    icon: EaseGlyph,
    text: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            icon, contentDescription = null,
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(42.dp)
        )
        Spacer(Modifier.height(10.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** 数值步进器 */
@Composable
fun Stepper(
    value: Float,
    onValueChange: (Float) -> Unit,
    step: Float,
    min: Float = 0f,
    max: Float = Float.MAX_VALUE,
    digits: Int = 0,
    suffix: String = "",
    modifier: Modifier = Modifier
) {
    val active = MaterialTheme.colorScheme.primary
    val inactive = MaterialTheme.colorScheme.outline
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onValueChange((value - step).coerceAtLeast(min)) }, enabled = value - step >= min) {
            Icon(EaseIcons.Remove, "减少", tint = if (value - step >= min) active else inactive)
        }
        Box(Modifier.width(100.dp), contentAlignment = Alignment.Center) {
            Text(
                "${Format.num(value, digits)}$suffix",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
        IconButton(onClick = { onValueChange((value + step).coerceAtMost(max)) }, enabled = value + step <= max) {
            Icon(EaseIcons.Add, "增加", tint = if (value + step <= max) active else inactive)
        }
    }
}

/**
 * 全 App 统一子页面顶部栏规范：
 * - 高度：min 60.dp（与 ScrollingGlassHeader / 四大主页对齐）
 * - 左边距：start = 6.dp + 40.dp 返回热区（24.dp 左箭头，视觉靠边与正文 20.dp 节奏严格对齐）
 * - 间距与标题：2.dp 间距 + 19.sp SemiBold 单行省略，右边距 end = 16.dp
 */
@Composable
fun SubTopBar(title: String, onBack: () -> Unit, actions: @Composable () -> Unit = {}) {
    if (com.healthdiary.app.ui.theme.LocalOpenWallpaper.current && !com.healthdiary.app.ui.theme.LocalWallpaperGroup.current) {
        com.healthdiary.app.ui.theme.OpenWallpaperRegion { SubTopBar(title, onBack, actions) }
        return
    }
    TopBarGlassContainer {
        Row(
            Modifier
                .wallpaperTextProtection()
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .padding(start = 6.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PageBackButton(onBack)
            Spacer(Modifier.width(2.dp))
            SkinHeading(Modifier.weight(1f).padding(end = 6.dp)) { titleModifier ->
                Text(
                    title,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = titleModifier
                )
            }
            actions()
        }
    }
}

/** 全 App 统一返回箭头按钮（40dp 触区 + 24dp 细锐左尖括号，位置与大小全站一致）。 */
@Composable
fun PageBackButton(
    onBack: () -> Unit,
    description: String = "返回",
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    IconButton(onClick = onBack, modifier = Modifier.size(40.dp)) {
        Icon(
            EaseIcons.KeyboardArrowLeft,
            description,
            tint = tint,
            modifier = Modifier.size(24.dp)
        )
    }
}
