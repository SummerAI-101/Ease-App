package com.healthdiary.app.ui.components

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import com.healthdiary.app.ui.icons.EaseGlyph
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.ui.theme.LocalOpenWallpaper

data class PageTab(@StringRes val labelRes: Int, val icon: EaseGlyph, val filledIcon: EaseGlyph)

internal val BottomTabHeight = LiquidGlassBarDefaults.DockHeight
internal val BottomTabVerticalPadding = LiquidGlassBarDefaults.BottomFloatGap

@Composable
fun PageBottomTabs(
    tabs: List<PageTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (tabs.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    val contrast = LocalOpenWallpaper.current
    val items = tabs.map { tab ->
        NavItem(
            label = stringResource(tab.labelRes),
            icon = tab.icon,
            selectedIcon = tab.filledIcon
        )
    }
    LiquidGlassBottomBar(
        items = items,
        selectedIndex = selectedIndex,
        onTabSelected = { index -> if (index != selectedIndex) onSelect(index) },
        modifier = modifier,
        includeNavigationBarInsets = false,
        activeTint = if (contrast) colors.onSurface else colors.primary
    )
}

@Composable
internal fun RowScope.RailTab(
    label: String,
    selected: Boolean,
    ink: Color,
    onClick: () -> Unit,
    icon: @Composable (Modifier, Color) -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val motion = rememberMotionEnabled()
    val lift by animateFloatAsState(
        targetValue = if (pressed && motion) 1f else 0f,
        animationSpec = if (motion) tween(if (pressed) 85 else 150, easing = FastOutSlowInEasing) else snap(),
        label = "tabLift"
    )
    val tint by animateColorAsState(ink, if (motion) tween(140) else snap(), label = "tabInk")
    Box(
        Modifier.weight(1f).fillMaxHeight().selectable(
            selected = selected, interactionSource = interaction,
            indication = null, role = Role.Tab, onClick = onClick
        ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier.graphicsLayer { translationY = -2.dp.toPx() * lift },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            icon(Modifier.size(23.dp).graphicsLayer {
                scaleX = 1f + .065f * lift
                scaleY = scaleX
            }, tint)
            EaseCompactText(
                label, style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Medium
                ),
                color = tint, maxLines = 1
            )
        }
    }
}
