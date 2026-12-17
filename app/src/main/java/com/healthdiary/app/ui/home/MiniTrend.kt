package com.healthdiary.app.ui.home

import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.healthdiary.app.ui.icons.EaseGlyph
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.healthdiary.app.R
import com.healthdiary.app.ui.components.SoftCard
import com.healthdiary.app.ui.theme.AccentOk
import com.healthdiary.app.ui.theme.WaterColor
import com.healthdiary.app.util.Format
import com.healthdiary.app.util.TodayPlanEntry
import com.healthdiary.app.ui.components.CardTone

/**
 * 并排两格（喝水 / 运动）统一高度，保证底边对齐。
 *
 * 116dp → 128dp（2026-10-01）：两格底部都换成了 44dp 的整宽按钮，
 * 原来那个 26dp 的小胶囊放得进 116dp，44dp 的放不进——不加高会被裁掉半截。
 *
 * 128dp → 150dp（2026-10-04）：运动格改成「最多 2 条安排 + 一行『还有 N 项』」的列表。
 * 三行是内容上限，128dp 装不下（会把最后一行裁掉），所以两格一起加高。
 * ⚠️ 两格**必须同高**，所以喝水格会跟着变高一点——它内部靠 `weight` 吸收，
 * 表现是数字和按钮之间松了一点，不是多余的空白。
 */
private val TileHeight = 150.dp

/** 安排条目之间的间距（规格指定 8dp） */
private val ItemGap = 8.dp

// ---------------------------------------------------------------------------
// 今日喝水 / 今日运动 并排两格
// ---------------------------------------------------------------------------

/**
 * 并排两格的**统一外壳**：图标 + 标题在顶行，下面是各自的内容。
 *
 * 两格高度固定 [TileHeight]：内容长度不一样（「0.0 / 3.0 L」 vs 「暂无安排」），
 * 靠固定高度而不是靠内容撑，底边才对得齐。
 *
 * 内容用 `ColumnScope` 收尾，各格自己排上下顺序——**不要在壳里替它们插 Spacer**，
 * 那样两格的「数字在上还是按钮在上」就没法各按各的来了。
 */
@Composable
private fun TileShell(
    icon: EaseGlyph,
    accent: Color,
    title: String,
    /** 这一格的语义色档：喝水 Sky、运动 Green（两格共用这个外壳） */
    tone: CardTone,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** 标题行右侧的附加文字（运动格的完成进度「0/2」）。null = 不显示 */
    trailing: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    SoftCard(
        tone = tone,
        onClick = onClick,
        modifier = modifier.height(TileHeight),
        contentPadding = PaddingValues(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(20.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = accent, modifier = Modifier.size(13.dp))
            }
            Spacer(Modifier.width(6.dp))
            Text(
                title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            // 完成进度：小字、次要灰，不跟标题抢。**不用大号粗体**——那是旧版的写法
            if (trailing != null) {
                Text(
                    trailing,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        content()
    }
}

/** 喝水格：`0.0 / 3.0 L` + 一键 `+250ml`。点格子本身进喝水页 */
@Composable
fun WaterTile(
    waterMl: Int,
    goalMl: Int,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit,
    onQuickAdd: () -> Unit
) {
    TileShell(
        icon = EaseIcons.WaterDrop,
        accent = WaterColor,
        title = stringResource(R.string.home_water_tile),
        tone = CardTone.Sky,
        onClick = onOpen,
        modifier = modifier
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                Format.num(waterMl / 1000f, 1),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Spacer(Modifier.width(2.dp))
            Text(
                "/ ${Format.num(goalMl / 1000f, 1)} L",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        Spacer(Modifier.weight(1f))
        ActionPill(label = "+ 250 ml", accent = WaterColor, onClick = onQuickAdd)
    }
}

/**
 * 运动格。
 *
 * 两种形态：
 * - **有安排**：标题右侧挂完成进度「0/2」（小字次要灰），下面列出今日项目，**最多 2 条**；
 *   超过 2 条时最后一行是「还有 N 项 ›」。点条目右边的圈只切换完成状态，点其他地方进运动页。
 * - **没安排**：保持原样——「暂无安排」+ 整宽「+ 添加计划」。
 *
 * ⚠️ 列表用 `Arrangement.SpaceEvenly` 而不是「顶部对齐 + 底部留白」：
 * 卡片高度是跟喝水格绑死的固定值，1 条时若从顶部排下来，下半张卡就是一大片空白。
 * 均匀分布让 1 条居中、2 条刚好铺满，三种条数都不会出现「下半部分全空」。
 */
@Composable
fun ExerciseTile(
    /** 今日安排。**顺序即展示顺序**（由 `TodayExercisePlan.entries` 决定） */
    entries: List<TodayPlanEntry>,
    /**
     * 计划里配的运动时间（如 19:30）。来自「推荐设置 → ⏱ 运动时间」，
     * 是**整份计划一个**，不是逐条的时间；缺省 19:30。空串则不显示。
     */
    planTime: String,
    loading: Boolean,
    modifier: Modifier = Modifier,
    onAddPlan: () -> Unit,
    onOpenDetail: () -> Unit,
    onToggle: (TodayPlanEntry, Boolean) -> Unit
) {
    val total = entries.size
    val doneCount = entries.count { it.done }

    TileShell(
        icon = EaseIcons.DirectionsRun,
        accent = AccentOk,
        title = stringResource(R.string.home_exercise_tile),
        tone = CardTone.Blue,
        onClick = if (total > 0) onOpenDetail else onAddPlan,
        modifier = modifier,
        trailing = if (total > 0) "$doneCount/$total" else null
    ) {
        when {
            // 数据没读出来时留空，不写「暂无安排」——那两个字会让冷启动闪一下
            loading && total == 0 -> Unit

            total == 0 -> {
                Text(
                    stringResource(R.string.home_no_plan),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Spacer(Modifier.weight(1f))
                ActionPill(label = stringResource(R.string.home_add_plan), accent = AccentOk, onClick = onAddPlan)
            }

            else -> {
                Column(
                    Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.SpaceEvenly
                ) {
                    entries.take(2).forEach { e ->
                        ExercisePlanRow(
                            entry = e,
                            time = planTime,
                            onToggle = { onToggle(e, !e.done) }
                        )
                    }
                    if (total > 2) {
                        MoreRow(text = stringResource(R.string.home_more_items, total - 2), onClick = onOpenDetail)
                    }
                }
            }
        }
    }
}

/**
 * 一条今日安排：左边「名称 + 计划时间·时长」，右边完成圈。
 *
 * 副行只在**真有内容**时才出现：时间是计划里配的（空则不写），
 * 时长是 0 也不写——不凑一个「· 」的空壳出来。
 */
@Composable
private fun ExercisePlanRow(
    entry: TodayPlanEntry,
    time: String,
    onToggle: () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                entry.exerciseName,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                // 已完成：名称加删除线并变灰——和右边的实心绿圈是同一个意思，互相印证
                color = if (entry.done) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.onSurface,
                textDecoration = if (entry.done) TextDecoration.LineThrough else null,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val sub = listOfNotNull(
                time.takeIf { it.isNotBlank() },
                entry.minutes.takeIf { it > 0f }?.let { stringResource(R.string.home_minutes, Format.num(it, 0)) }
            ).joinToString(" · ")
            if (sub.isNotBlank()) {
                Text(
                    sub,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        ExerciseDoneCircle(done = entry.done, onClick = onToggle)
    }
}

/**
 * 完成状态圈：**未完成 = accent 空心圆，已完成 = 实心 accent + 白色对勾**。
 *
 * 视觉 20dp，外面套 32dp 的触区——不能再大了：这一行本身才 36dp 高，
 * 48dp 的触区会把行撑高、顶破卡片固定高度。
 *
 * 它是**内层 clickable**，会优先于卡片自己的 onClick 拿到点击，
 * 所以点圈只切状态、点别处才进运动页（和 `ActionPill` 同一套做法）。
 */
@Composable
private fun ExerciseDoneCircle(done: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(32.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (done) {
            Box(
                Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(AccentOk),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    EaseIcons.Check,
                    contentDescription = stringResource(R.string.toast_done),
                    tint = Color.White,
                    modifier = Modifier.size(13.dp)
                )
            }
        } else {
            Box(
                Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, AccentOk, CircleShape)
            )
        }
    }
}

/** 「还有 N 项 ›」——超过 2 条安排时的收尾行，点了进运动页 */
@Composable
private fun MoreRow(text: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = AccentOk,
            modifier = Modifier.weight(1f),
            maxLines = 1
        )
        Icon(
            EaseIcons.KeyboardArrowRight,
            null,
            tint = AccentOk,
            modifier = Modifier.size(14.dp)
        )
    }
}

/**
 * 格底那枚动作按钮：**整格宽、44dp 高**（2026-10-01 统一面板规范）。
 *
 * 原来是「按文字宽度撑开、约 26dp 高」的小胶囊，两只手指并排时很难点中，
 * 而且两格的按钮宽度不一致，底边看着是歪的。现在一律占满整格宽、等高。
 *
 * 视觉高度 44dp，外面再包一层 48dp 的触区（规格四：触摸区 ≥48dp）——
 * 44dp 和 48dp 差得不多，但这 4dp 正好是「拇指边缘蹭得到」和「蹭不到」的分界。
 */
@Composable
private fun ActionPill(label: String, accent: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = accent,
                maxLines = 1
            )
        }
    }
}
