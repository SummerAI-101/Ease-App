package com.healthdiary.app.ui.components

import com.healthdiary.app.ui.components.EaseIcon as Icon
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.ui.icons.EaseGlyph
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.ui.theme.LocalDarkTheme
import com.healthdiary.app.ui.theme.LocalEaseTokens

/**
 * 极简「记一笔」面板：
 * - 已有小易对话记账与长按 3 项快捷弧形菜单，点击「+」只需保留最轻量的 4 个高频日常入口；
 * - 一行 4 枚匀称圆角方徽（饮食 / 运动 / 饮水 / 体重）+ 底部轻量「告诉小易」入口条，干净克制、贴合当前主题。
 */
@Composable
fun QuickAddPanel(
    onDiet: () -> Unit,
    onWeight: () -> Unit,
    onWater: () -> Unit,
    onExercise: () -> Unit,
    onClose: () -> Unit,
    onAi: (() -> Unit)? = null,
    @Suppress("UNUSED_PARAMETER") onExpense: (() -> Unit)? = null,
    @Suppress("UNUSED_PARAMETER") onSleep: (() -> Unit)? = null,
    @Suppress("UNUSED_PARAMETER") onNote: (() -> Unit)? = null,
    @Suppress("UNUSED_PARAMETER") onAgenda: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val tokens = LocalEaseTokens.current
    val haptic = LocalHapticFeedback.current

    fun tap(action: () -> Unit): () -> Unit = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        action()
    }

    val actions = remember(onDiet, onExercise, onWater, onWeight) {
        listOf(
            QuickActionEntry("饮食", EaseIcons.Restaurant, onDiet),
            QuickActionEntry("运动", EaseIcons.DirectionsRun, onExercise),
            QuickActionEntry("饮水", EaseIcons.WaterDrop, onWater),
            QuickActionEntry("体重", EaseIcons.MonitorWeight, onWeight)
        )
    }

    SheetHeader("记一笔", onClose)

    Column(
        modifier = SheetBodyPadding.padding(top = 12.dp, bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. 极简 4 列日常快捷入口
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            actions.forEach { entry ->
                QuickDockItem(
                    entry = entry,
                    primary = colors.primary,
                    tileColor = tokens.overlay.tile,
                    dividerColor = tokens.overlay.divider,
                    dark = dark,
                    onClick = tap(entry.onClick),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 2. 轻量「告诉小易」单行引导条（弱化繁杂入口，自然衔接 AI 记账）
        if (onAi != null) {
            QuickXiaoYiStrip(
                primary = colors.primary,
                onPrimary = colors.onPrimary,
                tileColor = tokens.overlay.tile,
                dark = dark,
                onClick = tap(onAi)
            )
        }
    }
}

private data class QuickActionEntry(
    val label: String,
    val icon: EaseGlyph,
    val onClick: () -> Unit
)

@Composable
private fun QuickDockItem(
    entry: QuickActionEntry,
    primary: Color,
    tileColor: Color,
    dividerColor: Color,
    dark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val motion = rememberMotionEnabled()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && motion) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 560f),
        label = "quickDockScale"
    )
    val wellShape = RoundedCornerShape(18.dp)
    val iconTint = remember(colors.onSurface, primary, dark) {
        lerp(colors.onSurface, primary, if (dark) 0.44f else 0.56f)
    }
    val wellFill = remember(tileColor, primary, pressed, dark) {
        if (pressed) lerp(tileColor, primary, if (dark) 0.22f else 0.12f)
        else tileColor
    }

    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(wellShape)
                .background(wellFill, wellShape)
                .border(
                    width = 0.75.dp,
                    color = dividerColor.copy(alpha = if (dark) 0.50f else 0.72f),
                    shape = wellShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                glyph = entry.icon,
                contentDescription = entry.label,
                tint = iconTint,
                modifier = Modifier.size(23.dp)
            )
        }
        Text(
            text = entry.label,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun QuickXiaoYiStrip(
    primary: Color,
    onPrimary: Color,
    tileColor: Color,
    dark: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val motion = rememberMotionEnabled()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && motion) 0.975f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 560f),
        label = "quickXiaoYiScale"
    )
    val shape = RoundedCornerShape(16.dp)
    val stripBrush = remember(tileColor, primary, dark) {
        Brush.horizontalGradient(
            listOf(
                lerp(tileColor, primary, if (dark) 0.22f else 0.11f),
                lerp(tileColor, primary, if (dark) 0.10f else 0.05f)
            )
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(stripBrush, shape)
            .border(
                width = 0.75.dp,
                color = primary.copy(alpha = if (dark) 0.28f else 0.18f),
                shape = shape
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(primary),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                glyph = EaseIcons.AutoAwesome,
                contentDescription = null,
                tint = onPrimary,
                modifier = Modifier.size(15.dp)
            )
        }
        Text(
            text = "告诉小易",
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium,
            color = colors.onSurface,
            maxLines = 1
        )
        Text(
            text = "说一句话就能记",
            fontSize = 12.5.sp,
            color = colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Icon(
            glyph = EaseIcons.ChevronRight,
            contentDescription = null,
            tint = colors.onSurfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.size(17.dp)
        )
    }
}
