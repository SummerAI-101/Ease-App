package com.healthdiary.app.ui.diet

import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.healthdiary.app.R
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.FoodRecordEntity
import com.healthdiary.app.ui.components.EaseIcon as Icon
import com.healthdiary.app.ui.components.EasePrimaryButton
import com.healthdiary.app.ui.components.EaseSecondaryButton
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.EaseToast
import com.healthdiary.app.ui.components.EaseToolbarButton
import com.healthdiary.app.ui.components.FoodSticker
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.icons.EaseGlyph
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.util.PosterShare
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val PW = 324.dp
internal val DietPosterPageHeight = PW * (4f / 3f)
private val THUMB_W = 82.dp
private val THUMB_H = 100.dp
private val MaxPosterWidth = 540.dp

private enum class PosterEditorTool(val label: String, val icon: EaseGlyph) {
    TEMPLATE("换模板", EaseIcons.GridView),
    CONTENT("换内容", EaseIcons.EditNote),
    LAYOUT("换排版", EaseIcons.Tune)
}

/** 各套海报的配色、纸面和排版风格。 */
enum class PosterStyle(val label: String) {
    NOTEBOOK("干饭日记"),
    JOURNAL("撕纸手账"),
    CREAM("拍立得日记"),
    MENU("手写菜单"),
    MAGAZINE("餐桌画报"),
    WHITE("便当色块"),
}

private fun styleSubtitleOf(style: PosterStyle): String = when (style) {
    PosterStyle.NOTEBOOK -> "手账便签"
    PosterStyle.JOURNAL -> "复古拼贴"
    PosterStyle.CREAM -> "奶油相框"
    PosterStyle.MENU -> "餐单清单"
    PosterStyle.MAGAZINE -> "杂志大图"
    PosterStyle.WHITE -> "清爽色块"
}

private fun accentOf(style: PosterStyle): Color = when (style) {
    PosterStyle.NOTEBOOK -> Color(0xFF775A53)
    PosterStyle.JOURNAL -> Color(0xFF7A4C18)
    PosterStyle.CREAM -> Color(0xFF855847)
    PosterStyle.MENU -> Color(0xFF48674F)
    PosterStyle.MAGAZINE -> Color(0xFFAD422E)
    PosterStyle.WHITE -> Color(0xFF535E3D)
}

@Composable
fun DietPosterScreen(container: AppContainer, navController: NavController, date: String, previewRecords: List<FoodRecordEntity>? = null) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    val exportTile = rememberGraphicsLayer()
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val draftStore = remember(ctx) { DietPosterDraftStore(ctx) }
    val draft = remember(date) { draftStore.load(date) }

    val observedRecords by container.repository.foodRecordDao.observeByDate(date)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val energyFlow = remember(container, date) { container.energy.observe(date) }
    val energy by energyFlow.collectAsStateWithLifecycle(initialValue = null)
    val calorieGoal = energy?.takeIf { it.date == date && it.ready }?.targetIntake

    val allRecords = previewRecords ?: observedRecords
    var excluded by rememberSaveable(date) { mutableStateOf(draft.excluded) }
    var foodOrder by rememberSaveable(date) { mutableStateOf(draft.foodOrder) }
    var foodEdits by rememberSaveable(date) { mutableStateOf(draft.foodEdits) }
    val orderedRecords = remember(allRecords, foodOrder, foodEdits) { shareFoodRecords(allRecords, foodOrder, foodEdits) }
    val foodNotes = remember(foodEdits) { shareFoodNotes(foodEdits) }
    val records = orderedRecords.filterNot { it.id in excluded }

    var editorVisible by rememberSaveable(date) { mutableStateOf(true) }
    var activeTool by rememberSaveable(date) { mutableStateOf<PosterEditorTool?>(null) }
    fun collapseEditor() {
        activeTool = null
        editorVisible = false
    }

    var customTitle by rememberSaveable(date) { mutableStateOf(draft.title) }
    var caption by rememberSaveable(date) { mutableStateOf(draft.caption) }
    var style by rememberSaveable(date) { mutableStateOf(draft.style) }
    var busy by remember { mutableStateOf(false) }

    var showMealDate by rememberSaveable(date) { mutableStateOf(draft.dates) }
    var showNotebookMeals by rememberSaveable(date) { mutableStateOf(draft.notebookMeals) }
    var showKcal by rememberSaveable(date) { mutableStateOf(draft.calories) }
    var showGrams by rememberSaveable(date) { mutableStateOf(draft.grams) }
    var showPrice by rememberSaveable(date) { mutableStateOf(draft.prices) }
    var nameStyle by rememberSaveable(date) { mutableStateOf(draft.names) }
    var arrangement by rememberSaveable(date) { mutableStateOf(draft.arrangement) }
    var decorations by rememberSaveable(date) { mutableStateOf(draft.decorations) }
    var arcAbove by rememberSaveable(date) { mutableStateOf(draft.arcAbove) }
    var arcCurve by rememberSaveable(date) { mutableFloatStateOf(draft.curve) }

    fun saveDraft() = draftStore.save(
        date,
        draft.copy(
            excluded = excluded, foodOrder = foodOrder, foodEdits = foodEdits, title = customTitle, caption = caption,
            style = style, dates = showMealDate, notebookMeals = showNotebookMeals,
            calories = showKcal, grams = showGrams, prices = showPrice,
            names = nameStyle, arrangement = arrangement, decorations = decorations,
            arcAbove = arcAbove, curve = arcCurve
        )
    )
    SideEffect { saveDraft() }
    DisposableEffect(date) { onDispose { saveDraft() } }

    // 展开某项编辑面板时，按返回键先收起面板
    BackHandler(enabled = activeTool != null) { activeTool = null }

    val sampleRecords = remember(records) { records.take(4) }
    val previewScroll = rememberScrollState()
    val colors = MaterialTheme.colorScheme

    fun capture(onReady: suspend (android.graphics.Bitmap) -> Unit) {
        if (busy || records.isEmpty()) return
        busy = true
        scope.launch {
            try {
                val bmp = DietPosterRenderer.capture(layer, exportTile, density, direction)
                try {
                    onReady(bmp)
                } finally {
                    bmp.recycle()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (t: Throwable) {
                Log.e("EasePoster", "海报渲染失败", t)
                EaseToast.showError("海报生成失败：${t.javaClass.simpleName}")
            } finally {
                busy = false
            }
        }
    }

    Box(Modifier.fillMaxSize().background(colors.background)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            SubTopBar(stringResource(R.string.tool_collage), onBack = { navController.popBackStack() }) {
                if (!editorVisible) {
                    EaseToolbarButton(EaseIcons.EditNote, "展开编辑工具", { editorVisible = true }, enabled = !busy)
                } else if (activeTool != null) {
                    Surface(
                        onClick = { activeTool = null },
                        shape = CircleShape,
                        color = colors.surfaceContainerLow
                    ) {
                        Text(
                            "收起面板",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            }

            // 简洁状态条
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "${style.label} · ${records.size} 样食物 · 1 张长图",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant
                )
                if (activeTool != null) {
                    Text(
                        "实时预览",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.primary
                    )
                }
            }

            // 实时海报预览舞台
            BoxWithConstraints(
                Modifier.weight(1f).fillMaxWidth()
            ) {
                val posterWidth = (maxWidth - 32.dp).coerceIn(1.dp, MaxPosterWidth)
                val posterDensity = Density(density.density * (posterWidth / PW), density.fontScale)
                Box(
                    Modifier.fillMaxSize().verticalScroll(previewScroll),
                    contentAlignment = Alignment.TopCenter
                ) {
                    CompositionLocalProvider(LocalDensity provides posterDensity) {
                        Box(
                            Modifier
                                .width(PW)
                                .clip(RoundedCornerShape(14.dp))
                                .semantics {
                                    contentDescription = "饮食分享海报"
                                    if (editorVisible) onClick("收起编辑工具") {
                                        if (activeTool != null) activeTool = null else collapseEditor()
                                        true
                                    }
                                }
                                .pointerInput(date, editorVisible, activeTool) {
                                    if (editorVisible) detectTapGestures {
                                        if (activeTool != null) activeTool = null else collapseEditor()
                                    }
                                }
                                .drawWithContent {
                                    layer.record { this@drawWithContent.drawContent() }
                                    drawLayer(layer)
                                }
                        ) {
                            DietPosterContent(
                                date = date, records = records, style = style,
                                showMealDate = showMealDate, showNotebookMeals = showNotebookMeals, showKcal = showKcal,
                                showGrams = showGrams, showPrice = showPrice,
                                customTitle = customTitle, caption = caption, foodNotes = foodNotes,
                                nameStyle = nameStyle, arrangement = arrangement, decorations = decorations,
                                arcAbove = arcAbove, arcCurve = arcCurve, calorieGoal = calorieGoal
                            )
                        }
                    }
                }
            }

            // 统一底部三项编辑工作台（换模板 / 换内容 / 换排版 全部使用一致的实时编辑托盘）
            if (editorVisible) {
                val trayShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .clip(trayShape)
                        .background(colors.surfaceContainerLow)
                        .border(0.8.dp, colors.outlineVariant.copy(alpha = 0.45f), trayShape)
                ) {
                    // 展开中的编辑内容区
                    AnimatedVisibility(
                        visible = activeTool != null,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        AnimatedContent(
                            targetState = activeTool,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "dietPosterTray"
                        ) { tool ->
                            when (tool) {
                                PosterEditorTool.TEMPLATE -> Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    PosterStyle.entries.forEach { template ->
                                        PosterThumb(
                                            style = template,
                                            selected = template == style,
                                            date = date,
                                            records = sampleRecords,
                                            showMealDate = showMealDate,
                                            showNotebookMeals = showNotebookMeals,
                                            showKcal = showKcal,
                                            showGrams = showGrams,
                                            showPrice = showPrice,
                                            nameStyle = nameStyle,
                                            arrangement = arrangement,
                                            decorations = decorations,
                                            arcAbove = arcAbove,
                                            arcCurve = arcCurve,
                                            calorieGoal = calorieGoal
                                        ) { style = template }
                                    }
                                }

                                PosterEditorTool.CONTENT -> PosterContentPanel(
                                    foods = orderedRecords,
                                    excluded = excluded,
                                    onExcluded = { excluded = it },
                                    fields = (if (style == PosterStyle.NOTEBOOK) listOf(
                                        PosterDataOption("日期", showMealDate) { showMealDate = !showMealDate },
                                        PosterDataOption("餐次", showNotebookMeals) { showNotebookMeals = !showNotebookMeals }
                                    ) else listOf(
                                        PosterDataOption("日期餐次", showMealDate) { showMealDate = !showMealDate }
                                    )) + listOf(
                                        PosterDataOption("热量", showKcal) { showKcal = !showKcal },
                                        PosterDataOption("克数", showGrams) { showGrams = !showGrams },
                                        PosterDataOption("花费", showPrice) { showPrice = !showPrice }
                                    ),
                                    customTitle = customTitle,
                                    onTitleChange = { customTitle = it },
                                    caption = caption,
                                    onCaptionChange = { caption = it },
                                    foodNotes = foodNotes,
                                    onMoveFood = { id, delta ->
                                        val currentIds = orderedRecords.map { it.id }
                                        foodOrder = moveShareFood(currentIds, id, delta)
                                    },
                                    onEditFood = { id, newName, newNote ->
                                        var next = editShareFood(foodEdits, id, "name", newName)
                                        next = editShareFood(next, id, "note", newNote)
                                        foodEdits = next
                                    },
                                    onRestore = if (foodEdits != "{}" || foodOrder.isNotEmpty() || customTitle.isNotBlank() || caption.isNotBlank()) {
                                        {
                                            foodEdits = "{}"
                                            foodOrder = emptyList()
                                            customTitle = ""
                                            caption = ""
                                        }
                                    } else null
                                )

                                PosterEditorTool.LAYOUT -> PosterLayoutControls(
                                    arrangement = arrangement,
                                    names = nameStyle,
                                    decorations = decorations,
                                    arcAbove = arcAbove,
                                    arcCurve = arcCurve,
                                    onArrangement = { arrangement = it },
                                    onNameStyle = { nameStyle = it },
                                    onDecorations = { decorations = it },
                                    onArcAbove = { arcAbove = it },
                                    onArcCurve = { arcCurve = it }
                                )

                                null -> Unit
                            }
                        }
                    }

                    // 三项编辑切换栏：换模板 | 换内容 | 换排版
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PosterEditorTool.entries.forEach { tool ->
                            val active = activeTool == tool
                            val bg by animateColorAsState(
                                if (active) colors.primary else colors.surface,
                                label = "editorTabBg"
                            )
                            val ink = if (active) colors.onPrimary else colors.onSurface
                            Row(
                                Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(bg)
                                    .border(
                                        width = if (active) 0.dp else 0.8.dp,
                                        color = if (active) Color.Transparent else colors.outlineVariant.copy(alpha = 0.5f),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable(enabled = !busy, role = androidx.compose.ui.semantics.Role.Button) {
                                        activeTool = if (active) null else tool
                                    }
                                    .semantics { selected = active }
                                    .padding(horizontal = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(tool.icon, null, Modifier.size(16.dp), tint = ink)
                                Text(
                                    tool.label,
                                    fontSize = 13.sp,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                    color = ink,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                EaseSecondaryButton(
                    accent = accentOf(style),
                    onClick = {
                        capture { bmp ->
                            val ok = withContext(Dispatchers.IO) {
                                DietPosterRenderer.saveToGallery(ctx, bmp, date)
                            }
                            if (ok) EaseToast.showSuccess("已保存到相册")
                            else EaseToast.showError("保存失败 · 请检查存储权限")
                        }
                    },
                    modifier = Modifier.weight(1f),
                    enabled = !busy && records.isNotEmpty()
                ) {
                    Icon(EaseIcons.Download, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("保存到相册")
                }
                EasePrimaryButton(
                    onClick = {
                        capture { bmp ->
                            val file = withContext(Dispatchers.IO) {
                                PosterShare.writeToCache(ctx, bmp, "Ease饮食海报")
                            }
                            if (file == null || !PosterShare.shareCached(ctx, file)) EaseToast.showError("分享失败 · 请重试")
                        }
                    },
                    modifier = Modifier.weight(1f),
                    enabled = !busy && records.isNotEmpty()
                ) {
                    Icon(EaseIcons.Share, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("系统分享")
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun PosterThumb(
    style: PosterStyle,
    selected: Boolean,
    date: String,
    records: List<FoodRecordEntity>,
    showMealDate: Boolean,
    showNotebookMeals: Boolean,
    showKcal: Boolean,
    showGrams: Boolean,
    showPrice: Boolean,
    nameStyle: PosterLayout.NameStyle,
    arrangement: Int,
    decorations: Boolean,
    arcAbove: Boolean,
    arcCurve: Float,
    calorieGoal: Float?,
    onClick: () -> Unit
) {
    val density = LocalDensity.current
    val accent = accentOf(style)
    val shape = RoundedCornerShape(10.dp)

    val stroke by animateColorAsState(
        targetValue = if (selected) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
        label = "thumbStroke"
    )
    val strokeW by animateDpAsState(
        targetValue = if (selected) 2.dp else 1.dp,
        label = "thumbStrokeW"
    )
    val labelColor by animateColorAsState(
        targetValue = if (selected) accent else MaterialTheme.colorScheme.onSurface,
        label = "thumbLabel"
    )

    Column(
        Modifier
            .width(THUMB_W)
            .selectable(selected, role = androidx.compose.ui.semantics.Role.RadioButton, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .width(THUMB_W)
                .height(THUMB_H)
                .clip(shape)
                .border(BorderStroke(strokeW, stroke), shape)
                .clearAndSetSemantics {}
        ) {
            val k = THUMB_W / PW
            CompositionLocalProvider(
                LocalDensity provides Density(density.density * k, density.fontScale)
            ) {
                Box(Modifier.wrapContentSize(Alignment.TopStart, unbounded = true).width(PW)) {
                    DietPosterContent(
                        date = date, records = records,
                        style = style,
                        showMealDate = showMealDate, showNotebookMeals = showNotebookMeals, showKcal = showKcal,
                        showGrams = showGrams, showPrice = showPrice,
                        nameStyle = nameStyle, arrangement = arrangement, decorations = decorations,
                        arcAbove = arcAbove, arcCurve = arcCurve, calorieGoal = calorieGoal
                    )
                }
            }
            if (selected) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(accent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(EaseIcons.Check, null, Modifier.size(11.dp), tint = Color.White)
                }
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            style.label,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            styleSubtitleOf(style),
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun DietPosterContent(
    date: String,
    records: List<FoodRecordEntity>,
    style: PosterStyle,
    showMealDate: Boolean,
    showNotebookMeals: Boolean,
    showKcal: Boolean,
    showGrams: Boolean,
    showPrice: Boolean,
    customTitle: String = "",
    caption: String = "",
    foodNotes: Map<Long, String> = emptyMap(),
    nameStyle: PosterLayout.NameStyle = PosterLayout.NameStyle.PLAIN,
    arrangement: Int = 0,
    decorations: Boolean = true,
    arcAbove: Boolean = true,
    arcCurve: Float = .55f,
    calorieGoal: Float? = null
) {
    val resolvedLayout = if (arrangement == 0) 2 else arrangement
    if (style == PosterStyle.NOTEBOOK) {
        NotebookFoodPoster(date, records, showMealDate, showNotebookMeals, showKcal, showGrams, showPrice, calorieGoal,
            customTitle, caption, foodNotes, nameStyle, arcAbove, arcCurve, resolvedLayout, decorations)
        return
    }
    if (style in listOf(PosterStyle.JOURNAL, PosterStyle.CREAM)) {
        ReferenceFoodPoster(date, records, style, showMealDate, showKcal, showGrams, showPrice,
            customTitle, caption, nameStyle, arcAbove, arcCurve, resolvedLayout, decorations, foodNotes)
        return
    }
    StyledFoodPoster(date, records, style, showMealDate, showKcal, showGrams, showPrice,
        customTitle, caption, nameStyle, arcAbove, arcCurve, resolvedLayout, decorations, foodNotes)
}

@Composable
internal fun DishSlot(rec: FoodRecordEntity, width: Dp, height: Dp, ringColor: Color?) {
    Box(Modifier.size(width, height), contentAlignment = Alignment.Center) {
        Box(Modifier.drawBehind {
            if (ringColor != null && size.minDimension > 0f) drawHandDrawnRing(ringColor)
        }) {
            FoodSticker(path = rec.imagePath, seed = rec.id, maxWidth = width, maxHeight = height,
                tallMaxHeight = height, foodName = rec.foodName)
        }
    }
}

private fun DrawScope.drawHandDrawnRing(color: Color) {
    val stroke = 1.1.dp.toPx()
    val inset = stroke
    val w = size.width - inset * 2f
    val h = size.height - inset * 2f
    if (w <= 0f || h <= 0f) return
    val dash = 5.dp.toPx()
    val gap = 4.dp.toPx()

    drawOval(
        color = color,
        topLeft = Offset(inset, inset),
        size = Size(w, h),
        style = Stroke(
            width = stroke,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, gap), 0f)
        )
    )
    rotate(degrees = 1.5f) {
        drawOval(
            color = color.copy(alpha = color.alpha * 0.55f),
            topLeft = Offset(inset + stroke * 0.9f, inset + stroke * 1.1f),
            size = Size(w - stroke * 1.8f, h - stroke * 2.2f),
            style = Stroke(
                width = stroke * 0.75f,
                pathEffect = PathEffect.dashPathEffect(
                    floatArrayOf(dash * 1.18f, gap * 0.82f), dash * 0.6f
                )
            )
        )
    }
}
