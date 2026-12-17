package com.healthdiary.app.ui.diet

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

import com.healthdiary.app.ui.components.EaseText as Text

import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.ui.components.ScrollingDateItemKey
import com.healthdiary.app.ui.components.ScrollingGlassHeader
import com.healthdiary.app.ui.components.UnifiedDateBar
import com.healthdiary.app.ui.components.EaseToolbarButton
import com.healthdiary.app.ui.components.PageHeading

import androidx.compose.foundation.background
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.text.style.TextOverflow
import com.healthdiary.app.ui.components.DesignRow
import com.healthdiary.app.ui.components.DesignSection
import com.healthdiary.app.ui.components.dashedBorder
import com.healthdiary.app.ui.components.pressScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.State
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.healthdiary.app.ui.components.enterStagger
import com.healthdiary.app.ui.components.rememberEnterProgressState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import com.healthdiary.app.ui.components.EaseToast
import androidx.compose.material3.ExperimentalMaterial3Api
import com.healthdiary.app.ui.icons.EaseGlyph
import androidx.compose.material3.HorizontalDivider
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import kotlinx.coroutines.flow.collect
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.FoodUnitSpec
import com.healthdiary.app.data.FoodUnitStore
import com.healthdiary.app.data.recordUnitLabel
import com.healthdiary.app.data.entity.FoodRecordEntity
import androidx.compose.foundation.lazy.rememberLazyListState
import com.healthdiary.app.ui.components.DuplicateHintBar
import com.healthdiary.app.util.SimilarRecords
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.SheetBodyPadding
import com.healthdiary.app.ui.components.SheetChip
import com.healthdiary.app.ui.components.SheetChipGap
import com.healthdiary.app.ui.components.SheetHeader
import com.healthdiary.app.ui.components.SheetRow
import com.healthdiary.app.ui.components.SheetRowDivider
import com.healthdiary.app.ui.components.SheetRowGroup
import com.healthdiary.app.ui.components.SectionTitle
import androidx.compose.material3.TextButton
import com.healthdiary.app.ui.components.SoftCard
import androidx.compose.foundation.layout.heightIn
import com.healthdiary.app.ui.components.FoodSticker
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.ui.navigation.AddButtonState
import com.healthdiary.app.ui.navigation.QuickAddContext
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.util.Format
import com.healthdiary.app.util.shortFoodName
import com.healthdiary.app.util.MealType
import com.healthdiary.app.ui.components.CardTone
import com.healthdiary.app.ui.components.EaseAlertDialog
import com.healthdiary.app.ui.components.RecordSwipeState
import com.healthdiary.app.ui.components.RecordSwipeRow

@Composable
fun DietScreen(container: AppContainer, navController: NavController, showBack: Boolean = false) {
    com.healthdiary.app.ui.theme.OpenWallpaperPage { DietScreenContent(container, navController, showBack) }
}

@Composable
private fun DietScreenContent(container: AppContainer, navController: NavController, showBack: Boolean) {
    val vm: DietViewModel = viewModel { DietViewModel(container.repository, container.settingsStore, container.energy) }
    val date by vm.date.collectAsStateWithLifecycle()
    val recordSwipe = remember(date) { RecordSwipeState() }
    val records by vm.records.collectAsStateWithLifecycle()
    // 当天的目标摄入（统一口径）。下面汇总卡用它，和首页/热量详情页同一个数
    val dayEnergy by vm.dayEnergy.collectAsStateWithLifecycle()
    val nearbyEnergy by vm.nearbyEnergy.collectAsStateWithLifecycle()
    val recipeTarget by vm.recipeTarget.collectAsStateWithLifecycle()
    val recipeMacroGoals = recipeTarget?.takeIf { it.date == date }?.let {
        Triple(it.protein, it.carb, it.fat)
    }

    var pendingEntryMeal by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    var editingRecord by remember { mutableStateOf<FoodRecordEntity?>(null) }
    var stickerRecordId by remember(date) { mutableStateOf<Long?>(null) }
    var editingExpense by remember { mutableStateOf<com.healthdiary.app.data.entity.ExpenseEntryEntity?>(null) }
    fun openRecordEditor(record: FoodRecordEntity) {
        scope.launch {
            try {
                editingExpense = container.repository.expenseDao.byUid("food-expense-${record.uid}")
                editingRecord = record
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (_: Exception) { EaseToast.showError("记录暂时无法打开 请重试") }
        }
    }
    records.firstOrNull { it.id == stickerRecordId }?.let { record ->
        FoodStickerDetails(record, onDismiss = { stickerRecordId = null }, onEdit = {
            stickerRecordId = null
            openRecordEditor(record)
        })
    }
    editingRecord?.let { record ->
        FoodRecordEditSheet(record, onSave = { updated ->
            vm.updateRecord(updated, editLinkedExpense = editingExpense != null)
            EaseToast.showSuccess("饮食记录已更新")
        }, onDismiss = { editingRecord = null }, linkedExpense = editingExpense)
    }
    // 从「本月开销」明细跳转过来：切到指定日期
    LaunchedEffect(Unit) {
        DietNavigation.pendingDate.collect { d ->
            if (d != null) {
                vm.setDate(d)
                DietNavigation.pendingDate.value = null
            }
        }
    }

    // 底部导航正中那个「+」当前该记到哪一天 —— 发布给 `QuickAddContext`
    // 同一条也把「当前看的这一天」发布给截屏海报：截的是屏幕上这一天，不是今天
    LaunchedEffect(date) {
        QuickAddContext.date.value = date
        DietNavigation.visibleDate.value = date
    }
    // 离开饮食页就把信号清掉，别让别的页面截屏时还拿着这里的那天
    DisposableEffect(Unit) {
        onDispose { DietNavigation.visibleDate.value = null }
    }

    // 去海报预览页。**不在这里生成、更不在这里存相册** ——
    // 预览、换背景、确认保存都在那一页（需求：禁止点一下就直接存进相册）。
    // 自动那条只在 Android 14+ 真机截屏时触发（见 `ScreenShotPosterHook`），
    // 所以这里必须留一颗手动的：低版本、模拟器，以及不想截屏只想发一张的人全靠它。
    fun openPoster() = navController.navigate(Routes.dietPoster(date))

    val addButtonOpen by AddButtonState.open.collectAsStateWithLifecycle()
    LaunchedEffect(addButtonOpen) {
        if (addButtonOpen) {
            if (pendingEntryMeal == null) pendingEntryMeal = defaultMealForNow()
        } else pendingEntryMeal = null
    }

    val listState = rememberLazyListState()
    ScrollingGlassHeader(
        state = listState,
        heading = {
            if (showBack) {
                com.healthdiary.app.ui.components.SubTopBar("饮食记录", onBack = { navController.popBackStack() }) {
                    EaseToolbarButton(EaseIcons.Share, "分享", ::openPoster)
                }
            } else {
                PageHeading(
                    "饮食记录", "", Modifier.heightIn(min = 60.dp).padding(horizontal = 20.dp), compact = true
                ) {
                    EaseToolbarButton(EaseIcons.Share, "分享", ::openPoster)
                }
            }
        }
    ) { topInset ->
        // 一条共享入场时间轴：卡片依次淡入上移，总时长压在 ~700ms。
        // 提到 LazyColumn 外面，滚出屏幕回收再滚回来不会重播。
        val enter = remember { mutableStateOf(1f) }
        LaunchedEffect(listState.isScrollInProgress) {
            if (listState.isScrollInProgress) recordSwipe.revealedKey = null
        }
        val loadedDate by vm.recordsLoadedDate.collectAsStateWithLifecycle()
        val keys=remember(records) { dietListKeys(records) }
        val lifecycle=androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
        var resumeEpoch by remember { androidx.compose.runtime.mutableIntStateOf(0) }
        val latestDate by androidx.compose.runtime.rememberUpdatedState(date)
        fun captureAnchor() {
            val item=listState.layoutInfo.visibleItemsInfo.firstOrNull { it.size>0 && it.offset+it.size>0 } ?: return
            vm.scrollAnchors[latestDate]=DietScrollAnchor(item.key.toString(),item.index,-item.offset)
        }
        DisposableEffect(lifecycle,listState) {
            val observer=androidx.lifecycle.LifecycleEventObserver { _,event ->
                if(event==androidx.lifecycle.Lifecycle.Event.ON_PAUSE) captureAnchor()
                if(event==androidx.lifecycle.Lifecycle.Event.ON_RESUME) resumeEpoch++
            }
            lifecycle.addObserver(observer)
            onDispose { lifecycle.removeObserver(observer) }
        }
        LaunchedEffect(listState,lifecycle) {
            androidx.compose.runtime.snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }.collect {
                if(listState.isScrollInProgress && lifecycle.currentState==androidx.lifecycle.Lifecycle.State.RESUMED) captureAnchor()
            }
        }
        LaunchedEffect(resumeEpoch,date,loadedDate) {
            if(loadedDate!=date) return@LaunchedEffect
            val anchor=vm.scrollAnchors[date] ?: return@LaunchedEffect
            androidx.compose.runtime.withFrameNanos { }
            listState.scrollToItem(anchor.resolve(keys),anchor.offset)
        }
        // 当天可能「刚记过又记了一笔」：判定逻辑和开销/运动共用 SimilarRecords
        // （同一天 + 5 分钟内 + 名称高度相似），这里只是把分组键传成日期
        val duplicatePair = remember(records) {
            SimilarRecords.findRecentDuplicatePair(
                records = records.sortedByDescending { it.createdAt },
                groupOf = { it.date },
                nameOf = { it.foodName },
                timeOf = { it.createdAt }
            )
        }
        val dup = duplicatePair?.older

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = topInset, bottom = com.healthdiary.app.ui.components.LocalQuickActionClearance.current + 16.dp + com.healthdiary.app.ui.components.LocalBottomGlassOverlap.current),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            item(key = ScrollingDateItemKey) {
                UnifiedDateBar(date, vm::setDate,
                    modifier = Modifier.padding(bottom = 6.dp),
                    hasRecord = { day -> (nearbyEnergy[day]?.intakeKcal ?: 0f) > 0f })
            }
            item(key="summary") {
                Column(Modifier.padding(bottom=16.dp)) { DailySummaryCard(
                    records = records, date = date,
                    target = dayEnergy?.takeIf { it.ready && it.date == date }?.targetIntake,
                    recipeMacroGoals = recipeMacroGoals,
                    onCalorieDetail = null
                ) }
            }
            // 轻提示条：只提示、不拦截，也不自动删任何东西。点了滚到那条已有记录所在的餐次
            item(key="duplicate") {
                if (dup != null) {
                    DuplicateHintBar(
                event = com.healthdiary.app.data.ReminderEvent.similar("food", duplicatePair!!.newer.id.toString(), dup.id.toString(), duplicatePair.newer.createdAt),
                        text = "刚刚已记录过类似的「${dup.foodName}」",
                        onClick = {
                            val idx = MealType.all.indexOf(dup.mealType)
                            if (idx >= 0) {
                                scope.launch {
                                    // 列表项 = [建议卡?] + [提示条] + 四个餐次卡
                                    listState.animateScrollToItem(
                                        keys.indexOf("meal:${dup.mealType}").coerceAtLeast(0)
                                    )
                                }
                            }
                        },
                        modifier = Modifier.enterStagger(enter, index = 1, riseDp = 16.dp)
                    )
                }
            }
            MealType.all.forEachIndexed { i, meal ->
                val mealRecords=records.filter { it.mealType==meal }
                val addMeal: ()->Unit = { DietNavigation.visibleMeal.value=meal;pendingEntryMeal=meal;AddButtonState.set(true) }
                item(key="meal:$meal",contentType="meal-header") {
                    if(mealRecords.isEmpty()) Column(Modifier.padding(bottom=16.dp)) {
                        MealCard(meal,emptyList(),vm::delete,addMeal,enter,i+1,recordSwipe)
                    } else DietMealHeader(meal,mealRecords,addMeal)
                }
                mealRecords.forEachIndexed { rowIndex,record ->
                    item(key="food:${record.id}",contentType="food-record") {
                        Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal=16.dp)) {
                            if(rowIndex>0) HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant.copy(alpha=.4f))
                            FoodRow(record,swipe=recordSwipe,onDelete={ vm.delete(record) },
                                onSticker = { stickerRecordId = record.id }, onPortion={ updated ->
                                scope.launch {
                                    try { vm.updateRecord(updated) }
                                    catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                                    catch (_: Exception) { EaseToast.showError("分量保存失败 请重试") }
                                }
                            }, onEdit = { openRecordEditor(record) })
                        }
                    }
                }
                item(key="footer:$meal",contentType="meal-footer") {
                    if(mealRecords.isNotEmpty()) Column(Modifier.padding(bottom=16.dp)) {
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart=16.dp,bottomEnd=16.dp)).background(MaterialTheme.colorScheme.surface).padding(horizontal=16.dp)) {
                            QuickEntry("添加食物",MaterialTheme.colorScheme.primary,addMeal,Modifier.weight(1f)) {
                                Icon(EaseIcons.Add,null,tint=MaterialTheme.colorScheme.primary,modifier=Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // 「餐桌之外」——原型把两个**离开这一页**的入口收在这一块里：
            // 饮食日历（看整月吃了什么）和每日食谱推荐（还没吃之前先看方案）。
            // 它们不是「今天的记录」，所以不混进上面四个餐卡里。
            item(key="outside") {
                Column(Modifier.enterStagger(enter, index = 5, riseDp = 16.dp)) {
                    DesignSection("餐桌之外", action = {
                        androidx.compose.material3.TextButton(onClick = { navController.navigate(Routes.EATING_WINDOW) }) {
                            com.healthdiary.app.ui.components.EaseIcon(EaseIcons.Schedule, null, Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("轻断食", style = MaterialTheme.typography.labelMedium)
                        }
                    })
                    DesignRow(EaseIcons.FoodCalendar, "饮食日历", "整月每天吃了什么 · 一眼看全") {
                        navController.navigate(Routes.STICKER_CALENDAR)
                    }
                    DesignRow(EaseIcons.MenuBook, "每日食谱推荐", "先看方案 · 吃过之后再记入") {
                        navController.navigate(Routes.MEAL_PLANS)
                    }
                }
            }
        }


    }
    pendingEntryMeal?.let { meal ->
        fun dismissEntry() { pendingEntryMeal = null; AddButtonState.set(false) }
        FoodRecordMethodSheet(meal, date,
            onCamera = { dismissEntry(); navController.navigate(Routes.dietCamera(meal, date)) },
            onText = { dismissEntry(); navController.navigate(Routes.dietAdd(meal, date)) },
            onDismiss = ::dismissEntry)
    }
}

/**
 * 「+」在饮食页打开添加流程时，默认落在哪一餐。
 *
 * 通用加号按当前时间预选；餐段内的添加按钮保留其指定餐次。
 * 与拍照共用本地时间规则：5–11 点早餐、11–16 点午餐、16–22 点晚餐，其余加餐。
 */
private fun defaultMealForNow(): String = com.healthdiary.app.util.MealTime.at(System.currentTimeMillis())

/** 餐段对应的图标 */
private fun mealIcon(meal: String): EaseGlyph = when (meal) {
    MealType.BREAKFAST -> EaseIcons.FreeBreakfast
    MealType.LUNCH -> EaseIcons.LunchDining
    MealType.DINNER -> EaseIcons.DinnerDining
    else -> EaseIcons.Cookie
}

private fun mealHint(meal: String): String = when (meal) {
    MealType.BREAKFAST -> "把早餐记一笔"
    MealType.LUNCH -> "把午餐记一笔"
    MealType.DINNER -> "把晚餐记一笔"
    else -> "加餐、零食、饮料都记这儿"
}

@Composable
private fun DietMealHeader(meal: String, records: List<FoodRecordEntity>, onAdd: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart=16.dp,topEnd=16.dp)).background(MaterialTheme.colorScheme.surface).padding(start=16.dp,end=16.dp,top=10.dp,bottom=4.dp)) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            Text(MealType.label(meal),style=MaterialTheme.typography.titleSmall)
            Spacer(Modifier.width(10.dp))
            Text("${Format.kcal(records.sumOf { it.kcal.toDouble() }.toFloat())} kcal",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            IconButton(onClick=onAdd,modifier=Modifier.size(36.dp)) { Icon(EaseIcons.Add,"添加${MealType.label(meal)}",tint=MaterialTheme.colorScheme.primary,modifier=Modifier.size(19.dp)) }
        }
    }
}

@Composable
private fun MealCard(
    mealType: String,
    records: List<FoodRecordEntity>,
    onDelete: (FoodRecordEntity) -> Unit,
    onAdd: () -> Unit,
    enter: State<Float>,
    index: Int,
    swipe: RecordSwipeState
) {
    val kcal = records.sumOf { it.kcal.toDouble() }.toFloat()
    val scope = rememberCoroutineScope()
    // 「新记录往上浮 8dp」的像素值。slideInVertically 的 lambda 只给全高、拿不到密度，
    // 所以在这里先换算好
    val rowRisePx = with(LocalDensity.current) { 8.dp.roundToPx() }
    val addTap = remember { MutableInteractionSource() }
    SoftCard(tone = CardTone.Blue, wallpaperRole = com.healthdiary.app.ui.theme.WallpaperRole.GLASS,
        modifier = Modifier.enterStagger(enter, index = index, riseDp = 16.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 6.dp)
    ) {
        // 餐头：餐名 + 这一餐的 kcal，右侧一枚加号。
        // 原型（`meal-head`）的加号就在**这一行的右端**，不是卡片底部 ——
        // 空餐的时候它是最先看到的东西，放到底部要滚过去才找得到。
        Row(Modifier.fillMaxWidth().padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(MealType.label(mealType), style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.width(10.dp))
            Text("${Format.kcal(kcal)} kcal", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onAdd, modifier = Modifier.size(36.dp)) {
                Icon(
                    EaseIcons.Add,
                    contentDescription = "添加${MealType.label(mealType)}",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
        Spacer(Modifier.height(4.dp))

        if (records.isEmpty()) {
            // 空餐**必须是可点的加号入口**，不是一行灰字。
            // 原型这里是一个虚线框按钮「＋ 给早餐留一条记录」；
            // 原来写成死文本「暂无记录」，用户看着它点不动，只能去找底部那个入口。
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 10.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .then(if (com.healthdiary.app.ui.theme.LocalOpenWallpaper.current) Modifier else Modifier.dashedBorder(MaterialTheme.colorScheme.outlineVariant, corner = 12.dp, strokeWidth = 1.dp))
                    .clickable(interactionSource = addTap, indication = null) { onAdd() }
                    .padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    EaseIcons.Add,
                    null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "给${MealType.label(mealType)}留一条记录",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            records.forEachIndexed { i, r ->
                // 删除时先播退场、再从数据里删；直接删会让这一行瞬间消失、下面的内容跳一下
                val appear = remember(r.id) { MutableTransitionState(true) }
                AnimatedVisibility(
                    visibleState = appear,
                    // 淡入 + 高度展开 + 轻微上移 8dp，三者叠在一起读作「刚长出来」。
                    // 只有淡入会像幽灵浮现，只有展开又像被拉伸。
                    enter = fadeIn(tween(200)) + expandVertically(tween(240)) +
                        slideInVertically(tween(180)) { rowRisePx },
                    exit = fadeOut(tween(160)) + shrinkVertically(tween(200)),
                    label = "foodRow"
                ) {
                    Column {
                        if (i > 0) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant, thickness = 1.dp)
                        }
                        FoodRow(
                            record = r,
                            swipe = swipe,
                            onDelete = {
                                appear.targetState = false
                                scope.launch {
                                    delay(220)
                                    onDelete(r)
                                }
                            }
                        )
                    }
                }
            }
        }
        // 唯一的入口（「嘴馋记录」已整体删除），所以它独占整行——
        // 之所以保留 QuickEntry 而不是换成一个普通按钮：它的按压手感（pressScale、
        // 无水波纹）和卡片是配套的，换掉会让这一行看起来像另一套 UI。
        Row(Modifier.fillMaxWidth()) {
            QuickEntry(
                label = "添加食物",
                tint = MaterialTheme.colorScheme.primary,
                onClick = onAdd,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    EaseIcons.Add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/** 卡片底部那种「图标 + 文字」的快捷入口。两个并排时必须共用它，行高与左边界才不会错开 */
@Composable
private fun QuickEntry(
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: @Composable () -> Unit
) {
    val tap = remember { MutableInteractionSource() }
    Row(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(interactionSource = tap, indication = null, onClick = onClick)
            .pressScale(0.95f, tap)
            // 左边距 4dp + 卡片自身的 start=16dp = 20dp，
            // **和「暂无记录」、食物行文字的左边距完全一致**（那两处也是 16+4）。
            // 按钮和它上方的文字对齐，视觉上才是一条线；居中会让它看起来像个独立的控件。
            .padding(vertical = 11.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start
    ) {
        leading()
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = tint)
    }
}

/**
 * 一条饮食记录。
 *
 * ## 为什么贴纸单独占一列
 *
 * 贴纸不再是「行首的小图标」，而是**这一行视觉上的主角**（需求原话：贴纸本身是视觉主体）。
 * 所以给它一个固定 76dp 宽的槽位：贴纸在槽里居中、按自身比例缩放，最大 72×64dp；
 * 细长的（杯子、瓶子）放开到 68dp 高，否则会被压成一小截。
 *
 * ⚠️ 槽位宽度固定是**故意的**：贴纸有的宽有的窄，不固定的话每一行的文字起点都会错开，
 * 整张卡片看起来像没对齐。多出来的透明空隙是看不见的，不会显得空。
 *
 * ## 为什么文字分两行
 *
 * 老版把份量、价格、时间全塞在名称右边，名称只能分到 `weight(1f)` 里剩下的那点宽度，
 * 「米饭 + 青菜 等3项」这种名字必然被省略号截成「米饭 + ···」。
 * 现在第一行只放「名称 + 份量百分比」（份量紧挨名称，点它改分量），
 * 重量/价格/时间降到第二行，两块都读得全。
 */


@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun FoodRow(record: FoodRecordEntity, onDelete: () -> Unit, onEdit: (() -> Unit)? = null,
    onSticker: (() -> Unit)? = null,
    onPortion: ((FoodRecordEntity) -> Unit)? = null, swipe: RecordSwipeState) {
    var portionOpen by remember(record.id) { mutableStateOf(false) }
    val wholeGrams=record.portionReferenceGrams?.takeIf { it>0f } ?: record.grams
    if(portionOpen && record.grams>0f) FoodPortionSheet(record.foodName,wholeGrams,
        record.kcal/record.grams*wholeGrams,record.grams,onApply={ next ->
            val ratio=next/record.grams
            onPortion?.invoke(record.copy(grams=next,kcal=record.kcal*ratio,protein=record.protein*ratio,
                carb=record.carb*ratio,fat=record.fat*ratio,portionReferenceGrams=wholeGrams))
            portionOpen=false
        },onDismiss={ portionOpen=false })
    val ctx = LocalContext.current
    val unitOverrides by FoodUnitStore.overrides.collectAsStateWithLifecycle()

    val edit: () -> Unit = { if (swipe.revealedKey != null) swipe.revealedKey = null else onEdit?.invoke() }
    RecordSwipeRow("food:${record.id}", swipe, onDelete) {
        Row(
            Modifier
                .fillMaxWidth()
                // 行高跟着贴纸槽走：槽 68dp + 上下各 8dp 内边距。给 min 而不是固定高度，
                // 是因为系统字体放大时文字那一列会变高，行得跟着长，否则文字会被裁掉
                .heightIn(min = 84.dp)
                .then(
                    if (onEdit != null) Modifier.combinedClickable(
                        onClickLabel = "编辑饮食记录",
                        onClick = edit,
                        onLongClickLabel = "编辑饮食记录",
                        onLongClick = edit
                    ) else Modifier
                )
                .padding(vertical = 8.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .width(StickerSlotWidth)
                    .height(StickerSlotHeight)
                    .then(if (onSticker != null) Modifier
                        .semantics { contentDescription = "查看这餐的营养和建议" }
                        .clickable(role = androidx.compose.ui.semantics.Role.Button) {
                            if (swipe.revealedKey != null) swipe.revealedKey = null else onSticker()
                        } else Modifier),
                contentAlignment = Alignment.Center
            ) {
                FoodSticker(
                    path = record.imagePath,
                    // 记录编号当种子：同一条记录的角度永远一样，翻页、刷新、重进都不变
                    seed = record.id,
                    maxWidth = StickerMaxWidth,
                    maxHeight = StickerMaxHeight,
                    tallMaxHeight = StickerTallMaxHeight,
                    foodName = record.foodName
                )
            }
            Spacer(Modifier.width(8.dp))

            Column(Modifier.weight(1f)) {
                // 名称和百分比挨着放：可用宽度 = 整行宽 - 百分比按钮，然后把名称逐档缩字号塞进去。
                // 不要再给名称留「够长名字用」的整行宽度——短名字时那段留白会变成
                // 名称和数据之间的一大块空。长名字的代价应该是字号小一点，不是这段空隙。
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val density = LocalDensity.current
                    val measurer = rememberTextMeasurer()
                    val badgeWidth = if (onPortion != null) portionBadgeWidth(record.grams, wholeGrams) else 0.dp
                    // 留 2dp 余量：测量和真正排版差一两个像素时，名称不会被多截一个省略号
                    val nameMaxPx = with(density) { (maxWidth - badgeWidth - 2.dp).coerceAtLeast(0.dp).roundToPx() }
                    val baseStyle = MaterialTheme.typography.bodyLarge
                    val nameSize = remember(record.foodName, nameMaxPx, baseStyle) {
                        fitFoodNameFontSize(measurer, baseStyle, record.foodName, nameMaxPx)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // 行高压到 1.3em：默认 14sp 会吃到 20.5sp 的行盒，名称下面会多出半行空白
                        Text(record.foodName, fontSize = nameSize,
                            lineHeight = (nameSize.value * 1.3f).sp,
                            fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false))
                        if (onPortion != null) FoodPortionBadge(record.grams, wholeGrams, enabled = record.grams > 0f,
                            onClick = { portionOpen = true })
                    }
                }
                val meta = foodRowMeta(ctx, unitOverrides, record)
                if (meta.isNotEmpty()) {
                    // 不再额外加 Spacer：名称行和重量/时间行只隔一行自然行距（实测约 7dp）。
                    // 之前这里还有 2dp，加上百分比按钮 44dp 的最小高，实际空出约 24dp。
                    Text(
                        meta,
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = Int.MAX_VALUE,
                        overflow = TextOverflow.Clip
                    )
                }
                // 热量：数字是这一行唯一的强调色，单位压小压淡跟在后面。
                // 用基线对齐而不是居中——15sp 和 12sp 居中对齐时"kcal"会明显浮在数字中间
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        Format.kcal(record.kcal),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        " kcal",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }

            }
        }
    }
}

/** 食物名称可选字号：从 14sp 逐档缩到 10sp，取第一档能单行放下的。 */
private val FoodNameFontSizes = listOf(14f, 13f, 12f, 11f, 10f)

/**
 * 单行放下 [name] 的最大字号。
 *
 * 名称和百分比在同一行，长名字不能靠「多占宽度」解决——那正是名称和数据之间
 * 出现大段空白的来源；只能缩字号。缩到最小档仍放不下时由调用方省略号兜底。
 */
private fun fitFoodNameFontSize(measurer: TextMeasurer, base: TextStyle, name: String, maxWidthPx: Int): TextUnit {
    if (maxWidthPx <= 0) return FoodNameFontSizes.first().sp
    FoodNameFontSizes.forEach { size ->
        val width = measurer.measure(name, style = base.copy(fontSize = size.sp),
            maxLines = 1, softWrap = false).size.width
        if (width <= maxWidthPx) return size.sp
    }
    return FoodNameFontSizes.last().sp
}

/** 贴纸槽：固定宽度，保证每行的文字起点都对齐 */
private val StickerSlotWidth = 76.dp
private val StickerSlotHeight = 68.dp

/** 贴纸的显示上限。细长的放开到 [StickerTallMaxHeight] */
private val StickerMaxWidth = 72.dp
private val StickerMaxHeight = 64.dp
private val StickerTallMaxHeight = 68.dp

/**
 * 第二行：「450g · ¥14.50 · 14:17」，缺哪块就少哪块，一块都没有时整行不渲染。
 *
 * 份量沿用 [recordUnitLabel]：用户录的时候打的是「1 根」，列表里回显成「40g」
 * 等于把他输入的东西换了个说法。⚠️ 除不尽时它返回 null，这里退回克数
 * （「0.8碗」读起来比克数还费解）。
 */
private fun foodRowMeta(
    ctx: android.content.Context,
    unitOverrides: Map<String, FoodUnitSpec>,
    record: FoodRecordEntity
): String {
    val parts = mutableListOf<String>()
    if (record.grams > 0f) {
        parts += recordUnitLabel(ctx, unitOverrides, record.foodName, record.grams)
            ?: "${Format.grams(record.grams)}g"
    }
    val price = record.price
    if (price != null && price > 0.0) parts += "¥${Format.money(price)}"
    val time = DateUtils.hhmm(record.createdAt)
    if (time.isNotEmpty()) parts += time
    return parts.joinToString(" · ")
}


@Composable
private fun DailySummaryCard(
    records: List<FoodRecordEntity>,
    target: Float?,
    date: String,
    recipeMacroGoals: Triple<Float, Float, Float>?,
    onCalorieDetail: (() -> Unit)? = null
) {
    val dayRecords = remember(records, date) { records.filter { it.date == date } }
    NutritionScene(
        intake = dayRecords.sumOf { it.kcal.toDouble() }.toFloat(),
        target = target,
        carbG = dayRecords.sumOf { it.carb.toDouble() }.toFloat(),
        proteinG = dayRecords.sumOf { it.protein.toDouble() }.toFloat(),
        fatG = dayRecords.sumOf { it.fat.toDouble() }.toFloat(),
        date = date,
        recipeMacroGoals = recipeMacroGoals,
        records = dayRecords,
        onCalorieDetail = onCalorieDetail
    )
}
