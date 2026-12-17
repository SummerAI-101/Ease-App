package com.healthdiary.app.ui.profile

import com.healthdiary.app.ui.navigation.openTool
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.healthdiary.app.ui.components.EaseActionButton
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.icons.EaseIcons

@Composable
internal fun AllToolsSection(
    ids: List<String>,
    navController: NavController,
    onIdsChange: (List<String>) -> Unit,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit
) {
    val container = (androidx.compose.ui.platform.LocalContext.current.applicationContext as com.healthdiary.app.HealthDiaryApp).container
    var pickerOpen by remember { mutableStateOf(false) }
    val toolIds = remember(ids) { ids.distinct().filter { toolById(it)?.inGrid == true } }

    // 箭头转 180°，而不是换成另一个图标：展开/收起是同一件事的两个方向，
    // 转过去比「换个图标」更容易看出是同一个按钮
    val arrowTurn by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "allToolsArrow"
    )

    com.healthdiary.app.ui.theme.WallpaperColumn {
        ProfileSectionHeader("常用工具", onTitleClick = { onExpandedChange(!expanded) }) {
            EaseActionButton("整理", EaseIcons.Organize, onClick = { pickerOpen = true })
            EaseActionButton(
                if (expanded) "收起" else "展开",
                EaseIcons.Fold,
                onClick = { onExpandedChange(!expanded) },
                iconRotation = arrowTurn
            )
        }

        // 高度渐变 + 淡入，而不是 `if (expanded)`：几格图标突然蹦出来会顶一下下面的内容
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(tween(250, easing = LinearOutSlowInEasing)) +
                fadeIn(tween(200, easing = FastOutSlowInEasing)),
            exit = shrinkVertically(tween(250, easing = LinearOutSlowInEasing)) +
                fadeOut(tween(150, easing = FastOutSlowInEasing))
        ) {
            if (toolIds.isEmpty()) {
                Text(
                    "还没有加入任何工具，点「整理」选择",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                )
            } else {
                ProfileToolGrid(
                    ids = toolIds,
                    modifier = Modifier.fillMaxWidth(),
                    scrollable = false,
                    onReorder = onIdsChange,
                    onPick = { tool -> navController.openTool(container, tool.route, singleTop = true) }
                )
            }
        }
    }

    if (pickerOpen) {
        FavoriteToolsSheet(
            selected = toolIds,
            onConfirm = { onIdsChange(it); pickerOpen = false },
            onDismiss = { pickerOpen = false }
        )
    }
}
