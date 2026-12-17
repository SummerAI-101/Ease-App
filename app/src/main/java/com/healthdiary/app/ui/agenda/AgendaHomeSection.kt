package com.healthdiary.app.ui.agenda

import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import com.healthdiary.app.data.AppContainer
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.ui.theme.SoftGreenLight
import com.healthdiary.app.ui.theme.SoftGreenDark
import com.healthdiary.app.ui.theme.SoftGreenTextLight
import com.healthdiary.app.ui.theme.SoftGreenTextDark
import com.healthdiary.app.ui.theme.LocalDarkTheme
import com.healthdiary.app.ui.components.EasePlusIcon
import androidx.compose.ui.unit.sp
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.components.SoftCard
import com.healthdiary.app.ui.components.performRecordHaptic
import com.healthdiary.app.ui.theme.AccentOk
import com.healthdiary.app.util.AgendaEntry
import com.healthdiary.app.util.AgendaPlan
import com.healthdiary.app.ui.components.CardTone
import com.healthdiary.app.ui.components.cardTitleColor

/** 首页最多显示几条。再多就该去行程页了——首页不是第二个行程页 */
private const val HOME_MAX_ROWS = 4

/**
 * 首页的「今日计划」模块。
 *
 * ```
 * ┌───────────────────────────────────────────────┐
 * │ 今日计划                                0 / 2  │
 * │ ───────────────────────────────────────────── │
 * │ 07:00  🏃 记录体重                  未完成  ›  │
 * │ ───────────────────────────────────────────── │
 * │ 07:10  ✓ ~~今日打卡~~                已完成  ›  │
 * └───────────────────────────────────────────────┘
 * ```
 *
 * ## 2026-10-01 两处改动
 *
 * 1. **进白卡**。原来是直接落在页面底色上的一段清单（当时刻意「不套卡片」，
 *    怕首页变成一堆卡片堆叠）。规格改了：这一块现在包进一张正常的 `SoftCard`，
 *    和上面两张主卡是同一层。
 * 2. **已完成的行留在原地打删除线**，不再滤掉。原来只显示未完成项——
 *    于是有个自相矛盾的表现：把最后一项勾掉之后整块内容「清空」，
 *    用户看不到自己刚做完什么。现在做完的行划一道线留在原处，
 *    「今天做了什么」和「还差什么」在同一眼里。
 *
 * ## 两个点击区
 *
 * - **整行** → [onOpenEntry]（进这一项对应的功能页）
 * - **右侧那枚状态胶囊** → [onToggle]（勾选/取消）
 *
 * 和行程页同一套语义（那里是「整行=编辑、胶囊=勾选」），用户在两处的心智一致。
 * 误触面积从「一整行」缩到一枚小胶囊，所以不需要长按确认，点下去立即生效。
 *
 * ## 数据
 *
 * 走和行程页同一个 `agendaFlow`，**不在这里补插、不在这里过滤**——
 * 「哪些自动项活跃」「哪些被软删」全是数据层算好的。首页只负责画。
 *
 * @param loading 数据还没读出来。⚠️ `entries` 为空**不等于**「暂无安排」，
 *                冷启动首帧两者长得一模一样，loading 时不画空状态也不催「去规划一下」。
 */
@Composable
fun AgendaHomeSection(
    container: AppContainer,
    /** 未来一周的规划情况（只影响「今天」那一天的两句提示） */
    tomorrowFree: Boolean,
    daysWithoutPlan: Int,
    loading: Boolean,
    onOpen: () -> Unit,
    onOpenEntry: (AgendaEntry) -> Unit,
    onToggle: (AgendaEntry, Boolean) -> Unit,
    onOpenWeek: () -> Unit,
    /** 「＋ 添加一个计划」：参数是**这一块当前看的那一天**，不是首页的日期 */
    onAddPlan: (String) -> Unit = {}
) {
    // ⚠️ **这一块有自己的一天**，和首页那个全局日期完全分开。
    // 首页的日期同时驱动今日摄入/热量缺口/三餐/减重进度，翻它会带着整页一起变；
    // 而这里只想「看看昨天做了什么」。所以数据源也必须是独立的一份 ——
    // 见 `AgendaDayViewModel` 的类注释。
    val dayVm: AgendaDayViewModel = viewModel { AgendaDayViewModel(container) }
    val date by dayVm.date.collectAsStateWithLifecycle()
    val entries by dayVm.entries.collectAsStateWithLifecycle()

    val isToday = date == DateUtils.today()
    var picking by rememberSaveable { mutableStateOf(false) }

    val (done, total) = AgendaPlan.progress(entries)
    val allDone = total > 0 && done == total
    val accent = MaterialTheme.colorScheme.primary
    val context = LocalContext.current

    // 完成数由补间值驱动：勾掉一条时数字是滚过去的，不是跳过去的
    val anim by animateFloatAsState(
        targetValue = if (total > 0) done / total.toFloat() else 0f,
        animationSpec = tween(320, easing = FastOutSlowInEasing),
        label = "homeAgendaProgress"
    )
    val shownDone = if (total > 0) (anim * total).toInt().coerceIn(0, total) else 0

    // 「接下来」= 第一条还没做的。entries 已按时间排好，所以它就是最近要面对的那件事
    val nextEntry = entries.firstOrNull { !it.done }

    SoftCard(
        modifier = Modifier.fillMaxWidth(),
        tone = CardTone.Sky,
        // ⚠️ **比全站默认的 20dp 小**。这一块经常只有 1~2 条行程，
        // 按 20dp 上下各白掉近一整行，整张卡看上去就是「被撑大的」。
        // 左右仍是 20dp —— 那是和首页其它卡片的文字对齐线，不能动。
        //
        // 底边 12 比顶边 14 还小 2dp，是**故意的**：卡片最下面一行是
        // 「＋ 添加一个计划」，它自己带着下内边距，两处相加本来就是视觉上最松的地方，
        // 而底下没有别的内容来平衡它。
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 12.dp)
    ) {
        // ---- 标题 + 进度 + 日期入口，**同一行** ----
        //
        // 日期入口原来独占一行（标题下面右对齐）。它本身只有一行文字，
        // 占掉一整行就是这里最明显的一处垂直浪费 —— 现在并到标题行右侧，
        // 入口本身的设计（轻文字 + 小箭头 + 原地展开，不是按钮不是卡片）没变。
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "今日行程",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = cardTitleColor()
            )
            Spacer(Modifier.weight(1f))
            Text(
                if (total > 0) "$shownDone / $total" else "",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (allDone && isToday) AccentOk else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(12.dp))
            Row(
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { picking = !picking }
                    .padding(vertical = 2.dp, horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    DateUtils.display(date),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(
                    EaseIcons.KeyboardArrowRight,
                    null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(13.dp)
                        .graphicsLayer { rotationZ = if (picking) 90f else 0f }
                )
            }
        }

        // ---- 展开的日期选择：三格，200~300ms 的展开/收起，**不弹窗、不跳页** ----
        AnimatedVisibility(
            visible = picking,
            enter = expandVertically(tween(240, easing = LinearOutSlowInEasing)) +
                fadeIn(tween(200)),
            exit = shrinkVertically(tween(200, easing = LinearOutSlowInEasing)) +
                fadeOut(tween(140))
        ) {
            InlineDayPicker(date = date, onPick = { dayVm.setDate(it); picking = false })
        }

        // ---- 时间轴 / 空状态 ----
        if (entries.isEmpty()) {
            Spacer(Modifier.height(8.dp))
            EmptyPlan(isToday = isToday, onPlanToday = { onAddPlan(date) })
        } else {
            Spacer(Modifier.height(8.dp))
            val shown = entries.take(HOME_MAX_ROWS)
            shown.forEachIndexed { i, e ->
                TimelineRow(
                    entry = e,
                    isFirst = i == 0,
                    // 只在**这一屏的最后一格**收线；被折叠掉的那些下面还有内容
                    isLast = i == shown.lastIndex && entries.size <= HOME_MAX_ROWS,
                    isNext = nextEntry != null && e.id == nextEntry.id && e.source == nextEntry.source,
                    // ⚠️ 最后一条**不留尾部空白**：那点空白正好落在
                    // 「明天还没有安排」和「＋ 添加一个计划」上方，是底部那块空的主角。
                    // 中间的行走 8dp —— 圆点之间要能看出是两格，再紧就糊成一条了
                    tailSpace = if (i == shown.lastIndex) 0.dp else 8.dp,
                    onClick = { onOpenEntry(e) },
                    onToggle = {
                        // 和全站记一笔/勾选同一个手感
                        performRecordHaptic(context)
                        onToggle(e, !e.done)
                    }
                )
            }
            val hidden = entries.size - shown.size
            if (hidden > 0) {
                Text(
                    "还有 $hidden 件",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpen)
                        .padding(vertical = 8.dp, horizontal = 2.dp)
                )
            }
        }

        // ---- 底部：先是那一句规划提示（有才显示），再是轻量入口 ----
        //
        // 这一行是整块的**页脚**，不是某一条行程的备注。
        // 上一版它是「上一条的 14dp 尾空 + 6dp Spacer + 6dp 内边距」共二十多 dp，
        // 看起来像「内容结束了但卡还在往下拖」；
        // 但也不能压到 2dp —— 那样它会贴到最下面那条行程的正文上，
        // 读起来成了那一条的备注（比行与行之间的 8dp 还紧就更像）。
        // 10dp：明显比原来近，又比行距大一点，读得出是「另一个层级」。
        if (!loading && isToday && tomorrowFree) {
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onAddPlan(DateUtils.addDays(DateUtils.today(), 1)) }
                    .padding(vertical = 4.dp, horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "明天还没有安排 · 提前规划",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    EaseIcons.KeyboardArrowRight,
                    null,
                    tint = accent,
                    modifier = Modifier.size(13.dp)
                )
            }
        }

        Row(
            Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable { onAddPlan(date) }
                .padding(vertical = 5.dp, horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EasePlusIcon(color = accent, size = 12.dp)
            Spacer(Modifier.width(5.dp))
            Text(
                "添加一个计划",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = accent
            )
        }
    }
}

/**
 * 展开后的日期选择：前天 / 昨天 / 今天 那三格改成「前一天 / 当天 / 后一天」，
 * 中间那格下面挂一行「今天」。
 *
 * ⚠️ 只在这一块里选，**不动首页的日期** —— 这是需求里最硬的一条：
 * 翻了这一块，今日摄入 / 热量缺口 / 减重进度都必须还是今天的数据。
 *
 * ## 为什么不全换成 `UnifiedDateBar`
 *
 * 那一条是**页面级**的日期导航（38dp 月份栏 + 46dp 日期行，整屏宽）。
 * 这里是卡片里展开的一块，把它塞进来会把这张卡顶高一整行，和「首页卡片保持紧凑」
 * 直接冲突 —— 属于需求里「根据使用场景适配」的那一类。
 *
 * 但**选中效果与配色跟它统一**：一样是 12% 主色胶囊 + 主色字，不用描边。
 */
@Composable
private fun InlineDayPicker(date: String, onPick: (String) -> Unit) {
    val today = DateUtils.today()
    val accent = MaterialTheme.colorScheme.primary
    // 以「正在看的那一天」为中心，左右各一天
    val days = listOf(
        DateUtils.addDays(date, -1),
        date,
        DateUtils.addDays(date, 1)
    )
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        days.forEach { d ->
            val on = d == date
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(percent = 50))
                    // 胶囊底走补间，和 UnifiedDateBar 一样不是「啪」地换掉
                    .background(
                        androidx.compose.animation.animateColorAsState(
                            targetValue = if (on) accent.copy(alpha = 0.12f) else androidx.compose.ui.graphics.Color.Transparent,
                            animationSpec = androidx.compose.animation.core.tween(180),
                            label = "inlineDayFill"
                        ).value
                    )
                    .clickable { onPick(d) }
                    .padding(vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    DateUtils.display(d),
                    fontSize = 13.sp,
                    fontWeight = if (on) FontWeight.Medium else FontWeight.Normal,
                    color = if (on) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                if (d == today) {
                    Text("今天", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** 当天一条安排都没有时的空状态。文案按需求定稿，保持简洁、不弹窗 */
@Composable
private fun EmptyPlan(isToday: Boolean, onPlanToday: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    // 空状态本身也要紧凑：这里是「卡片最空」的时候，多留一格空白都会被看出来
    Column(Modifier.fillMaxWidth()) {
        Text(
            if (isToday) "今天还没有安排" else "这一天还没有安排",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(3.dp))
        Text(
            "给今天留一点计划 · 哪怕只完成一件小事",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(4.dp))
        Row(
            Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onPlanToday)
                .padding(vertical = 5.dp, horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EasePlusIcon(color = accent, size = 12.dp)
            Spacer(Modifier.width(5.dp))
            Text(if (isToday) "规划今天" else "添加一个计划",
                fontSize = 13.sp, fontWeight = FontWeight.Medium, color = accent)
        }
    }
}

/**
 * 时间轴上的一行。
 *
 * ## 圆点和连线是**一起画的**
 *
 * 用 `drawBehind` 在中间那一列里同时画「一条 1dp 竖线」和「一枚圆点」，
 * 而不是「一个 Box 当线 + 另一个 Box 当点」：后者的圆心和线的起点要各自对齐，
 * 行高一变就错开。同一个画布里算一次坐标，怎么变都对得上。
 *
 * 线的上下端按「是不是第一/最后一格」收口 —— 首格从圆点中心往上不画，
 * 末格从圆点中心往下不画，这样相邻两行之间才是一条**连续**的线。
 */
@Composable
private fun TimelineRow(
    entry: AgendaEntry,
    isFirst: Boolean,
    isLast: Boolean,
    isNext: Boolean,
    /** 这一行**下方**留多少空。最后一条传 0，中间的行传一个「看得出是两格」的小值 */
    tailSpace: Dp,
    onClick: () -> Unit,
    onToggle: () -> Unit
) {
    val kindAccent = accentOf(entry.kind)
    val lineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
    val doneColor = AccentOk

    // 完成时圆点从空心变实心 —— 只动颜色和一点点缩放，不做夸张动画
    val fill by animateFloatAsState(
        targetValue = if (entry.done) 1f else 0f,
        animationSpec = tween(220),
        label = "timelineDot"
    )

    val rowInteraction = remember { MutableInteractionSource() }
    Row(
        Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clickable(interactionSource = rowInteraction, indication = null, onClick = onClick),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            entry.timeHhmm,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.width(38.dp).padding(top = 3.dp)
        )
        Spacer(Modifier.width(8.dp))

        Box(
            Modifier
                .width(16.dp)
                .fillMaxHeight()
                .drawBehind {
                    val cx = size.width / 2f
                    val cy = 9.dp.toPx()
                    val r = 4.5.dp.toPx()
                    val top = if (isFirst) cy else 0f
                    val bottom = if (isLast) cy else size.height
                    drawLine(lineColor, Offset(cx, top), Offset(cx, bottom), 1.dp.toPx())
                    if (fill > 0f) drawCircle(doneColor, r * fill, Offset(cx, cy))
                    // 未完成是空心圈；完成过程中实心圈长大，空心圈同时淡出
                    if (fill < 1f) {
                        drawCircle(
                            kindAccent.copy(alpha = 1f - fill),
                            r,
                            Offset(cx, cy),
                            style = Stroke(width = 1.6.dp.toPx())
                        )
                    }
                }
        )
        Spacer(Modifier.width(10.dp))

        Column(Modifier.weight(1f).padding(bottom = tailSpace)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // ⚠️ 「接下来」和标题**同一行**。上一版它自己占一行，
                // 只有一条待办时那一行下方什么都没有，整块立刻显空。
                // 现在是一个前置的小标记，时间轴的版式没动
                if (isNext) {
                    Text(
                        "接下来",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = kindAccent
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    entry.title,
                    style = MaterialTheme.typography.bodyMedium,
                    // 下一项稍微加重一档 —— **不做成大卡片**，只差一个字重
                    fontWeight = if (isNext && !entry.done) FontWeight.Medium else FontWeight.Normal,
                    color = if (entry.done) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                // 两个状态**用同一个组件**：只有文案、配色和「能不能点」不同，
                // 高度 / 宽度 / 圆角 / 字号 / 内边距 / 对齐完全一致（以前一个是裸文字、
                // 一个是带箭头的胶囊，高矮和点击区都对不上）。
                // ⚠️ 已完成那一枚**故意不挂点击**：它现在就不能点，给它加一个「点回未完成」
                // 等于顺手改了业务逻辑（那个动作在行程页里，不在这里）。
                AgendaStatusChip(done = entry.done, onClick = if (entry.done) null else onToggle)
            }
            if (entry.note.isNotBlank()) {
                Spacer(Modifier.height(1.dp))
                Text(
                    entry.note,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * 行程行右侧那枚状态：**「去完成」和「已完成」是同一个组件**。
 *
 * 以前是两个分支：未完成是「带 → 的胶囊 + 点击」，已完成是「裸文字」——
 * 高度、对齐、点击区全都对不上，扫下来那一列参差不齐。
 * 现在尺寸写死在这一处，两边只差文案和配色：
 * - 去完成 = **主题色的淡底 + 主题色字**（2026-10-11 从写死的淡蓝改过来：
 *   它是一个「要去做点什么」的召唤，该穿这套主题的强调色，纸感下就是金棕）
 * - 已完成 = 淡绿底 + 绿字（**语义色，刻意不跟主题**：绿 = 做完了，六套主题都该是绿的）
 * 深色下两套都换成实色暗底 + 亮字，**不写死浅色值**。
 *
 * 状态切换只做 180ms 的颜色过渡（和 `AppChip` 同一档），不整块重画、不加动效。
 * [onClick] 传 null 就是只读的那一态——它仍然占同样的位置和尺寸。
 */
@Composable
private fun AgendaStatusChip(done: Boolean, onClick: (() -> Unit)?) {
    val dark = LocalDarkTheme.current
    val accent = MaterialTheme.colorScheme.primary
    val bg by animateColorAsState(
        targetValue = if (done) {
            if (dark) SoftGreenDark else SoftGreenLight
        } else {
            accent.copy(alpha = if (dark) 0.26f else 0.12f)
        },
        animationSpec = tween(180),
        label = "agendaChipBg"
    )
    val ink by animateColorAsState(
        targetValue = if (done) {
            if (dark) SoftGreenTextDark else SoftGreenTextLight
        } else {
            accent
        },
        animationSpec = tween(180),
        label = "agendaChipInk"
    )
    val tap = remember { MutableInteractionSource() }
    Box(
        Modifier
            // 两个状态同高同宽：去掉箭头之后两边都是三个字，再垫一个下限更稳
            .height(26.dp)
            .widthIn(min = 64.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .then(
                if (onClick != null) {
                    Modifier.clickable(interactionSource = tap, indication = null, onClick = onClick)
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            if (done) "已完成" else "去完成",
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = ink,
            maxLines = 1
        )
    }
}

/** 行间那条几乎看不见的细线。比 `HorizontalDivider` 更淡——它是分隔，不是边界 */
@Composable
private fun Hairline() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    )
}
