package com.healthdiary.app.ui.study

import com.healthdiary.app.ui.theme.SkinHeading
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.ui.theme.headingArt
import com.healthdiary.app.ui.theme.LocalMemberSkin
import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import com.healthdiary.app.ui.icons.EaseGlyph
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.R
import com.healthdiary.app.data.StudyRepository
import com.healthdiary.app.data.entity.StudyRecordEntity
import com.healthdiary.app.data.entity.StudyTimerEntity
import com.healthdiary.app.ui.components.EaseCard
import com.healthdiary.app.ui.components.EasePlusIcon
import com.healthdiary.app.ui.components.ProgressRing
import com.healthdiary.app.ui.theme.BluePrimary
import com.healthdiary.app.ui.theme.LocalDarkTheme
import com.healthdiary.app.ui.theme.LocalEaseTokens
import com.healthdiary.app.ui.theme.SubtleFill
import com.healthdiary.app.ui.theme.SubtleFillDark
import com.healthdiary.app.ui.theme.TextPrimary
import com.healthdiary.app.ui.theme.TextPrimaryDark
import com.healthdiary.app.ui.theme.TextSecondary
import com.healthdiary.app.ui.theme.TextSecondaryDark
import com.healthdiary.app.ui.theme.TextTertiary
import com.healthdiary.app.ui.theme.TextTertiaryDark
import com.healthdiary.app.util.DateUtils
import kotlinx.coroutines.delay

// ===========================================================================
// 知行模块的共用件
//
// ## 底色：不再自己铺一层
//
// 2026-10-09 之前这两页是全 App **唯一**不套 `EaseBackground` 的地方（自己铺纯白）。
// 现在统一交回给 App 根节点那一层（见 `MainActivity`）：页面自己**不画底**，
// 卡片走 `EaseCard` 的默认档（磨砂半透白）。
//
// ⚠️ 所以这一份里的**文字/强调色仍然取定值**（`theme/Color.kt`，亮暗各一套），
// 不读 `MaterialTheme.colorScheme` —— 知行是「品牌蓝 + 中性字色」这一套，
// 跟着六套主题漂反而不统一。深色是唯一例外，走对应的 Dark 值。
//
// ⚠️ 半透的卡片压在渐变底上才成立；谁要把 `StudyPageScaffold` 改回自己铺实底，
// 卡片就得跟着换 `EaseCard(solid = true)`，否则卡片会「浮不起来」。
// ===========================================================================

/** 数字等宽。大号计时/统计数字会逐秒、逐笔记地变，比例数字会把周围元素推来推去 */
internal const val TabularNums = "tnum"

/**
 * 计时数字的样式。
 *
 * ⚠️ `fontFeatureSettings` 是 **`TextStyle` 的属性，不是 `Text` 的参数** ——
 * 直接写成 `Text(…, fontFeatureSettings = "tnum")` 编译不过。
 */
internal fun clockTextStyle(
    size: TextUnit,
    color: Color,
    weight: FontWeight = FontWeight.Medium
): TextStyle = TextStyle(
    fontSize = size,
    fontWeight = weight,
    color = color,
    fontFeatureSettings = TabularNums
)

/** 知行两页的固定配色（亮/暗两套）。见文件头的说明 */
internal data class StudyPalette(
    val accent: Color,
    /** accent 10% —— 胶囊底、主按钮的浅色变体 */
    val accentSoft: Color,
    val onAccent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    /** 进度条底轨、40dp 图标块的底 */
    val track: Color,
    /** 卡片内部的分区线（行与行之间）。比描边还淡一档 */
    val divider: Color,
    val success: Color
)

private val StudyPaletteLight = StudyPalette(
    accent = BluePrimary,
    accentSoft = BluePrimary.copy(alpha = 0.10f),
    onAccent = Color.White,
    textPrimary = TextPrimary,
    textSecondary = TextSecondary,
    textTertiary = TextTertiary,
    track = SubtleFill,
    divider = Color(0xFFEEF1F6),
    success = Color(0xFF4CAF7A)
)

private val StudyPaletteDark = StudyPalette(
    // 深色下 BluePrimary(#3D6FE0) 压在暗底上偏闷，提亮一档
    accent = Color(0xFF7A9BF5),
    accentSoft = Color(0xFF7A9BF5).copy(alpha = 0.18f),
    onAccent = Color(0xFF0F1216),
    textPrimary = TextPrimaryDark,
    textSecondary = TextSecondaryDark,
    textTertiary = TextTertiaryDark,
    track = SubtleFillDark,
    divider = Color(0xFF262C36),
    success = Color(0xFF5FBE8F)
)

@Composable
internal fun studyPalette(): StudyPalette {
    val c = androidx.compose.material3.MaterialTheme.colorScheme
    val base = if (LocalDarkTheme.current) StudyPaletteDark else StudyPaletteLight
    return base.copy(accent = c.primary, accentSoft = c.primaryContainer, onAccent = c.onPrimary,
        textPrimary = c.onSurface, textSecondary = c.onSurfaceVariant,
        textTertiary = c.onSurfaceVariant.copy(alpha = .8f), track = c.primary.copy(alpha = .08f), divider = c.outlineVariant)
}

// ---------------------------------------------------------------------------
// 文案与数字
// ---------------------------------------------------------------------------

/**
 * 时长的**本地化**写法：「1 小时 30 分」/「1 h 30 min」。
 *
 * ⚠️ 和 `StudyStats.formatMinutes` 是**两个口径**，别互相替：
 * 那个在 util 层、拿不到 Context（通知、日志这类非 UI 场景都在用它），写死中文；
 * 界面上的时长一律走这一个。
 */
@Composable
internal fun studyMinutes(minutes: Int): String {
    val m = minutes.coerceAtLeast(0)
    return when {
        m == 0 -> stringResource(R.string.study_zero_minutes)
        m < 60 -> stringResource(R.string.study_minutes, m)
        m % 60 == 0 -> stringResource(R.string.study_hours, m / 60)
        else -> stringResource(R.string.study_hours_minutes, m / 60, m % 60)
    }
}

/** 秒 → 「1:23:45」/「23:45」。超过一小时才显示小时位 */
internal fun clockText(seconds: Long): String {
    val s = seconds.coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%02d:%02d".format(m, sec)
}

/**
 * 一条记录行下方那行小字：「计划名 · 15:00–15:01」。
 *
 * 计划没了就用**当时的名字快照**（`planName`）—— 计划被删掉时记录不会跟着走，
 * 只剩名字也读得出「当时学的是哪门」。名字也空才算「自由学习」。
 */
@Composable
internal fun recordSubtitle(record: StudyRecordEntity, showDate: Boolean): String {
    val plan = record.planName.ifBlank {
        if (record.planId == 0L) stringResource(R.string.study_free_study)
        else stringResource(R.string.study_deleted_plan)
    }
    val range = when {
        record.startHhmm.isNotBlank() && record.endHhmm.isNotBlank() ->
            "${record.startHhmm}–${record.endHhmm}"
        record.startHhmm.isNotBlank() -> record.startHhmm
        else -> ""
    }
    return listOf(
        if (showDate) DateUtils.display(record.date) else "",
        plan,
        range
    ).filter { it.isNotBlank() }.joinToString(" · ")
}

// ---------------------------------------------------------------------------
// 计时
// ---------------------------------------------------------------------------

/**
 * 计时器到 [now] 为止的**有效**秒数（暂停的那几段不算）。
 *
 * 定义**只有这一处**：首页的计时面板和计时页必须给出同一个数字，
 * 各写一遍迟早会出现「首页 25:00、计时页 25:03」。
 */
internal fun StudyRepository.effectiveSeconds(timer: StudyTimerEntity?, now: Long): Long =
    if (timer == null) 0L else effectiveMs(timer, now) / 1000L

/**
 * 每秒走一格的「当前时刻」。
 *
 * ⚠️ **只改这个本地 state，不写库、不查库**：库里那一行本来就是持久化的
 * （开始时刻 + 已结算时长 + 本段恢复时刻），秒表只是它的一个视图。
 * 「每秒给计数器 +1」那种写法一掉帧就越走越慢，最后记下来的和真实学习时间对不上。
 *
 * 暂停中 / 没有计时时不挂循环 —— 那两种状态下显示的数字本来就不该动。
 */
@Composable
internal fun rememberTimerNow(timer: StudyTimerEntity?): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(timer?.paused, timer?.resumedAt) {
        if (timer != null && timer.paused == 0) {
            while (true) {
                now = System.currentTimeMillis()
                delay(1000)
            }
        } else {
            now = System.currentTimeMillis()
        }
    }
    return now
}

/**
 * 圆环的进度。
 *
 * - 关联了计划、且计划有每日目标 → 按「已学 / 目标」算，封顶 100%。
 * - **没有目标（自由学习，或计划没设目标）→ 返回 1f**，调用方把环色降成淡蓝
 *   （「只做装饰」）。这里**不编一个「60 分钟」之类的参考值来凑进度** ——
 *   那一圈弧会读成「我才学了 40%」，而用户根本没有设过目标。
 */
internal fun studyRingProgress(elapsedSeconds: Long, targetMinutes: Int): Float =
    if (targetMinutes <= 0) 1f
    else (elapsedSeconds / 60f / targetMinutes).coerceIn(0f, 1f)

// ---------------------------------------------------------------------------
// 基础件
// ---------------------------------------------------------------------------

/**
 * 环形进度 + 中心内容。
 *
 * 环色：达成目标走绿、暂停降成三级灰、没设目标用淡蓝（表示「正在进行」而不是「进度」）。
 */
@Composable
internal fun StudyRing(
    size: Dp,
    progress: Float,
    ringColor: Color,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 5.dp,
    empty: Boolean = false,
    center: @Composable ColumnScope.() -> Unit
) {
    ProgressRing(
        progress = progress,
        modifier = modifier.size(size),
        ringColor = ringColor,
        strokeWidth = strokeWidth,
        empty = empty
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, content = center)
    }
}

/** 细进度条。知行里唯一的**线性**进度表达（环形留给计时） */
@Composable
internal fun StudyThinProgress(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 6.dp,
    color: Color? = null
) {
    val p = studyPalette()
    val shape = RoundedCornerShape(height / 2)
    Box(modifier.fillMaxWidth().height(height).clip(shape).background(p.track)) {
        Box(
            Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .height(height)
                .clip(shape)
                .background(color ?: p.accent)
        )
    }
}

internal val StudyContentInset = 20.dp

/** 知行顶栏，返回箭头、靠边距离与标题字号严格对齐全 App 统一 `SubTopBar` 规范。 */
@Composable
internal fun StudyTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val p = studyPalette()
    com.healthdiary.app.ui.components.TopBarGlassContainer {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(start = 6.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                com.healthdiary.app.ui.components.PageBackButton(
                    onBack = onBack,
                    description = stringResource(R.string.action_back),
                    tint = p.textPrimary
                )
                Spacer(Modifier.width(2.dp))
            } else {
                Spacer(Modifier.width(14.dp))
            }
            SkinHeading(Modifier.weight(1f).padding(end = 6.dp), LocalMemberSkin.current?.headingArt(Routes.STUDY)) { titleModifier ->
                Text(
                    title,
                    modifier = titleModifier,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = p.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            actions()
        }
    }
}

/**
 * 顶栏右侧 / 列表右侧的圆形图标按钮。36dp，卡片白底 + 0.5dp 描边，**线性图标**。
 *
 * 描边走 `outlineVariant` 而不是卡片描边：`tokens.cardBorder` 在暖白主题下是纯白，
 * 压在同样是白的按钮上等于没有边，36dp 的小圆会糊在背景里。
 */
@Composable
internal fun StudyCircleIconButton(
    icon: EaseGlyph,
    description: String,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    iconSize: Dp = 18.dp,
    tint: Color? = null,
    onClick: () -> Unit
) {
    val p = studyPalette()
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(LocalEaseTokens.current.cardFill)
            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, description, tint = tint ?: p.textSecondary, modifier = Modifier.size(iconSize))
    }
}

/** 首页专注卡的连续学习天数。 */
@Composable
internal fun StudyBadge(text: String, modifier: Modifier = Modifier) {
    val dark = LocalDarkTheme.current
    val p = studyPalette()
    val bg = if (dark) p.accentSoft else Color(0xFFE4E9FF)
    val ink = if (dark) p.accent else Color(0xFF3D5BD9)
    Box(
        modifier
            .clip(RoundedCornerShape(11.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(text, fontSize = 12.sp, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** 区块标题。右侧动作可省（[action] 带一个后缀箭头） */
@Composable
internal fun StudySectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: (() -> Unit)? = null,
    /** 动作后面跟一个「›」。列表区用「全部 ›」，任务区用纯加号按钮 */
    actionChevron: Boolean = false,
    /** 标题右侧的自定义按钮（「今日学习任务」的加号）。和 [action] 二选一 */
    trailing: (@Composable () -> Unit)? = null
) {
    val p = studyPalette()
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
        Spacer(Modifier.weight(1f))
        if (trailing != null) {
            trailing()
        } else if (action != null && onAction != null) {
            Row(
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 12.dp),  // 触区凑到 48dp
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(action, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = p.accent)
                if (actionChevron) {
                    // 把「下箭头」转 90° 当「›」用：省一个图标变体，也不必引两套图标
                    Icon(
                        EaseIcons.KeyboardArrowDown,
                        null,
                        tint = p.accent,
                        modifier = Modifier.size(14.dp).rotate(-90f)
                    )
                }
            }
        }
    }
}

/** 「正在学习中」前面那个呼吸的小蓝点。**只在确实进行中时才组合它**（无限动画不白挂） */
@Composable
internal fun BreathingDot(color: Color, size: Dp = 6.dp) {
    val transition = rememberInfiniteTransition(label = "studyDot")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Reverse),
        label = "studyDotAlpha"
    )
    Box(Modifier.size(size).clip(CircleShape).background(color.copy(alpha = alpha)))
}

// ---------------------------------------------------------------------------
// 列表卡：一张卡里若干行，行间 0.5dp 分隔线
// ---------------------------------------------------------------------------

/**
 * 列表卡：内容自己带内边距，所以卡片**不带内边距**。
 * 行与行之间用 [StudyRowDivider] 手插 —— 只有调用方知道哪两行之间该有线。
 */
@Composable
internal fun StudyListCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier.fillMaxWidth(), content = content)
}

/** 列表卡内的行间分隔线。0.5dp 是**有意**的：1dp 在浅色卡上是一道明显的横杠 */
@Composable
internal fun StudyRowDivider(modifier: Modifier = Modifier) {
    val p = studyPalette()
    Box(modifier.fillMaxWidth().height(0.5.dp).background(p.divider))
}

/**
 * 长按手势（点击可选）。
 *
 * 用 `combinedClickable` 而不是自己写 `pointerInput`：它自带涟漪与无障碍的「长按」动作。
 * 和 `ChatScreen` 里那个同名扩展是同一套做法（那边是私有的，这里不能复用）。
 */
@OptIn(ExperimentalFoundationApi::class)
private fun Modifier.longPressable(onClick: () -> Unit, onLongClick: () -> Unit): Modifier =
    combinedClickable(onClick = onClick, onLongClick = onLongClick)

/** 列表卡内一行的通用内边距 */
internal val StudyRowPadding = PaddingValues(horizontal = 4.dp, vertical = 12.dp)

/**
 * 一条学习记录（首页「最近学习记录」和记录页共用同一种行）。
 *
 * ```
 *   Java 基础                                45 分钟
 *   计划名 · 15:00–15:01
 * ```
 *
 * ⚠️ 记录页按日期分了组，组标题里已经有日期，所以那里传 [showDate] = false；
 * 首页混着好几天，非今天的要自己带上日期。
 */
@Composable
internal fun StudyRecordRow(
    record: StudyRecordEntity,
    /** 这个日期下面已经有分组标题了，行里就不再重复写日期 */
    showDate: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    /** 长按 = 删除（记录页用）。传了就同时带上无障碍的长按动作 */
    onLongClick: (() -> Unit)? = null
) {
    val p = studyPalette()
    val tap = when {
        onClick != null && onLongClick != null -> Modifier.longPressable(onClick, onLongClick)
        onClick != null -> Modifier.clickable(onClick = onClick)
        else -> Modifier
    }
    Row(
        modifier
            .fillMaxWidth()
            .then(tap)
            .padding(StudyRowPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                record.content,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = p.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val sub = recordSubtitle(record, showDate)
            if (sub.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    sub,
                    fontSize = 12.sp,
                    color = p.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(
            studyMinutes(record.minutes),
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = p.accent,
            maxLines = 1
        )
    }
}

// ---------------------------------------------------------------------------
// 下拉菜单（计划选择 / 全部计划 / 加号菜单）
// ---------------------------------------------------------------------------

/** 菜单按锚点周围的空间定位，选项过多时可滚动。 */
@Composable
internal fun StudyDropdown(
    expanded: Boolean,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    com.healthdiary.app.ui.components.EaseGlassDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier.widthIn(min = 168.dp, max = 280.dp).heightIn(max = 240.dp),
        content = content
    )
}

/** 下拉菜单里的一项。左图标可选（线性），[selected] 的用强调色 */
@Composable
internal fun StudyDropdownItem(
    label: String,
    modifier: Modifier = Modifier,
    icon: EaseGlyph? = null,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    val p = studyPalette()
    Row(
        modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, null, tint = p.textSecondary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(
            label,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            color = if (selected) p.accent else p.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}

/**
 * 胶囊：可选中的下拉触发器（计划名 ⌄ / 全部计划 ⌄）。
 * 底走卡片同款的半透白，压在渐变底上和卡片是一个材质。
 */
@Composable
internal fun StudySelectPill(
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val p = studyPalette()
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier
            .height(36.dp)
            .clip(shape)
            .background(LocalEaseTokens.current.cardFill)
            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(start = 12.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            modifier = Modifier.weight(1f, fill = false),
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = if (enabled) p.textPrimary else p.textTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (enabled) {
            Spacer(Modifier.width(4.dp))
            Icon(
                EaseIcons.KeyboardArrowDown,
                null,
                tint = p.textSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 按钮
// ---------------------------------------------------------------------------

/** 主按钮：实心品牌蓝 + 白字，胶囊形（圆角恒为高度的一半） */
@Composable
internal fun StudyPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 48.dp
) {
    val p = studyPalette()
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(height / 2))
            .background(p.accent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = p.onAccent, maxLines = 1)
    }
}

/**
 * 圆形图标按钮：暂停/继续那颗，以及把内容填满的实心档。
 * 描边档走卡片白 + 0.5dp 边，和其余小圆按钮同一个材质。
 */
@Composable
internal fun StudyCircleButton(
    icon: EaseGlyph,
    highlighted: Boolean,
    size: Dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val p = studyPalette()
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(if (highlighted) p.accent else LocalEaseTokens.current.cardFill)
            .then(
                if (highlighted) Modifier
                else Modifier.border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon, null,
            tint = if (highlighted) p.onAccent else p.accent,
            modifier = Modifier.size(size * 0.42f)
        )
    }
}

/**
 * 页面外壳：状态栏留白 + 一个纵向容器。
 *
 * ⚠️ **刻意不铺底色**：全 App 的底由 `MainActivity` 那层 `EaseBackground` 负责
 * （用户换了背景图时那一层也换）。这里再铺一层实底会把背景图和渐变一起盖掉。
 * 想改知行页面的底色，去改主题，不要改这里。
 */
@Composable
internal fun StudyPageScaffold(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        content = content
    )
}

/** Shared footer describing complete backup and sync coverage. */
@Composable
internal fun StudyLocalOnlyFooter(modifier: Modifier = Modifier) {
    val p = studyPalette()
    Text(
        stringResource(R.string.study_local_only),
        fontSize = 12.sp,
        color = p.textTertiary,
        modifier = modifier.fillMaxWidth().padding(top = 4.dp)
    )
}

/** 空态行：一张卡 + 一句说明（首尾两页的空态长得一样） */
@Composable
internal fun StudyEmptyHint(text: String, modifier: Modifier = Modifier) {
    val p = studyPalette()
    Box(modifier.fillMaxWidth().heightIn(min = 64.dp), contentAlignment = Alignment.Center) {
        Text(
            text,
            fontSize = 13.sp,
            color = p.textTertiary,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
}

/** 40dp 的淡色图标块（任务行左侧）。线性图标 + track 底 */
@Composable
internal fun StudyIconBlock(icon: EaseGlyph, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val p = studyPalette()
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(p.track),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = p.accent, modifier = Modifier.size(size * 0.45f))
    }
}

/** 任务行右侧那颗「开始」小圆钮（36dp，实心淡蓝 + 线性播放图标） */
@Composable
internal fun StudyPlayButton(
    description: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val p = studyPalette()
    Box(
        modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(p.accentSoft)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            EaseIcons.PlayArrow, description,
            tint = p.accent, modifier = Modifier.size(18.dp)
        )
    }
}

/**
 * 圆形加号按钮（「今日学习任务」标题右侧那颗 30dp）。
 *
 * **加号一律走 [EasePlusIcon]**：`EaseIcons.Add` 自带一圈内边距，
 * 缩到 14dp 之后实际笔画只有七八 dp，和旁边 15sp 的标题不是一个视觉重量。
 */
@Composable
internal fun StudyPlusButton(
    description: String,
    modifier: Modifier = Modifier,
    size: Dp = 30.dp,
    iconSize: Dp = 14.dp,
    onClick: () -> Unit
) {
    val p = studyPalette()
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(p.accentSoft)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        EasePlusIcon(color = p.accent, contentDescription = description, size = iconSize)
    }
}

/** 小状态胶囊（任务行右侧的「学习中」） */
@Composable
internal fun StudyStatePill(text: String, modifier: Modifier = Modifier) {
    val p = studyPalette()
    Box(
        modifier
            .clip(RoundedCornerShape(13.dp))
            .background(p.accentSoft)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(text, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = p.accent, maxLines = 1)
    }
}
