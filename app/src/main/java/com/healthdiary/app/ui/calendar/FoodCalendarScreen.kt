package com.healthdiary.app.ui.calendar

import com.healthdiary.app.ui.components.EaseToolbarButton

import android.os.Build
import android.view.HapticFeedbackConstants
import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.healthdiary.app.R
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.FoodRecordEntity
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.CountBadge
import com.healthdiary.app.ui.components.FoodSticker
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.components.rememberMotionEnabled
import com.healthdiary.app.ui.diet.DietNavigation
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.ui.navigation.navigateToRecordPage
import com.healthdiary.app.ui.theme.LocalEaseTokens
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.FoodStickers
import com.healthdiary.app.util.Format
import com.healthdiary.app.util.shortFoodName
import kotlin.math.roundToInt
import kotlin.math.abs
import kotlin.random.Random
import androidx.compose.ui.res.stringResource

/** 日期格的高（需求指定 48dp）。一个月最多六行，六行也就 288dp */
private val CellHeight = 48.dp

/** 日期格圆角（需求指定 14dp） */
private val CellCorner = 14.dp

/**
 * 格子里贴纸的尺寸。
 *
 * ⚠️ **高度**必须守在 24dp：48dp 格高减去上下各约 12dp 留白就是它 ——
 * 再高就会和左上角的数字、右上角的徽章叠上。想放大，得先动 [CellHeight]。
 *
 * **宽度**可以放到 32dp：贴纸现在按主体真实比例摆（见 [FoodSticker]），
 * 横向的餐盘、托盘需要这点宽度才看得出是"一盘菜"，而不是被压成一个方块。
 *
 * 一天有**多张**贴纸时改用 [StickerCellCompactWidth]/[StickerCellCompactHeight]：
 * 两张叠放还要各自看得出是什么，就得一起缩一档，同时把高度再压 2dp 给
 * 左上角数字让位。最多 [MaxCellStickers] 张 —— 再多的走点击进详情看全部。
 */
private val StickerSoloWidth = 32.dp
private val StickerSoloHeight = 24.dp
private val StickerCellCompactWidth = 16.dp
private val StickerCellCompactHeight = 20.dp

/** 一张贴纸相对格子中心的横向错开量。见 [DayCell] 里为什么是「叠放」而不是「并排」 */
private val CellStickerSpread = 10.dp

/** 一个日期格里最多叠放几张贴纸；再多就只画最靠前的这几张（餐数徽章仍给出数量感） */
private const val MaxCellStickers = 2
private const val StickerFallMs = 440
private const val StickerReboundMs = 245
private const val MaxHapticStickers = 3
private val FirstRowFallHeight = 176.dp

/** 左右滑动多少 dp 才翻月。太小会让手指轻微抖动就换页 */
private const val MonthSwipeThreshold = 48f

/** 详情区里那排贴纸的尺寸。高度守着老值 —— 再高会把下面的餐次清单顶下去 */
private val StickerDetailHeight = 54.dp

/** 详情区贴纸的宽度上限，同样是为了横向的盘子 */
private val StickerDetailWidth = 64.dp

/** 一餐最多列几个菜名，多出来的折成「等 N 样」 */
private const val NAMES_PER_MEAL = 2

/**
 * 饮食日历 —— 「餐食日记」与「饮食日历」合并后的唯一一页。
 *
 * ## 这一页只回答一件事
 *
 * **「这个月每天吃了什么」**。不是热量分析、不是趋势、不是营养统计 ——
 * 那些在报表/首页，这里一个都不重复。
 *
 * ## 贴纸从哪来
 *
 * **和饮食记录页共用同一个出口**：`FoodSticker` + `FoodStickers.resolve`。
 * 一条记录有真实贴纸（`FoodRecordEntity.imagePath`，拍照识别写进来的）就用真实的；
 * 没有（手动添加、小易添加）就按菜名去内置素材里挑一张。
 *
 * ⚠️ 这里曾经**只认 `imagePath`**，于是拍照记的才有贴纸、手动和小易记的一律空白 ——
 * 饮食记录页有图、同一顿饭的日历格却没图，同一个 App 里两套结果。
 * 现在两边都走 `FoodSticker`，判「有没有图」这件事只发生在一个地方。
 *
 * 另一套「拍照贴纸 → 添加到日历」存的是 `StickerPlacementEntity`，
 * 只有图、没有餐次和热量，仍然不进这页。
 *
 * ## 为什么不用卡片
 *
 * 42 个日期格各套一张白卡，一个月就会变成 42 块白色方块——需求里明确否掉了。
 * 这里只有**选中的那一天**有底色，其余是透明底，整块月历自然浮在页面底色上。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoodCalendarScreen(container: AppContainer, navController: NavController) {
    val repo = container.repository

    var anchor by remember { mutableStateOf(FoodCalendarNavigation.pendingMonth?.also { FoodCalendarNavigation.pendingMonth = null } ?: DateUtils.startOfMonth()) }
    // 左右切月累积的水平位移。到阈值才翻月，避免手指轻微抖动就换页
    var dragAcc by remember { mutableStateOf(0f) }
    var stickersExpanded by remember { mutableStateOf(false) }

    val monthStart = DateUtils.startOfMonth(anchor)
    val days = DateUtils.daysInMonth(monthStart)
    val monthEnd = DateUtils.addDays(monthStart, days - 1)

    val monthFlow = remember(monthStart) { repo.foodRecordDao.observeByRange(monthStart, monthEnd) }
    val observedRecords by monthFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    val monthRecords = remember(monthStart, observedRecords) { observedRecords.filter { it.date in monthStart..monthEnd } }
    val byDate = remember(monthRecords) { monthRecords.groupBy { it.date } }
    val stickersByDate = remember(byDate) {
        byDate.toSortedMap().mapValues { (_, records) ->
            records.sortedByDescending { it.kcal }.filter { stickerKeyOf(it) != null }
                .distinctBy(::stickerKeyOf).take(MaxCellStickers)
        }
    }
    val stickerIds = remember(stickersByDate) { stickersByDate.values.flatten().map { it.id } }
    val stickerDelays = remember(monthStart, stickerIds) {
        val gapMs = if (stickerIds.size <= MaxHapticStickers) 132
            else (900 / (stickerIds.size - 1)).coerceIn(25, 85)
        stickerIds.shuffled(Random(monthStart.hashCode())).mapIndexed { index, id -> id to index * gapMs }.toMap()
    }
    val hasStickers = stickerDelays.isNotEmpty()
    val arrivalMs = StickerFallMs + StickerReboundMs + (stickerDelays.values.maxOrNull() ?: 0)
    val reduceMotion = !rememberMotionEnabled()
    val view = LocalView.current
    val stickerArrival = remember(monthStart, hasStickers) { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(stickerArrival, reduceMotion, stickerDelays) {
        if (reduceMotion) {
            stickerArrival.snapTo(1f)
        } else if (hasStickers && stickerArrival.value < 1f) {
            stickerArrival.snapTo(0f)
            val landings = if (stickerDelays.size <= MaxHapticStickers)
                stickerDelays.values.sorted().map { it + StickerFallMs } else emptyList()
            var nextImpact = 0
            val impact = if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM
                else HapticFeedbackConstants.VIRTUAL_KEY
            stickerArrival.animateTo(1f, tween(arrivalMs, easing = LinearEasing)) {
                val elapsed = value * arrivalMs
                while (nextImpact < landings.size && elapsed >= landings[nextImpact]) {
                    runCatching { view.performHapticFeedback(impact) }
                    nextImpact++
                }
            }
        }
    }

    val leading = DateUtils.dayOfWeek(monthStart) - 1
    val rows = (leading + days + 6) / 7

    // 当月日均热量。**按「有记录的天数」平均，不是按当月天数**——
    // 一个月只记了 3 天的话，除以 30 会得出一个毫无意义的「日均 180 kcal」，
    // 那比不显示更误导。
    val avgKcalOfMonth = if (byDate.isEmpty()) 0f
    else (monthRecords.sumOf { it.kcal.toDouble() } / byDate.size).toFloat()

    // 当月「餐数」= 每天**不同餐次**个数之和。见 DayCell 里 mealCount 的说明
    val mealsOfMonth = byDate.values.sumOf { recs -> recs.map { it.mealType }.distinct().size }

    // 点某天 → 弹出该日明细（底部面板）。null = 面板关着
    var detailDate by remember { mutableStateOf<String?>(null) }


    fun switchMonth(next: Boolean) {
        anchor = if (next) DateUtils.startOfMonth(DateUtils.addDays(monthStart, 32))
        else DateUtils.startOfMonth(DateUtils.addDays(monthStart, -1))
        stickersExpanded = false
        // 换月时把明细面板收掉：面板里那天已经不在当前月里了，
        // 留着会让人以为「这个月里选中了那一天」
        detailDate = null
    }

    // ⚠️ 这里原本套着一层 `Box`，只为给「截屏后提示生成分享卡片」那个提示条一个容器。
    // 2026-10-11 那个功能整体下线（见 `ui/share/ScreenCapturePrompt.kt` 的删除说明），
    // 这层 Box 也就没有存在理由了 —— 直接让 Column 当根节点。
    val scrollState = rememberScrollState()
    val navBottom = com.healthdiary.app.ui.components.navigationBarBottomInset()
    com.healthdiary.app.ui.components.SubPageGlassScroll(
        title = stringResource(R.string.tool_sticker_calendar),
        onBack = { navController.popBackStack() },
        scrollState = scrollState,
        actions = {
            EaseToolbarButton(EaseIcons.Share, stringResource(R.string.share_card_title),
                { navController.navigate(Routes.shareCard(monthStart)) })
        }
    ) { topInset ->
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(top = topInset, bottom = navBottom)
        ) {
            // ---------- 月份 + 当月统计 ----------
            //
            // 整块带左右滑动手势：箭头和滑动**两条路都要通**（需求原话「左右滑动或顶部箭头」）。
            // ⚠️ key 用 `monthStart` 而不是 Unit —— 和日期条那类手势同一个坑：
            // 用 Unit 的话手势检测只在首次组合时捕获一次，之后拖动累加的还是最初那个月。
            Column(
                Modifier
                    .fillMaxWidth()
                    .pointerInput(monthStart) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (dragAcc <= -MonthSwipeThreshold.dp.toPx()) switchMonth(true)
                                else if (dragAcc >= MonthSwipeThreshold.dp.toPx()) switchMonth(false)
                                dragAcc = 0f
                            },
                            onDragCancel = { dragAcc = 0f },
                            onHorizontalDrag = { _, delta -> dragAcc += delta }
                        )
                    }
                    .padding(horizontal = 8.dp)
            ) {
                com.healthdiary.app.ui.components.MonthSwitcher(monthStart, { anchor = it; stickersExpanded = false; detailDate = null })
                Text(
                    stringResource(
                        R.string.foodcal_summary_meals,
                        mealsOfMonth,
                        byDate.size,
                        Format.kcalGrouped(avgKcalOfMonth)
                    ),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
            }

            // ---------- 月历：一整张白卡 ----------
            //
            // ⚠️ 星期表头**也在卡里**。排到卡外的话就是「一行灰字浮在白卡上方」，
            // 和月历脱开——表头本来就是月历的一部分。
            //
            // ⚠️ 底色取 `tokens.cardFill` 而不是写死 `Color.White`：
            // 玻璃主题的卡是半透的，写死纯白会在色斑上压出一块死白。
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .zIndex(1f)
                    .pointerInput(monthStart) {
                        var dragAcc = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { dragAcc = 0f },
                            onDragEnd = {
                                if (dragAcc < -60f) {
                                    anchor = DateUtils.startOfMonth(DateUtils.addDays(monthStart, DateUtils.daysInMonth(monthStart)))
                                    stickersExpanded = false
                                    detailDate = null
                                } else if (dragAcc > 60f) {
                                    anchor = DateUtils.startOfMonth(DateUtils.addDays(monthStart, -1))
                                    stickersExpanded = false
                                    detailDate = null
                                }
                                dragAcc = 0f
                            },
                            onDragCancel = { dragAcc = 0f },
                            onHorizontalDrag = { _, delta -> dragAcc += delta }
                        )
                    }
                    .then(if (com.healthdiary.app.ui.theme.LocalOpenWallpaper.current) Modifier
                    else Modifier.background(LocalEaseTokens.current.cardFill, RoundedCornerShape(20.dp)))
                    .padding(horizontal = 8.dp, vertical = 10.dp)
            ) {
                Row(Modifier.fillMaxWidth()) {
                    (1..7).forEach { dow ->
                        Text(
                            DateUtils.weekdayName(dow),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))

                repeat(rows) { r ->
                    Row(Modifier.fillMaxWidth()) {
                        repeat(7) { c ->
                            val cellDay = r * 7 + c - leading + 1
                            val date = if (cellDay in 1..days) DateUtils.addDays(monthStart, cellDay - 1) else null
                            DayCell(
                                modifier = Modifier.weight(1f),
                                day = if (date != null) cellDay else null,
                                date = date,
                                records = if (date != null) byDate[date].orEmpty() else emptyList(),
                                stickers = stickersByDate[date].orEmpty(),
                                stickerDelays = stickerDelays,
                                arrivalMs = arrivalMs,
                                fallHeight = FirstRowFallHeight + CellHeight * r,
                                stickerArrival = stickerArrival.asState(),
                                selected = date != null && date == detailDate,
                                onClick = { d ->
                                    // 每次开面板都把贴纸区折回收起态：上一整天的展开状态
                                    // 带到另一天会让面板一打开就很高
                                    stickersExpanded = false
                                    detailDate = d
                                }
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(28.dp))
        }
    }

    // ---------- 点某天 → 该日三餐明细（底部面板） ----------
    //
    // ⚠️ 明细**沿用 `DayDetail` 那一份**，只是从「月历下方就地展开」改成面板弹出。
    // 内容是同一块，没有第二套实现。
    detailDate?.let { d ->
        AppBottomSheet(onDismiss = { detailDate = null }, scrollable = true) {
            DayDetail(
                date = d,
                records = byDate[d].orEmpty(),
                expanded = stickersExpanded,
                onExpand = { stickersExpanded = true },
                onOpenDay = {
                    // 「原有的饮食详情页面」= 饮食 Tab 里那一天。走的是全 App 已有的
                    // pendingDate 信号（开销页点明细也是这条路），不新开页面
                    detailDate = null
                    DietNavigation.pendingDate.value = d
                    navController.navigateToRecordPage(Routes.DIET)
                }
            )
            Spacer(Modifier.height(20.dp))
        }
    }

}

// ======================================================================
// 日期格
// ======================================================================

/**
 * 一个日期格：日期数字 + 当天贴纸。
 *
 * 贴纸是**这里的主角**，数字只是定位用的。所以数字给得很小（11sp），
 * 贴纸占满剩下的高度。
 *
 * 没贴纸但有饮食记录的日子只画一颗**很小的点** —— 需求点名不要餐具图标，
 * 也不要把「有记录」做成和贴纸一样重的东西。
 */
@Composable
private fun DayCell(
    modifier: Modifier,
    day: Int?,
    date: String?,
    records: List<FoodRecordEntity>,
    stickers: List<FoodRecordEntity>,
    stickerDelays: Map<Long, Int>,
    arrivalMs: Int,
    fallHeight: androidx.compose.ui.unit.Dp,
    stickerArrival: State<Float>,
    selected: Boolean,
    onClick: (String) -> Unit
) {
    if (day == null || date == null) {
        Box(modifier.height(CellHeight))
        return
    }
    // ⚠️ 「餐数」= **不同餐次**的个数（早/午/晚/加餐），**不是记录条数**。
    // 一顿饭记了三样菜是一餐，不是三餐。用 records.size 的话徽章会冒出 9 这种数——
    // 一天不可能有九餐。这个错误是在真机上跑出来才看见的。
    val mealCount = remember(records) { records.map { it.mealType }.distinct().size }
    val selectionInk = com.healthdiary.app.ui.components.rememberDateSelectionInk()
    val label = stringResource(R.string.a11y_foodcal_day, DateUtils.display(date), mealCount)

    Box(
        modifier
            .then(selectionInk.modifier)
            .height(CellHeight)
            .padding(2.dp)
            // 每一格都有底色（需求指定的 #F2F0EB 一档）。
            // ⚠️ 取 `surfaceVariant` 而不是写死色值：纸感主题下它是 #EEEBE5，
            // 和规格给的 #F2F0EB 肉眼几乎无差，而且跟着主题走、不用维护两份。
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(CellCorner))
            .clickable(onClickLabel = label) { onClick(date) },
        contentAlignment = Alignment.Center
    ) {
        if (stickers.isNotEmpty()) {
            val solo = stickers.size == 1
            // ⚠️ **两张贴纸是「叠着放」不是「并排排」**，靠 [offset] 左右错开。
            //
            // 原因：`StickerShadowCache.render()` 返回的尺寸**含贴纸两侧各约 11dp 的
            // 透明投影留白**（那是刻意的，见那里的注释 —— 不留就会被画布裁掉投影）。
            // 所以一张 `maxWidth = 18dp` 的贴纸，在布局上其实占 18 + 22 = 40dp。
            // 用 `Row` 排两张就是 80dp，而日期格只有 40 来 dp —— 必然溢出、被圆角裁掉。
            // 叠放则让两圈**透明的**留白互相重叠，只有食物本体错开，视觉上正好两张。
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                stickers.forEachIndexed { i, r ->
                    val delayMs = stickerDelays.getValue(r.id)
                    FoodSticker(
                        path = r.imagePath,
                        seed = r.id,
                        maxWidth = if (solo) StickerSoloWidth else StickerCellCompactWidth,
                        maxHeight = if (solo) StickerSoloHeight else StickerCellCompactHeight,
                        foodName = r.foodName,
                        modifier = Modifier
                            .offset(
                                x = if (solo) 0.dp else if (i == 0) -CellStickerSpread else CellStickerSpread,
                                y = 4.dp
                            )
                            .graphicsLayer {
                                val elapsedMs = stickerArrival.value * arrivalMs - delayMs
                                val fall = (elapsedMs / StickerFallMs).coerceIn(0f, 1f)
                                val settling = (elapsedMs - StickerFallMs) / StickerReboundMs
                                val first = (settling / .67f).coerceIn(0f, 1f)
                                val second = ((settling - .67f) / .33f).coerceIn(0f, 1f)
                                val rebound = 8.dp.toPx() * (4f * first * (1f - first)) +
                                    2.dp.toPx() * (4f * second * (1f - second))
                                val impact = (1f - abs(elapsedMs - StickerFallMs) / 25f).coerceIn(0f, 1f)
                                translationY = -fallHeight.toPx() * (1f - fall * fall) - rebound
                                alpha = (fall * 7f).coerceAtMost(1f)
                                transformOrigin = TransformOrigin(.5f, .82f)
                                scaleX = 1f + impact * .08f
                                scaleY = 1f - impact * .12f
                                rotationZ = (7f * (1f - fall) - 8f * first * (1f - first)) *
                                    if (r.id % 2L == 0L) 1f else -1f
                            }
                    )
                }
            }
        }
        Text(
            "$day",
            fontSize = 10.sp,
            fontWeight = FontWeight.Normal,
            color = if (selected) selectionInk.color
            else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 4.dp, top = 2.dp)
        )
        // 右上角金棕小圆点徽章：显示**当天餐数**。
        // 它是「有几餐」的唯一出口 —— 格子里只放得下一张贴纸，光看贴纸数不出来吃了三顿还是四顿
        if (mealCount > 0) {
            // ⚠️ 2026-10-11：这里原来是一个 `size(13.dp)` 的固定圆 + 「超过 9 就把字号
            // 从 8sp 压到 6sp」——那是「数字被裁切 / 看着偏下」的典型成因：
            // 字号是压到塞得下为止的，系统字体一大或者数字一多就顶出容器被裁掉，
            // 而且 Text 自带的上下留白让它不是真的居中。
            // 现在统一走 `CountBadge`：容器迁就文字、两位数自动加宽成胶囊、永远居中
            CountBadge(
                count = mealCount,
                minSize = 15.dp,
                fontSize = 10.sp,
                maxCount = 9,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 3.dp, top = 3.dp)
            )
        }
    }
}

// ======================================================================
// 当天详情
// ======================================================================

/**
 * 选中那天的饮食内容。**在月历下方就地显示，不弹窗、不跳页**（需求原话）。
 *
 * 上半是当天所有贴纸（超过两张先折叠成 +N），下半是按餐次汇总的清单。
 * 贴纸点一下 → 进饮食 Tab 的那一天；餐次清单是**全部**饮食记录（含没有贴纸的），
 * 所以「今天吃了什么」这件事不会因为「没拍照」而缺一块。
 */
@Composable
private fun DayDetail(
    date: String,
    records: List<FoodRecordEntity>,
    expanded: Boolean,
    onExpand: () -> Unit,
    onOpenDay: () -> Unit
) {
    // 同样**不再按 imagePath 过滤**：没有真实贴纸的记录由 FoodSticker 按菜名兜底，
    // 这里要的是「这天吃过的每样东西各一张图」，不是「这天拍过几张照」。
    val stickers = remember(records) {
        records.sortedBy { it.createdAt }
    }

    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                DateUtils.display(date),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.width(8.dp))
            Text(
                DateUtils.weekdayShort(date),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.weight(1f))
            if (records.isNotEmpty()) {
                Text(
                    stringResource(R.string.foodcal_day_records, records.size),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (records.isEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(
                stringResource(R.string.foodcal_empty_day),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@Column
        }

        // ---- 贴纸排 ----
        if (stickers.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            val visible = if (expanded) stickers else stickers.take(2)
            val extra = stickers.size - visible.size
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                visible.forEach { r ->
                    FoodSticker(
                        path = r.imagePath,
                        seed = r.id,
                        maxWidth = StickerDetailWidth,
                        maxHeight = StickerDetailHeight,
                        modifier = Modifier.clickable(onClick = onOpenDay),
                        foodName = r.foodName
                    )
                }
                if (extra > 0) {
                    // 点 +N 就地展开当天全部贴纸，**不跳页**（需求三）
                    Box(
                        Modifier
                            .size(StickerDetailHeight)
                            .clip(RoundedCornerShape(StickerDetailHeight / 4))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                            .clickable(onClick = onExpand),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            stringResource(R.string.foodcal_more_stickers, extra),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // ---- 餐次清单 ----
        Spacer(Modifier.height(12.dp))
        MEAL_ORDER.forEach { meal ->
            val ofMeal = records.filter { it.mealType == meal }
            if (ofMeal.isEmpty()) return@forEach
            Row(
                Modifier.fillMaxWidth().padding(vertical = 5.dp),
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    mealLabel(meal),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(44.dp)
                )
                Text(
                    foodNames(ofMeal),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "${Format.kcal(ofMeal.sumOf { it.kcal.toDouble() }.toFloat())} kcal",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

/** 餐次顺序。和全 App 一致：早 → 午 → 晚 → 加餐 */
private val MEAL_ORDER = listOf("breakfast", "lunch", "dinner", "snack")

@Composable
private fun mealLabel(meal: String): String = stringResource(
    when (meal) {
        "breakfast" -> R.string.meal_breakfast
        "lunch" -> R.string.meal_lunch
        "dinner" -> R.string.meal_dinner
        else -> R.string.meal_snack
    }
)

/** 一餐的菜名。超过 [NAMES_PER_MEAL] 样就折成「A、B 等 N 样」 */
private fun foodNames(records: List<FoodRecordEntity>): String {
    // ⚠️ 必须先过 `shortFoodName`：并入套餐的记录名字是「米饭 + 青菜 等3项」，
    // 原样拼进「、」分隔的列表里会变成「米饭 + 青菜 等3项、汤 等 3 样」，两套计数打架
    val names = records.map { shortFoodName(it.foodName) }
    return if (names.size <= NAMES_PER_MEAL) names.joinToString("、")
    else names.take(NAMES_PER_MEAL).joinToString("、") + " 等 ${names.size} 样"
}

/**
 * 一条记录最终会画成哪张贴纸 —— 只用来**判重**（同一种食物记两次，格子里只画一次）。
 *
 * 有真实贴纸就用它的路径；没有就用内置素材的文件名。两者前缀不同，不会互相串。
 */
private fun stickerKeyOf(record: FoodRecordEntity): String? =
    record.imagePath?.takeIf { it.isNotBlank() }
        ?: FoodStickers.explicitAsset(record.foodName)

/**
 * 「2026年10月」/「October 2026」，**按当前语言**。
 *
 * 不用 `DateUtils.monthLabel`：那个写死了 `Locale.CHINA`，
 * 英文界面下会冒出一句中文年月。
 */
private fun monthLabelOf(monthStart: String): String = try {
    val d = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.CHINA).parse(monthStart)
        ?: return monthStart
    val locale = java.util.Locale.getDefault()
    val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "yMMMM")
    java.text.SimpleDateFormat(pattern, locale).format(d)
} catch (_: Exception) {
    monthStart
}
