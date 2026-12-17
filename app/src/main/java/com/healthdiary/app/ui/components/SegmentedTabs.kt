package com.healthdiary.app.ui.components

import com.healthdiary.app.ui.theme.wallpaperSurface

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.ui.theme.LocalEaseTokens

/** 分段胶囊的高度（选中块和两个选项都按它排） */
private val SegmentHeight = 36.dp
private val SegmentGap = 4.dp

/**
 * 分段胶囊：两个等宽选项，选中块**滑动**过去。
 *
 * ## 为什么不直接用 Material3 的 `PrimaryTabRow`
 *
 * 那个自带一条铺满屏幕宽度的底条和一条蓝色下划线指示条 —— 在满屏卡片的页面里
 * 那两样东西都很重，而且和其它页面的圆角语言对不上（见需求）。
 *
 * ## 滑动靠的是一个绝对定位的指示块
 *
 * 不用 `animateColorAsState` 给两个选项各染一次色：那样切换是「淡入淡出」，
 * 不是「一块滑过去」。这里用 `BoxWithConstraints` 量出容器宽度，算出每格宽，
 * 再让指示块 `offset` 平移 —— 选项文字始终压在上面不动。
 *
 * ⚠️ 宽度必须在**去掉容器内边距之后**量：`padding(4.dp)` 写在 `BoxWithConstraints` 之前，
 * 所以里面拿到的 `maxWidth` 已经是减过的，两格 = `(maxWidth - gap) / 2`。
 */
@Composable
fun EaseSegmentedTabs(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (labels.size < 2) return
    if (com.healthdiary.app.ui.theme.LocalOpenWallpaper.current) {
        com.healthdiary.app.ui.theme.OpenWallpaperRegion(modifier) {
            androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth().selectableGroup()) {
                labels.forEachIndexed { index, label ->
                    androidx.compose.foundation.layout.Column(
                        Modifier.weight(1f).selectable(index == selectedIndex, role = Role.Tab) { onSelect(index) }
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(label, fontWeight = if (index == selectedIndex) FontWeight.SemiBold else FontWeight.Normal)
                        Box(Modifier.padding(top = 6.dp).width(18.dp).height(2.dp)
                            .background(if (index == selectedIndex) MaterialTheme.colorScheme.onSurface else androidx.compose.ui.graphics.Color.Transparent))
                    }
                }
            }
        }
        return
    }
    // ⚠️ 2026-10-11：这三支原来写死成 `SoftBlue*`（固定的浅蓝底轨 + 蓝字）。
    // 后果是**切到纸感 / 玻璃，这个分段控件还是那支冷蓝**，压在白卡上像另一套 App 的控件。
    // 现在全部走主题：底轨 = 浮层/卡片的「凹槽色」，选中块 = 浮层实底，文字 = 主色。
    //
    // 这样三套主题各自成立：纸感是暖灰轨 + 白块 + 金棕字，玻璃是冷蓝轨 + 白块 + 蓝字。
    val tokens = LocalEaseTokens.current
    val overlay = LocalOverlayStyle.current
    val track = overlay?.tile ?: tokens.wellFill
    val selectedBg = overlay?.fill ?: tokens.cardFill
    val selectedInk = MaterialTheme.colorScheme.primary

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .then(if (com.healthdiary.app.ui.theme.LocalCustomWallpaper.current != null)
                Modifier.wallpaperSurface() else Modifier.background(track))
            .padding(4.dp)
    ) {
        val itemWidth = (maxWidth - SegmentGap * (labels.size - 1)) / labels.size
        val measurer = androidx.compose.ui.text.rememberTextMeasurer()
        val density = androidx.compose.ui.platform.LocalDensity.current
        val heights = labels.map { label ->
            val style = measuredTextStyle(label, MaterialTheme.typography.bodyMedium)
            measurer.measure(label, style = style, constraints = androidx.compose.ui.unit.Constraints(
                maxWidth = with(density) { (itemWidth - 12.dp).roundToPx().coerceAtLeast(1) })).size.height
        }
        val contentHeight = with(density) { (heights.maxOrNull() ?: 0).toDp() }
        val safeHeight = maxOf(SegmentHeight, contentHeight + 12.dp)
        val target = itemWidth * selectedIndex + SegmentGap * selectedIndex
        val shift by animateDpAsState(
            targetValue = target,
            animationSpec = tween(200),
            label = "segmentShift"
        )

        // 选中块：白色实底 + 0.5dp 浅描边。**画在文字下面**，所以它的位移
        // 看起来就是「一块滑过去」，而不是两个选项各自变色
        Box(
            Modifier
                .offset(x = shift)
                .width(itemWidth)
                .height(safeHeight)
                .clip(RoundedCornerShape(10.dp))
                .background(selectedBg)
                .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
        )

        Row(
            Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(SegmentGap)
        ) {
            labels.forEachIndexed { i, label ->
                val on = i == selectedIndex
                Box(
                    Modifier
                        .weight(1f)
                        .height(safeHeight)
                        .clip(RoundedCornerShape(10.dp))
                        .selectable(on, role = Role.Tab) { onSelect(i) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (on) FontWeight.Medium else FontWeight.Normal,
                        color = if (on) selectedInk else MaterialTheme.colorScheme.onSurfaceVariant,
                        softWrap = true,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
