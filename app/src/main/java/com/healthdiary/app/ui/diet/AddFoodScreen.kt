package com.healthdiary.app.ui.diet

import com.healthdiary.app.ui.components.EaseActivityDots
import com.healthdiary.app.ui.components.EaseToolbarButton

import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.ui.components.EasePlusIcon

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import com.healthdiary.app.ui.components.EaseLazyRow as LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
// 份量预设仍用 M3 的 FilterChip：它和紧挨着的 PriceInput 里的 chip 是同一套，
// 而分类标签用的是胶囊 AppChip——两者是不同用途的控件，不强行统一
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.R
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.FoodUnitStore
import com.healthdiary.app.data.FoodUnits
import com.healthdiary.app.data.entity.RecipeEntity
import com.healthdiary.app.ui.components.AppChip
import com.healthdiary.app.ui.components.AppTextField
import com.healthdiary.app.ui.components.ChipStyle
import com.healthdiary.app.ui.components.IconBadge
import com.healthdiary.app.ui.components.performRecordHaptic
import com.healthdiary.app.ui.components.pressScale
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.ui.components.EaseToast
import com.healthdiary.app.ui.components.EmptyState
import com.healthdiary.app.ui.components.FoodSticker
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import com.healthdiary.app.ui.components.RecordCategoryRail
import com.healthdiary.app.ui.theme.AccentGap
import com.healthdiary.app.ui.theme.FoodKcal
import com.healthdiary.app.ui.theme.InputFieldShape
import com.healthdiary.app.ui.components.MessageDialog
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.util.FoodCategory
import com.healthdiary.app.util.Format
import com.healthdiary.app.util.MealType
import kotlinx.coroutines.launch
import com.healthdiary.app.ui.components.easeFieldColors
import com.healthdiary.app.ui.components.EaseSecondaryButton
import com.healthdiary.app.ui.components.EasePrimaryButton
import com.healthdiary.app.ui.components.EaseAlertDialog

@Composable
fun AddFoodScreen(
    container: AppContainer,
    navController: NavController,
    initialMealType: String,
    date: String
) {
    var mealType by rememberSaveable(initialMealType) { mutableStateOf(initialMealType) }
    val vm: AddFoodViewModel = viewModel { AddFoodViewModel(container) }
    val results by vm.results.collectAsStateWithLifecycle()
    val recipes by vm.recipes.collectAsStateWithLifecycle()
    val truncated by vm.truncated.collectAsStateWithLifecycle()
    val lowCalorieHint by vm.lowCalorieHint.collectAsStateWithLifecycle()
    val averagePrice by vm.averageFoodPrice.collectAsStateWithLifecycle()

    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(FoodCategory.ALL) }
    var showCustomDialog by remember { mutableStateOf(false) }
    var officialLookupOpen by remember { mutableStateOf(false) }
    /** 正在编辑的自定义食物；null = 没在编辑。**和 showCustomDialog 是两条独立的路径** */
    var editing by remember { mutableStateOf<FoodHit?>(null) }
    var showRecipePicker by remember { mutableStateOf(false) }
    val requestedRecipe by DietNavigation.recipePickerRequest.collectAsStateWithLifecycle()
    LaunchedEffect(requestedRecipe) { if (requestedRecipe != null) showRecipePicker = true }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { DietNavigation.recipePickerRequest.value = null } }

    // ---- 「食物库里没有，让 AI 估一个」----
    // 进行中：按钮换成「估算中…」并禁用，防连点发出一串请求
    var aiLoading by remember { mutableStateOf(false) }
    // AI 估出来的值，预填进「新建自定义食物」弹窗。null = 当前不是在找 AI
    var aiPrefill by remember { mutableStateOf<FoodHit?>(null) }
    // 没配 Key / 这次没估出来的一句话提示。走 MessageDialog 说清楚，不静默失败
    var aiNotice by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    var selected by remember { mutableStateOf<FoodHit?>(null) }
    var grams by remember { mutableStateOf(100f) }
    var savingFood by remember { mutableStateOf(false) }

    // ---- 本次进入这个页面之后加过的东西 ----
    // key = FoodHit.key（自建是 `room:<id>`、营养库是 `lib:<名字>`）。
    //
    // ⚠️ 状态必须放在**屏幕级**：合并列表会随搜索/分类重排，行被 dispose 时行内的
    // remember 跟着没，圆圈和计数要么卡住要么提前弹回。
    //
    // ⚠️ 存的是**每条记录一个 id 的列表**，不是一个计数：连点两次加的是两条记录，
    // 撤销要按 id 删掉**最后那一条**，光有计数是删不掉的。
    var adds by remember { mutableStateOf<Map<String, List<SessionAdd>>>(emptyMap()) }
    /** 「已添加」面板是否打开（点底部结算栏打开） */
    var showAddedSheet by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    val keyboardVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val mealAdds = adds.mapValues { (_, rows) -> rows.filter { it.mealType == mealType } }.filterValues { it.isNotEmpty() }
    val sessionCount = QuickAddSession.totalCount(mealAdds)
    val sessionKcal = QuickAddSession.totalKcal(mealAdds)
    val categoryLabels = remember {
        listOf(FoodCategory.ALL, PersonalFoodsCategory) + FoodCategory.all + SavedStickerCategory
    }
    val displayCategory: (String) -> String = { if (it == FoodCategory.ALL) "常用" else it }

    BackHandler(enabled = savingFood) {}

    fun defaultPortion(hit: FoodHit): Float =
        FoodUnits.defaultGramsFor(FoodUnitStore.overrides.value, hit.name, hit.servingLabel, hit.servingGrams)

    fun recordInSession(hit: FoodHit, amount: Float, fromEditor: Boolean, price: Double? = null, expenseCategory: String? = null) {
        if (savingFood) return
        savingFood = true
        val targetMeal = mealType
        val unit = FoodUnits.specFor(FoodUnitStore.overrides.value, hit.name, hit.servingLabel, hit.servingGrams)
        val onError = {
            savingFood = false
            EaseToast.showError(if (fromEditor) "保存失败，填写内容已保留" else "添加失败，请重试")
        }
        val onAdded: (Long) -> Unit = { id ->
            adds = QuickAddSession.add(adds, hit.key, SessionAdd(
                id = id, name = hit.name, grams = amount, kcalPer100g = hit.kcalPer100g,
                unit = unit?.unit, gramsPerServing = unit?.gramsPerServing ?: 0f,
                mealType = targetMeal, imagePath = hit.imagePath, category = hit.category
            ))
            savingFood = false
            performRecordHaptic(context)
            if (fromEditor) {
                selected = null
            } else {
                EaseToast.showSuccess("已添加 ${hit.name} · ${Format.grams(amount)} g", "撤销") {
                    vm.deleteAdded(id) { adds = QuickAddSession.undo(adds, hit.key, id) }
                }
            }
        }
        if (fromEditor) {
            vm.addRecord(targetMeal, date, hit.toFoodEntity(), amount, price, expenseCategory, hit.imagePath,
                booheeCode = hit.booheeCode, onError = onError, onAdded = onAdded)
        } else {
            vm.quickAdd(targetMeal, date, hit.toFoodEntity(), amount, hit.imagePath, booheeCode = hit.booheeCode, onError = onError, onAdded = onAdded)
        }
    }

    // 手动/菜谱添加成功：广播快照 → 飘一条轻提示。列表仍在原地，可以直接接着加下一笔
    LaunchedEffect(vm) {
        vm.addedEvents.collect { EaseToast.showSuccess("已保存") }
    }

    var searchOpen by rememberSaveable { mutableStateOf(false) }
    val searchFocus = remember { FocusRequester() }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(searchOpen) {
        if (searchOpen) runCatching { searchFocus.requestFocus() }
    }

    // 根节点采用与首页一致的顶部液态玻璃滚动底座，搜索框收进右上角图标按钮
    Box(Modifier.fillMaxSize()) {
    com.healthdiary.app.ui.components.SubPageGlassScroll(
        title = "${stringResource(R.string.add_food_title)} · ${stringResource(mealLabelRes(mealType))}",
        onBack = { if (!savingFood) navController.popBackStack() },
        listState = listState,
        actions = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                EaseToolbarButton(EaseIcons.MenuBook, "疾控食物成分表", { officialLookupOpen = true })
                EaseToolbarButton(
                    icon = if (searchOpen) EaseIcons.Close else EaseIcons.Search,
                    description = if (searchOpen) "收起搜索" else "搜索食物",
                    onClick = {
                        if (searchOpen) {
                            query = ""
                            vm.setCategory(category)
                            vm.setQuery("")
                            focus.clearFocus()
                            searchOpen = false
                        } else {
                            searchOpen = true
                        }
                    }
                )
            }
        }
    ) { topInset ->
        val surfaceColor = MaterialTheme.colorScheme.surface
        Column(Modifier.fillMaxSize().background(surfaceColor).imePadding()) {
            androidx.compose.animation.AnimatedVisibility(
                visible = searchOpen || query.isNotEmpty(),
                enter = androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn(),
                exit = androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut()
            ) {
                Column(Modifier.fillMaxWidth().background(surfaceColor).padding(top = topInset)) {
                    AppTextField(
                        value = query,
                        onValueChange = {
                            query = it
                            vm.setCategory(if (it.isBlank()) category else FoodCategory.ALL)
                            vm.setQuery(it)
                        },
                        placeholder = stringResource(R.string.add_search_hint),
                        leadingIcon = EaseIcons.Search,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .focusRequester(searchFocus),
                        trailing = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = ""; vm.setCategory(category); vm.setQuery("") }) {
                                    Icon(EaseIcons.Close, stringResource(R.string.add_clear))
                                }
                            }
                        }
                    )
                    Spacer(Modifier.height(6.dp))
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                }
            }
            val searchShown = searchOpen || query.isNotEmpty()
            Row(Modifier.fillMaxWidth().weight(1f).background(surfaceColor)) {
                RecordCategoryRail(
                    labels = categoryLabels.map(displayCategory),
                    selected = displayCategory(category).takeIf { query.isBlank() },
                    onSelect = { label ->
                        category = if (label == "常用") FoodCategory.ALL else label
                        query = ""
                        vm.setQuery("")
                        vm.setCategory(category)
                        focus.clearFocus()
                    },
                    modifier = Modifier.fillMaxHeight(),
                    topPadding = if (searchShown) 0.dp else topInset
                )
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxHeight().background(surfaceColor),
                    contentPadding = PaddingValues(
                        start = 10.dp,
                        end = 10.dp,
                        top = if (searchShown) 8.dp else topInset,
                        bottom = 12.dp
                    )
                ) {
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            when {
                                query.isNotBlank() -> "搜索结果"
                                category == FoodCategory.ALL -> "常用食物"
                                else -> displayCategory(category)
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { showCustomDialog = true }) { Text("新建") }
                    }
                    if (query.isNotBlank() && results.firstOrNull()?.source == com.healthdiary.app.data.nutrition.source.SOURCE_BOOHEE) {
                        Text("薄荷科学", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(bottom = 6.dp))
                    }
                }
                if (results.isEmpty()) {
                    item {
                        EmptyState(
                            EaseIcons.Search,
                            if (query.isBlank()) stringResource(R.string.add_empty_none)
                            else stringResource(R.string.add_empty_query, query)
                        )
                    }
                    // 搜了但库里没有 → 给一条 AI 兜底。**空搜索时不给**：
                    // 还没输入任何东西的时候摆一个「让 AI 估算「」」既没意义也点不动
                    if (query.isNotBlank()) {
                        item {
                            Column(
                                Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                EaseSecondaryButton(
                                    onClick = {
                                        // 先起 loading 再发请求：AI 要等几秒，不给反馈用户会以为没点上
                                        aiLoading = true
                                        aiNotice = null
                                        scope.launch {
                                            when (val r = vm.estimateByAi(query)) {
                                                is AiEstimateResult.Ok -> {
                                                    // 预填进「新建自定义食物」弹窗——**不直接入库**。
                                                    // 估错在这件事上是常态，用户扫一眼改一改再存
                                                    aiPrefill = FoodHit(
                                                        key = AI_HIT_KEY,
                                                        name = r.value.name,
                                                        category = r.value.category,
                                                        kcalPer100g = r.value.kcalPer100g,
                                                        proteinPer100g = r.value.proteinPer100g,
                                                        carbPer100g = r.value.carbPer100g,
                                                        fatPer100g = r.value.fatPer100g
                                                    )
                                                    showCustomDialog = true
                                                }
                                                AiEstimateResult.NotConfigured ->
                                                    aiNotice = "还没配置 AI 服务。去「我的 → 设置 → AI 服务」填一个 Key，" +
                                                        "回来就能用了；不想配的话，上面「新建自定义食物」也能手动填。"
                                                AiEstimateResult.Failed ->
                                                    aiNotice = "AI 这次没估出来（可能是网络问题，也可能它不认识这个名字）。" +
                                                        "可以再试一次 · 或者直接手动填"
                                            }
                                            aiLoading = false
                                        }
                                    },
                                    enabled = !aiLoading
                                ) {
                                    if (aiLoading) {
                                        EaseActivityDots(modifier = Modifier.size(16.dp))
                                    } else {
                                        Icon(EaseIcons.AutoFixHigh, null, modifier = Modifier.size(17.dp))
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (aiLoading) "AI 估算中…" else "让 AI 估算「$query」")
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "AI 给出每 100 克的营养估计，你可以改；确认之后才存进食物库",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.outline,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    // 额度不多时的引导语。**只是引导**：下面的列表照样能点、能加，
                    // 高卡食物也没有被藏起来——用户想吃随时可以搜
                    lowCalorieHint?.let { hint ->
                        item {
                            Text(
                                hint,
                                style = MaterialTheme.typography.labelMedium,
                                // 与「预计摄入」「热量缺口」同一支琥珀色：全 App 只有热量用这个色
                                color = AccentGap,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp, bottom = 4.dp)
                            )
                        }
                    }
                    itemsIndexed(results, key = { _, hit -> hit.key }) { index, hit ->
                        FoodSearchRow(
                            hit = hit,
                            // 已经存在于这一餐的历史记录**不预标**，只有本次进来之后加的才算
                            addedCount = QuickAddSession.countOf(mealAdds, hit.key),
                            enabled = !savingFood,
                            onQuickAdd = { recordInSession(hit, defaultPortion(hit), fromEditor = false) },
                            onEdit = {
                                focus.clearFocus()
                                grams = defaultPortion(hit)
                                selected = hit
                            },
                            // 只有自定义食物能改：内置库和营养库都不是用户的，改了也没地方存
                            onLongClick = if (hit.isCustom) {
                                { editing = hit }
                            } else null
                        )
                        if (index != results.lastIndex) {
                            HorizontalDivider(
                                // 0.5dp：比原来那 1dp 细一半，分隔线不该跟内容抢注意力
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant,
                                // 从**文字起点**开始画，图标块下方留白 ——
                                // 通栏的线会把「图标属于这一行」切断
                                modifier = Modifier.padding(start = FoodIconBoxSize + 12.dp)
                            )
                        }
                    }
                    if (truncated) {
                        item {
                            Text(
                                stringResource(R.string.add_truncated),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp)
                            )
                        }
                    }
                }
            }
        }
            if (!keyboardVisible) SessionBar(
                meal = stringResource(mealLabelRes(mealType)),
                summary = "$sessionCount 项 · ${Format.kcal(sessionKcal)} kcal",
                doneLabel = stringResource(R.string.add_summary_done),
                expandLabel = stringResource(R.string.added_expand),
                onOpen = { showAddedSheet = true },
                onDone = { if (!savingFood) navController.popBackStack() }
            )
        }
    }

    if (officialLookupOpen) ChinaFoodCompositionSheet(initialQuery = query, onSelect = { entry ->
        selected = FoodHit(key = "official:${entry.name}", name = entry.name, category = entry.category,
            kcalPer100g = entry.kcalPer100g, proteinPer100g = entry.proteinPer100g, carbPer100g = entry.carbPer100g,
            fatPer100g = entry.fatPer100g, fromLibrary = true, source = entry.source)
        grams = 100f
        officialLookupOpen = false
    }, onDismiss = { officialLookupOpen = false })

    selected?.let { hit ->
        QuantitySheet(
            food = hit.toFoodEntity(),
            onMealChange = { mealType = it },
            servingGrams = hit.servingGrams,
            servingLabel = hit.servingLabel,
            referenceNote = hit.fromLibrary && hit.source != com.healthdiary.app.data.nutrition.source.SOURCE_BOOHEE,
            referenceSource = hit.source,
            imagePath = hit.imagePath,
            saving = savingFood,
            extraNutrition = { FoodExtraNutrition(hit.booheeCode, grams, container.nutritionEngine) },
            averagePrice = averagePrice,
            mealType = mealType,
            grams = grams,
            onGramsChange = { grams = it },
            onConfirm = { price, expenseCategory ->
                recordInSession(hit, grams, fromEditor = true, price = price, expenseCategory = expenseCategory)
            },
            onDismiss = { if (!savingFood) selected = null }
        )
    }

    // ---- 已添加面板：点结算栏打开 ----
    if (showAddedSheet) {
        AddedSheet(
            mealType = mealType,
            onMealChange = { mealType = it },
            adds = mealAdds,
            onResize = { key, add, newGrams ->
                vm.resizeAdded(add.id, newGrams) {
                    adds = QuickAddSession.resize(adds, key, add.id, newGrams)
                }
            },
            onDelete = { key, add ->
                vm.deleteAdded(add.id) { snapshot ->
                    adds = QuickAddSession.undo(adds, key, add.id)
                    EaseToast.showSuccess(
                        context.getString(R.string.added_deleted, add.name),
                        context.getString(R.string.add_toast_undo)
                    ) {
                        // 撤销删除：把快照当新记录插回去，再用**新 id** 记回账本
                        vm.restoreAdded(snapshot) { newId ->
                            adds = QuickAddSession.add(
                                adds, key, add.copy(id = newId)
                            )
                        }
                    }
                }
            },
            onDone = {
                showAddedSheet = false
                navController.popBackStack()
            },
            onDismiss = { showAddedSheet = false }
        )
    }

    if (showRecipePicker) {
        RecipePickerDialog(
            recipes = requestedRecipe?.let { id -> recipes.filter { it.id == id } } ?: recipes,
            onPick = { recipe ->
                vm.addRecipeToMeal(mealType, date, recipe)
                DietNavigation.recipePickerRequest.value = null
                showRecipePicker = false
            },
            onDismiss = { DietNavigation.recipePickerRequest.value = null; showRecipePicker = false }
        )
    }

    // 新建和编辑**共用同一个弹窗**，靠 existing 是否为 null 区分。
    // 两处回调合流到 afterSave：保存后都是关弹窗 + 清搜索（否则刚改完的名字
    // 可能不匹配当前搜索词，列表里看不到，用户会以为没保存上）
    val afterSave: () -> Unit = {
        showCustomDialog = false
        editing = null
        // 预填也要清：不清的话，下次从别处打开「新建自定义食物」会带上上一次 AI 的值
        aiPrefill = null
        query = ""
        vm.setQuery("")
        category = FoodCategory.ALL
        vm.setCategory(FoodCategory.ALL)
    }

    if (showCustomDialog) {
        CustomFoodDialog(
            existing = null,
            // AI 估的值走 prefill（新建语义），不是 existing（那是「编辑」）
            prefill = aiPrefill,
            onSave = { name, cat, kcal, p, c, f ->
                vm.saveCustomFood(null, name, cat, kcal, p, c, f)
                afterSave()
                EaseToast.showSuccess("已添加")
            },
            onDismiss = {
                showCustomDialog = false
                aiPrefill = null
            }
        )
    }

    aiNotice?.let { msg ->
        MessageDialog(title = "AI 估算", message = msg, onDismiss = { aiNotice = null })
    }

    editing?.let { hit ->
        CustomFoodDialog(
            existing = hit,
            onSave = { name, cat, kcal, p, c, f ->
                // 带着 id 走 update 分支。id 为 null 说明这条不是 Room 来的，不该走到这里
                vm.saveCustomFood(hit.id, name, cat, kcal, p, c, f)
                afterSave()
            },
            onDismiss = { editing = null }
        )
    }

    }
}

@Composable
private fun RecipePickerDialog(
    recipes: List<RecipeEntity>,
    onPick: (RecipeEntity) -> Unit,
    onDismiss: () -> Unit
) {
    EaseAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("从菜谱添加") },
        text = {
            Column(Modifier.height(380.dp)) {
                if (recipes.isEmpty()) {
                    Text(
                        "还没有菜谱，可在「我的 → 食谱收藏」中创建",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        items(recipes, key = { it.id }) { recipe ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { onPick(recipe) }
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(recipe.name, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        "${recipe.kcal} kcal · 蛋白 ${Format.grams(recipe.protein)}g · 碳水 ${Format.grams(recipe.carb)}g · 脂肪 ${Format.grams(recipe.fat)}g",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    EaseIcons.AddCircleOutline,
                                    "添加",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

/** 行高（需求指定 72dp） */
private val FoodRowHeight = 72.dp

/** 左侧贴纸或分类图标的宽度 */
private val FoodIconBoxSize = 44.dp

/** 加号圆的视觉直径与触区。**触区才是 clickable 的那个**，视觉 28 触区 44 */
private val QuickAddSize = 28.dp
private val QuickAddTouchSize = 44.dp

/** 快速添加的连点保护窗口（需求指定 250ms） */

/** 没有单位的食物，快速添加时记 100g */

@StringRes
private fun mealLabelRes(meal: String): Int = when (meal) {
    MealType.BREAKFAST -> R.string.meal_breakfast
    MealType.LUNCH -> R.string.meal_lunch
    MealType.DINNER -> R.string.meal_dinner
    else -> R.string.meal_snack
}

@Composable
private fun SessionBar(
    meal: String,
    summary: String,
    doneLabel: String,
    expandLabel: String,
    onOpen: () -> Unit,
    onDone: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(thickness = 0.5.dp, color = colors.outlineVariant.copy(alpha = 0.45f))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable(onClick = onOpen).padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconBadge(EaseIcons.Restaurant, colors.primary, size = 34.dp, corner = 10.dp)
                Column(Modifier.weight(1f)) {
                    Text(meal, style = MaterialTheme.typography.labelLarge)
                    Text(summary, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                }
                Icon(EaseIcons.KeyboardArrowUp, expandLabel, Modifier.size(16.dp), tint = colors.onSurfaceVariant)
            }
            EasePrimaryButton(doneLabel, onDone)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)   // combinedClickable 还是实验 API
@Composable
private fun FoodSearchRow(
    hit: FoodHit,
    addedCount: Int,
    enabled: Boolean,
    onQuickAdd: () -> Unit,
    onEdit: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).heightIn(min = FoodRowHeight).clip(RoundedCornerShape(10.dp))
                .combinedClickable(
                    enabled = enabled, onClickLabel = "编辑份量", onClick = onEdit, onLongClick = onLongClick
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(FoodIconBoxSize), contentAlignment = Alignment.Center) {
                FoodSticker(path = hit.imagePath, seed = hit.name.hashCode().toLong(),
                    foodName = hit.name, category = hit.category, maxWidth = 36.dp, maxHeight = 36.dp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(hit.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                KcalLine(hit)
            }
        }
        Spacer(Modifier.width(8.dp))
        QuickAddButton(addedCount, enabled, onQuickAdd)
    }
}

/**
 * 行里那行热量：「114 kcal / 1个」。
 *
 * 数字单独放大、加粗、上珊瑚色，单位压小压淡 —— 一列食物里真正被横向比较的就是
 * 这个数字，名字反而一眼扫过。
 *
 * 「/ 1个」里的单位来自 `FoodUnits`（有个人默认值时以个人值为准），
 * **没配单位的食物写 100g**，不在代码里硬编。
 */
@Composable
private fun KcalLine(hit: FoodHit) {
    val overrides by FoodUnitStore.overrides.collectAsStateWithLifecycle()
    val spec = FoodUnits.specFor(overrides, hit.name, hit.servingLabel, hit.servingGrams)
    // 有单位 → 报「1 份」的热量；没有 → 报每 100g（和库里的口径一致）
    val shownKcal = if (spec != null) hit.kcalPer100g * spec.gramsPerServing / 100f
    else hit.kcalPer100g
    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            Format.kcal(shownKcal),
            style = MaterialTheme.typography.bodyLarge,   // 15sp
            fontWeight = FontWeight.SemiBold,
            color = FoodKcal
        )
        Spacer(Modifier.width(3.dp))
        Text(
            if (spec != null) {
                stringResource(R.string.add_row_kcal_unit, stringResource(spec.unit.labelRes))
            } else {
                stringResource(R.string.add_row_kcal_100g)
            },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * 右侧那枚加号 / 对勾。
 *
 * 三态：没加过 = 中性圆 + 加号；加过 1 份 = accent 实心 + 白勾；
 * 加了 2 份以上 = 实心里显示数字（这时勾不如下面那个数字有用——用户在数加了几次）。
 *
 * ⚠️ 视觉 28dp、触区 44dp：**外层 44dp 的 Box 才是 clickable 的**，
 * 圆本身只有 28dp。直接给圆挂点击会得到一个连拇指都按不准的目标。
 */
@Composable
private fun QuickAddButton(addedCount: Int, enabled: Boolean, onClick: () -> Unit) {
    val added = addedCount > 0
    Box(
        Modifier
            .size(QuickAddTouchSize)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(QuickAddSize)
                .clip(CircleShape)
                .background(
                    if (added) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceVariant
                ),
            contentAlignment = Alignment.Center
        ) {
            when {
                // 加了两次以上：数字比勾有用得多
                addedCount > 1 -> Text(
                    addedCount.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )

                added -> Icon(
                    EaseIcons.Check,
                    contentDescription = stringResource(R.string.add_action_done),
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )

                else -> EasePlusIcon(
                    color = MaterialTheme.colorScheme.onSurface,
                    contentDescription = stringResource(R.string.add_action_add)
                )
            }
        }
    }
}

/**
 * 自定义食物的**新建 / 编辑**弹窗。[existing] 为 null 是新建，非 null 是编辑。
 *
 * ⚠️ 字段回填的 `remember` **必须带初值当 key**：不带的话，编辑完一条再长按
 * 另一条，字段还是上一条的值 —— 而这是「编辑」类界面最要命的一种错。
 */
@Composable
private fun CustomFoodDialog(
    existing: FoodHit?,
    /**
     * **新建时**的字段初值。目前只有一个来源：AI 估算的结果预填进来（见 [FoodEstimate]）。
     *
     * 刻意和 [existing] 分成两个参数：`existing != null` 同时意味着「标题写编辑」
     * 和「保存走 update 分支」，而 AI 预填属于**新建**——把 AI 的值塞进 [existing]
     * 会让它走成 update，拿一个不存在的 id 去改。
     */
    prefill: FoodHit? = null,
    onSave: (name: String, category: String, kcal: Float, protein: Float, carb: Float, fat: Float) -> Unit,
    onDismiss: () -> Unit
) {
    // 120.0 要显示成「120」，否则回填时每个框都拖着一串 .0
    fun num(v: Float) = if (v == v.toInt().toFloat()) v.toInt().toString() else v.toString()

    // 字段初值只认这一个：编辑看 existing，新建看 prefill
    val seed = existing ?: prefill

    var name by remember(seed) { mutableStateOf(seed?.name ?: "") }
    var category by remember(seed) { mutableStateOf(seed?.category ?: "其他") }
    var kcal by remember(seed) { mutableStateOf(seed?.kcalPer100g?.let(::num) ?: "") }
    var protein by remember(seed) { mutableStateOf(seed?.proteinPer100g?.let(::num) ?: "") }
    var carb by remember(seed) { mutableStateOf(seed?.carbPer100g?.let(::num) ?: "") }
    var fat by remember(seed) { mutableStateOf(seed?.fatPer100g?.let(::num) ?: "") }
    // 名称只在**失焦之后**才报错。一打开就飘红是在骂用户，他还没开始填
    var nameTouched by remember(seed) { mutableStateOf(false) }

    fun parse(t: String) = t.toFloatOrNull() ?: 0f
    val nameBad = name.isBlank()

    // 打开即聚焦名称框、直接弹键盘 —— 省掉一次点击。
    // 名称是唯一必填项，也是用户每次都要碰的第一个字段
    EaseAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "新建自定义食物" else "编辑自定义食物") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                com.healthdiary.app.ui.theme.WallpaperControl {
                    val nameFocus = remember { FocusRequester() }
                    LaunchedEffect(nameFocus) { nameFocus.requestFocus() }
                    OutlinedTextField(
                        colors = easeFieldColors(),
                        value = name,
                        onValueChange = { name = it; nameTouched = true },
                        label = { Text("名称") },
                        singleLine = true,
                        // 清空按钮只在有内容时出现。和顶部搜索框同一个范式，
                        // 用户不用长按全选再删
                        trailingIcon = if (name.isNotEmpty()) {
                            {
                                IconButton(onClick = { name = "" }) {
                                    Icon(EaseIcons.Close, "清空名称")
                                }
                            }
                        } else null,
                        isError = nameTouched && nameBad,
                        supportingText = if (nameTouched && nameBad) {
                            { Text("请输入食物名称") }
                        } else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(nameFocus)
                            .onFocusChanged { if (!it.isFocused && name.isNotEmpty()) nameTouched = true },
                        shape = InputFieldShape
                    )
                }

                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FoodCategory.all.forEach { c ->
                        AppChip(
                            label = c,
                            selected = category == c,
                            onClick = { category = c },
                            style = ChipStyle.Solid
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField(kcal, { kcal = it }, "热量", "kcal", Modifier.weight(1f))
                    NumField(protein, { protein = it }, "蛋白质", "g", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField(carb, { carb = it }, "碳水", "g", Modifier.weight(1f))
                    NumField(fat, { fat = it }, "脂肪", "g", Modifier.weight(1f))
                }
                Text(
                    "以上均为每 100 克的数值",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (existing != null) {
                    // 需求 5 选的是 A：只改食物库，历史记录不动（food_record 存的是快照）。
                    // 不说这句的话，用户改完会去翻今天的午饭，发现没变，以为没保存上
                    Text(
                        "修改只影响以后添加的记录，已经记下的那份不会变",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            // 用**实心按钮**而不是 TextButton：TextButton 的禁用/启用只差一个文字颜色，
            // 灰字和蓝字在浅色弹窗上几乎分不出来，用户会一直怀疑自己能不能点
            EasePrimaryButton(
                onClick = {
                    onSave(name.trim(), category, parse(kcal), parse(protein), parse(carb), parse(fat))
                },
                enabled = !nameBad
            ) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

/**
 * 数值输入框。**标签只写名字、单位走 `suffix`、占位给个例子** —— 三样分开。
 *
 * 旧版把单位和标签揉在一起（「热量 kcal」）当浮动 label 用：填起来之后 label 缩到
 * 上边框，框里只剩一个孤零零的数字，用户既不确定这是哪个字段，也不知道要不要
 * 自己打「kcal」。`suffix` 是**框内但不可编辑**的，用户不会去动它。
 *
 * `keyboardType = Decimal` 本来就有，别去掉 —— 默认键盘允许中文，用户能打出字来。
 */
@Composable
private fun NumField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    unit: String,
    modifier: Modifier = Modifier
) {
    com.healthdiary.app.ui.theme.WallpaperControl {
OutlinedTextField(
        colors = easeFieldColors(),
        value = value,
        onValueChange = { input -> onValueChange(input.filter { it.isDigit() || it == '.' }) },
        label = { Text(label) },
        suffix = { Text(unit, style = MaterialTheme.typography.labelSmall) },
        placeholder = { Text("例如 120", style = MaterialTheme.typography.bodySmall) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = modifier,
        shape = InputFieldShape
    )
}
}

/**
 * AI 预填那条 [FoodHit] 的 key。
 *
 * 它**永远不会出现在搜索结果列表里**（只作为弹窗初值传一次），所以不需要跟真实命中区分——
 * 给个固定值是为了构造时不必编一个假 id。
 */
private const val AI_HIT_KEY = "ai-estimate"
