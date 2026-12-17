package com.healthdiary.app.ui.notify

import android.app.Dialog
import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.Window
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentDialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.data.BootSnapshot
import com.healthdiary.app.data.ExpenseCurrency
import com.healthdiary.app.data.entity.CategoryIcons
import com.healthdiary.app.data.entity.defaultExpenseCategories
import com.healthdiary.app.data.entity.expenseCategoryPreset
import com.healthdiary.app.data.payments.PaymentLedger
import com.healthdiary.app.data.payments.PaymentPagePreview
import com.healthdiary.app.data.payments.PaymentSource
import java.time.LocalDateTime
import com.healthdiary.app.ui.components.EaseIcon
import com.healthdiary.app.ui.components.EaseText
import com.healthdiary.app.ui.expenses.ExpenseCashVisual
import com.healthdiary.app.ui.expenses.artRes
import com.healthdiary.app.ui.expenses.cashBreakdown
import com.healthdiary.app.ui.expenses.expenseCategoryIcon
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.ui.theme.AppTheme
import com.healthdiary.app.ui.theme.HealthDiaryTheme
import com.healthdiary.app.ui.theme.LocalEaseTokens
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

internal class PaymentPagePopup(
    private val context: Context,
    val sourceWindow: Int,
    private val preview: PaymentPagePreview,
    private val scope: CoroutineScope,
    private val ledger: PaymentLedger,
    private val onClose: () -> Unit
) {
    private var dialog: Dialog? = null

    fun show() {
        val appearance = BootSnapshot.read(context)
        val theme = AppTheme.fromId(appearance.themeId)
        val dark = appearance.dark(context)
        val density = context.resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()

        val alert = ComponentDialog(context)
        alert.requestWindowFeature(Window.FEATURE_NO_TITLE)
        alert.setContentView(
            ComposeView(context).apply {
                setContent {
                    HealthDiaryTheme(theme, dark) {
                        PaymentQuickConfirmCard(
                            preview = preview,
                            dark = dark,
                            onDismiss = { close() },
                            onSave = { selected, category, noteText, date, editedTime, isIncome, editedCents, onResult ->
                                alert.setCancelable(false)
                                scope.launch {
                                    try {
                                        ledger.savePage(
                                            preview = preview,
                                            selected = selected,
                                            category = category,
                                            note = noteText.trim(),
                                            date = date,
                                            editedTime = editedTime,
                                            isIncome = isIncome,
                                            editedCents = editedCents
                                        )
                                        currentCoroutineContext().ensureActive()
                                        if (alert.isShowing) {
                                            onResult(null)
                                        } else {
                                            Toast.makeText(
                                                context,
                                                when {
                                                    selected != null -> "账单补好啦"
                                                    isIncome -> "收入记好啦"
                                                    else -> "支出记好啦"
                                                },
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        alert.setCancelable(true)
                                        onResult((e as? IllegalStateException)?.message ?: "保存失败，请重试")
                                    }
                                }
                            },
                            onEnterNonBlockingConfirm = {
                                runCatching {
                                    alert.window?.apply {
                                        clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                                        setDimAmount(0f)
                                        addFlags(
                                            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                                                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                                        )
                                    }
                                }
                            },
                            onSuccessFinish = { close() }
                        )
                    }
                }
            }
        )
        dialog = alert
        alert.setCanceledOnTouchOutside(true)
        alert.setOnDismissListener {
            dialog = null
            onClose()
        }
        // 停靠在屏幕上半部分，呈现清爽果味磨砂账单确认卡，支持上滑轻甩关闭
        alert.window?.apply {
            setType(WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY)
            setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
            clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setDimAmount(0f)
            setGravity(Gravity.TOP or Gravity.CENTER_HORIZONTAL)
            attributes = attributes.apply {
                y = dp(46)
                windowAnimations = android.R.style.Animation_Dialog
            }
            @Suppress("DEPRECATION")
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        alert.show()
        alert.window?.setLayout(
            minOf(context.resources.displayMetrics.widthPixels - dp(20), dp(408)),
            WindowManager.LayoutParams.WRAP_CONTENT
        )
    }

    fun close() {
        dialog?.dismiss()
    }
}

private val PopupTimeFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss", java.util.Locale.ROOT)

/**
 * 屏幕上半部分磨砂账单确认悬浮卡：
 * - 清晰呈现「确认保存这笔支出吗？」+ 居中大号金额 + 4 行清爽账单明细（分类 / 来源 / 时间 / 备注）
 *   + 实时纸币硬币分解花束与迷你图例 + 底部「修改 / 确认保存」双圆角胶囊按钮；
 * - 点击「修改」（或点分类/备注/金额行）平滑展开内联编辑区，随时微调分类、备注、金额或收支类型；
 * - 点击「确认保存」立刻透传触摸，顶部弹出灵动「记好了」成功胶囊，绝不卡屏挡操作。
 */
@Composable
internal fun PaymentQuickConfirmCard(
    preview: PaymentPagePreview,
    dark: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        selected: com.healthdiary.app.data.payments.PaymentPageMatch?,
        category: String?,
        note: String,
        date: LocalDate,
        editedTime: LocalTime?,
        isIncome: Boolean,
        editedCents: Long?,
        onResult: (String?) -> Unit
    ) -> Unit,
    onEnterNonBlockingConfirm: () -> Unit,
    onSuccessFinish: () -> Unit
) {
    val tokens = LocalEaseTokens.current
    val overlay = tokens.overlay
    val colors = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()

    val page = preview.page
    val selected = preview.suggested
    val original = selected?.entry

    var isIncome by remember { mutableStateOf(original?.isIncomeBool ?: page.isIncome) }
    var currentCents by remember { mutableLongStateOf(page.cents) }
    var editingTime by remember { mutableStateOf(false) }
    var editExpanded by remember { mutableStateOf(page.cents <= 0L) }
    var editingAmount by remember { mutableStateOf(page.cents <= 0L) }
    var amountInput by remember {
        val text = if (page.cents > 0L) formatMoneyPlain(page.cents) else ""
        mutableStateOf(TextFieldValue(text, TextRange(text.length)))
    }
    val initialTime = remember(preview) {
        val instant = page.paidAt ?: original?.createdAt ?: preview.triggeredAt
        val local = Instant.ofEpochMilli(instant).atZone(ZoneId.systemDefault()).toLocalDateTime().withNano(0)
        if (page.paidAt == null && original != null) LocalDate.parse(original.date).atTime(local.toLocalTime()) else local
    }
    var parts by remember(preview) { mutableStateOf(initialTime.format(PopupTimeFmt).split('/', ' ', ':')) }
    var timeBeforeEdit by remember(preview) { mutableStateOf(parts) }
    val chosen = remember(parts) {
        runCatching {
            require(parts.first().length == 4)
            val v = parts.map { it.toInt() }
            require(v[0] in 1000..9999)
            LocalDateTime.of(v[0], v[1], v[2], v[3], v[4], v[5])
        }.getOrNull()
    }
    val timeLabel = chosen?.format(PopupTimeFmt) ?: "请检查日期和时间"
    fun finishTime() {
        if (chosen == null) return
        focusManager.clearFocus()
        keyboard?.hide()
        editingTime = false
    }

    val originalCategory = original?.category
    var category by remember { mutableStateOf(preview.categoryFor(selected, isIncome)) }

    val initialNote = remember { preview.noteFor(selected) }
    val noteNeedsInput = remember(initialNote) {
        PaymentSource.entries.any { it.noteTag == initialNote }
    }
    var noteValue by remember {
        mutableStateOf(TextFieldValue(initialNote, TextRange(if (noteNeedsInput) 0 else initialNote.length)))
    }
    var saving by remember { mutableStateOf(false) }
    var savedConfirmed by remember { mutableStateOf(false) }
    var pillVisible by remember { mutableStateOf(false) }
    var errorMessage by remember {
        mutableStateOf(
            if (preview.ambiguous) "已有同金额记录，请展开详情页后再识别。" else null
        )
    }

    // 卡片从顶部轻盈弹入 + 上滑轻甩关闭
    val entranceProgress = remember { Animatable(0f) }
    val dragDismissY = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entranceProgress.animateTo(1f, spring(dampingRatio = 0.74f, stiffness = 460f))
    }

    // 保存成功：立刻清除触摸拦截并透传底层；先用 90ms 干脆淡出确认卡，再在同一固定高度容器里弹出成功胶囊，
    // 保证成功提示出现期间窗口尺寸 100% 恒定、绝不上下跳位。
    val cardDismissAlpha = remember { Animatable(1f) }
    val pillProgress = remember { Animatable(0f) }
    val checkStroke = remember { Animatable(0f) }
    val pillSpark = remember { Animatable(0f) }
    val cashBounce = remember { Animatable(0f) }
    val cardSheen = remember { Animatable(0f) }
    val pillExit = remember { Animatable(0f) }
    LaunchedEffect(savedConfirmed) {
        if (savedConfirmed) {
            focusManager.clearFocus()
            keyboard?.hide()
            onEnterNonBlockingConfirm()
            val h = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.LONG_PRESS
            }
            view.performHapticFeedback(h)
            cardDismissAlpha.animateTo(0f, tween(90, easing = FastOutSlowInEasing))
            pillVisible = true
            launch { pillProgress.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = 440f)) }
            launch {
                delay(40)
                cashBounce.animateTo(1f, spring(dampingRatio = 0.52f, stiffness = 340f))
            }
            launch {
                delay(90)
                checkStroke.animateTo(1f, tween(240, easing = LinearOutSlowInEasing))
            }
            launch {
                delay(65)
                pillSpark.animateTo(1f, tween(560, easing = LinearOutSlowInEasing))
            }
            launch {
                delay(150)
                cardSheen.animateTo(1f, tween(420, easing = LinearOutSlowInEasing))
            }
            delay(1060)
            pillExit.animateTo(1f, tween(190, easing = FastOutSlowInEasing))
            onSuccessFinish()
        }
    }

    val amountFocus = remember { FocusRequester() }
    LaunchedEffect(editingAmount) {
        if (editingAmount) runCatching { amountFocus.requestFocus() }
    }

    // 淡雅低饱和的高级质感色板：清透、轻盈、毫不刺眼
    val expenseRed = if (dark) Color(0xFFFF8C82) else Color(0xFFD45B53)
    val incomeGreen = if (dark) Color(0xFF6DD9A6) else Color(0xFF2E9A6E)
    val amountColor by animateColorAsState(
        targetValue = if (isIncome) incomeGreen else expenseRed,
        animationSpec = tween(180),
        label = "confirmAmountColor"
    )
    val confirmBlue = colors.primary
    val cardBrush = remember(dark) {
        if (dark) {
            Brush.verticalGradient(listOf(Color(0xF21F2532), Color(0xEC181D27)))
        } else {
            Brush.verticalGradient(listOf(Color(0xF6FFFFFF), Color(0xEEF5F8FD)))
        }
    }
    val cardRimBrush = remember(dark) {
        if (dark) {
            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.20f), Color.White.copy(alpha = 0.06f)))
        } else {
            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.96f), Color(0xFFDCE5F4).copy(alpha = 0.72f)))
        }
    }
    val softDivider = if (dark) Color.White.copy(alpha = 0.08f) else Color(0xFFE6ECF6)
    val secondaryBtnBg = if (dark) Color.White.copy(alpha = 0.065f) else Color(0xFF243047).copy(alpha = 0.042f)
    val secondaryBtnBorder = if (dark) Color.White.copy(alpha = 0.11f) else Color(0xFFDFE6F2)
    val primaryPillBrush = remember(dark) {
        if (dark) {
            Brush.verticalGradient(listOf(Color(0xFF2C3E66), Color(0xFF233254)))
        } else {
            Brush.verticalGradient(listOf(Color(0xFFEEF3FF), Color(0xFFE1EBFF)))
        }
    }
    val primaryPillBorder = if (dark) Color(0xFF6186D4).copy(alpha = 0.55f) else Color(0xFFC5D8FE)
    val primaryPillInk = if (dark) Color(0xFFAEC8FF) else Color(0xFF3A65E6)

    val categories = remember(isIncome, category, preview) {
        val flag = if (isIncome) 1 else 0
        val savedCats = if (isIncome) preview.incomeCategories else preview.categories
        (savedCats +
            defaultExpenseCategories().filter { it.isIncome == flag }.map { it.name } +
            listOfNotNull(category) +
            listOfNotNull(originalCategory.takeIf { original?.isIncomeBool == isIncome }))
            .filterNot { it == "待补充" }
            .distinct()
    }

    val sourceLabel = remember(page) {
        page.platform ?: when (page.source) {
            PaymentSource.ALIPAY.code -> "支付宝"
            PaymentSource.WECHAT.code -> "微信支付"
            PaymentSource.BANK_SMS.code -> "银行卡"
            "douyin" -> "抖音支付"
            else -> "快捷识别"
        }
    }

    val quickNotes = remember(category, isIncome) {
        quickNoteSuggestionsFor(category, isIncome).take(3)
    }

    val candidatePool = remember(page, currentCents) {
        (listOf(page.cents) + page.candidateCents).filter { it > 0L }.distinct().take(3)
    }

    fun applyCents(nextCents: Long) {
        val clamped = nextCents.coerceIn(0L, 9_999_999_999L)
        currentCents = clamped
        val text = if (clamped > 0L) formatMoneyPlain(clamped) else ""
        amountInput = TextFieldValue(text, TextRange(text.length))
        errorMessage = null
    }

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        // 1. 顶部磨砂账单确认悬浮卡（成功胶囊出现前彻底卸载，杜绝窗口高度二次变化导致胶囊移位）
        if (!pillVisible) {
            val cardShape = RoundedCornerShape(28.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val p = entranceProgress.value
                        val dragFade = (1f - (-dragDismissY.value / 240f)).coerceIn(0.35f, 1f)
                        alpha = p.coerceIn(0f, 1f) * dragFade * cardDismissAlpha.value
                        val s = 0.94f + 0.06f * p
                        scaleX = s
                        scaleY = s
                        translationY = -(1f - p) * 28.dp.toPx() + dragDismissY.value
                    }
                    .pointerInput(saving, savedConfirmed, editExpanded, editingTime) {
                        if (editExpanded || editingTime) return@pointerInput
                        detectVerticalDragGestures(
                            onDragEnd = {
                                if (!saving && !savedConfirmed && dragDismissY.value < -80f) {
                                    onDismiss()
                                } else {
                                    scope.launch {
                                        dragDismissY.animateTo(0f, spring(dampingRatio = 0.70f, stiffness = 480f))
                                    }
                                }
                            },
                            onDragCancel = {
                                scope.launch {
                                    dragDismissY.animateTo(0f, spring(dampingRatio = 0.70f, stiffness = 480f))
                                }
                            },
                            onVerticalDrag = { _, dragAmount ->
                                if (!saving && !savedConfirmed) {
                                    val next = (dragDismissY.value + dragAmount).coerceAtMost(0f)
                                    scope.launch { dragDismissY.snapTo(next) }
                                }
                            }
                        )
                    }
                    .shadow(
                        elevation = if (dark) 14.dp else 18.dp,
                        shape = cardShape,
                        clip = false,
                        ambientColor = if (dark) Color.Black.copy(alpha = 0.34f) else Color(0xFF3E568A).copy(alpha = 0.09f),
                        spotColor = if (dark) Color.Black.copy(alpha = 0.44f) else Color(0xFF3E568A).copy(alpha = 0.14f)
                    )
                    .clip(cardShape)
                    .background(cardBrush)
                    .border(1.dp, cardRimBrush, cardShape)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (editExpanded || editingTime) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                        .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(11.dp)
                ) {
                    // Row 1: 轻盈素雅的确认标题与币种标签合并成两行和谐头部（无右上角叉号）
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        EaseText(
                            text = when {
                                selected != null -> "确认补全这笔账单吗？"
                                isIncome -> "确认保存这笔收入吗？"
                                else -> "确认保存这笔支出吗？"
                            },
                            style = TextStyle(
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurface.copy(alpha = 0.88f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            EaseText(
                                text = "轻记账",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = colors.onSurfaceVariant.copy(alpha = 0.72f)
                            )
                            EaseText(
                                text = if (isIncome) "收入 · CNY 人民币" else "支出 · CNY 人民币",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant.copy(alpha = 0.68f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(enabled = selected == null && !saving && !savedConfirmed && !preview.ambiguous) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        isIncome = !isIncome
                                        category = preview.categoryFor(selected, isIncome)
                                    }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                    }

                    // Row 3: 居中大号红/绿金额（点一下原地编辑）
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                enabled = !saving && !savedConfirmed && !preview.ambiguous
                            ) {
                                editingAmount = true
                                val text = if (currentCents > 0L) formatMoneyPlain(currentCents) else ""
                                amountInput = TextFieldValue(text, TextRange(text.length))
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (editingAmount) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                EaseText(
                                    text = if (isIncome) "+¥ " else "¥ ",
                                    style = TextStyle(
                                        fontSize = 26.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = amountColor
                                    )
                                )
                                BasicTextField(
                                    value = amountInput,
                                    onValueChange = { next ->
                                        val filtered = sanitizeDecimalInput(next.text)
                                        if (filtered != null) {
                                            amountInput = next.copy(text = filtered)
                                            currentCents = parseMoneyInputToCents(filtered) ?: 0L
                                            errorMessage = null
                                        }
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Decimal,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(onDone = {
                                        editingAmount = false
                                        focusManager.clearFocus()
                                        keyboard?.hide()
                                    }),
                                    textStyle = TextStyle(
                                        fontSize = 32.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = amountColor,
                                        fontFeatureSettings = "tnum",
                                        textAlign = TextAlign.Start
                                    ),
                                    cursorBrush = SolidColor(confirmBlue),
                                    modifier = Modifier
                                        .widthIn(min = 96.dp, max = 210.dp)
                                        .focusRequester(amountFocus),
                                    decorationBox = { inner ->
                                        if (amountInput.text.isEmpty()) {
                                            EaseText(
                                                text = "0.00",
                                                style = TextStyle(
                                                    fontSize = 32.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = amountColor.copy(alpha = 0.30f),
                                                    fontFeatureSettings = "tnum"
                                                )
                                            )
                                        }
                                        inner()
                                    }
                                )
                            }
                        } else {
                            EaseText(
                                text = (if (isIncome) "+¥ " else "¥ ") + formatMoneyPlain(currentCents),
                                style = TextStyle(
                                    fontSize = 30.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = (-0.5).sp,
                                    color = amountColor,
                                    fontFeatureSettings = "tnum"
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Box(Modifier.fillMaxWidth().height(0.6.dp).background(softDivider))

                    // Row 4: 清爽四行账单明细（左淡灰标签、右柔和清晰值）
                    if (!preview.ambiguous) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            ReceiptDetailRow(
                                label = "分类",
                                value = category ?: "未分类",
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    editExpanded = chosen == null || !editExpanded
                                }
                            )
                            ReceiptDetailRow(
                                label = "来源",
                                value = sourceLabel
                            )
                            ReceiptDetailRow(
                                label = "时间",
                                value = if (editingTime || preview.ambiguous) timeLabel else "$timeLabel  ›",
                                onClick = if (preview.ambiguous) null else ({
                                    editingAmount = false
                                    if (editingTime) finishTime() else {
                                        timeBeforeEdit = parts
                                        editingTime = true
                                    }
                                    keyboard?.hide()
                                    focusManager.clearFocus()
                                })
                            )
                            if (editingTime && !preview.ambiguous) {
                                PaymentTimeFields(parts, chosen == null, ::finishTime) { index, value ->
                                    parts = parts.toMutableList().apply { set(index, value) }
                                }
                            }
                            ReceiptDetailRow(
                                label = "备注",
                                value = noteValue.text.ifBlank { "选填，点修改补充" },
                                mutedValue = noteValue.text.isBlank(),
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    editExpanded = true
                                }
                            )
                        }
                    }

                    // 可折叠内联修改区（无生硬嵌套灰框，以极细分隔线轻盈融入整张素瓷卡！）
                    AnimatedVisibility(
                        visible = editExpanded && !preview.ambiguous,
                        enter = expandVertically(tween(200, easing = FastOutSlowInEasing)) + fadeIn(tween(160)),
                        exit = shrinkVertically(tween(160, easing = FastOutSlowInEasing)) + fadeOut(tween(110))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            Box(Modifier.fillMaxWidth().height(0.6.dp).background(softDivider))
                            // 候选金额快切 + 收支切换
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (selected == null) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(amountColor.copy(alpha = if (dark) 0.20f else 0.12f))
                                            .clickable(enabled = !saving) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                isIncome = !isIncome
                                                category = preview.categoryFor(selected, isIncome)
                                            }
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        EaseText(
                                            text = if (isIncome) "收入 ⇄" else "支出 ⇄",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = amountColor
                                        )
                                    }
                                }
                                if (candidatePool.size > 1) {
                                    candidatePool.forEach { cand ->
                                        val picked = cand == currentCents
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(if (picked) confirmBlue.copy(alpha = 0.14f) else overlay.fill)
                                                .clickable(enabled = !saving) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    applyCents(cand)
                                                    editingAmount = false
                                                }
                                                .padding(horizontal = 9.dp, vertical = 4.dp)
                                        ) {
                                            EaseText(
                                                "¥${formatMoneyPlain(cand)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (picked) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (picked) confirmBlue else colors.onSurface
                                            )
                                        }
                                    }
                                }
                            }

                            // 分类泡泡横滑选择（四周留足 4dp 内边距，确保选中描边 100% 完整不被裁切）
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
                            ) {
                                items(categories, key = { it }) { name ->
                                    val checked = name == category
                                    val preset = remember(name, isIncome) { expenseCategoryPreset(name, isIncome) }
                                    val catTint = remember(preset, confirmBlue) { preset?.color?.let { Color(it) } ?: confirmBlue }
                                    val catIcon = remember(preset) { expenseCategoryIcon(preset?.icon ?: CategoryIcons.PAYMENTS) }
                                    BouncyQuickCategory(
                                        name = name,
                                        icon = catIcon,
                                        tint = catTint,
                                        checked = checked,
                                        dark = dark,
                                        idleFill = overlay.fill,
                                        enabled = !saving && !savedConfirmed
                                    ) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        category = if (checked) null else name
                                    }
                                }
                            }

                            // 备注输入框 + 快捷词（浅雾微描边，与整卡统一淡雅质感）
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(secondaryBtnBg)
                                    .border(0.7.dp, secondaryBtnBorder, RoundedCornerShape(13.dp))
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                EaseIcon(
                                    glyph = EaseIcons.EditNote,
                                    contentDescription = null,
                                    tint = colors.onSurfaceVariant.copy(alpha = 0.62f),
                                    modifier = Modifier.size(16.dp)
                                )
                                BasicTextField(
                                    value = noteValue,
                                    onValueChange = { if (!saving && !savedConfirmed) noteValue = it },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = {
                                        focusManager.clearFocus()
                                        keyboard?.hide()
                                    }),
                                    textStyle = TextStyle(fontSize = 13.5.sp, color = colors.onSurface),
                                    cursorBrush = SolidColor(confirmBlue),
                                    modifier = Modifier.weight(1f),
                                    decorationBox = { inner ->
                                        if (noteValue.text.isEmpty()) {
                                            EaseText(
                                                text = "输入备注（选填）",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.onSurfaceVariant.copy(alpha = 0.50f)
                                            )
                                        }
                                        inner()
                                    }
                                )
                                if (noteValue.text.isEmpty() || noteNeedsInput) {
                                    quickNotes.take(2).forEach { tag ->
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(colors.onSurface.copy(alpha = if (dark) 0.10f else 0.06f))
                                                .clickable(enabled = !saving && !savedConfirmed) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    noteValue = TextFieldValue(tag, TextRange(tag.length))
                                                }
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        ) {
                                            EaseText(tag, fontSize = 11.sp, color = colors.onSurfaceVariant)
                                        }
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(colors.onSurfaceVariant.copy(alpha = 0.16f))
                                            .clickable { noteValue = TextFieldValue("") },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        EaseText("×", fontSize = 11.sp, color = colors.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }

                    // Row 5: 卡片内实时可交互纸币硬币花束 + 迷你真钞图例（可点击扇开、左右摇摆、翻硬币！）
                    if (!editingTime && !editExpanded && !preview.ambiguous && currentCents > 0L) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ExpenseCashVisual(
                                amount = formatMoneyPlain(currentCents),
                                modifier = Modifier.fillMaxWidth(),
                                compact = true,
                                height = 108.dp,
                                currency = ExpenseCurrency.CNY,
                                showChips = true,
                                interactive = true
                            )
                            EaseText(
                                text = "保存后立即同步到收支账本",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 11.sp,
                                color = colors.onSurfaceVariant.copy(alpha = 0.72f)
                            )
                        }
                    }

                    errorMessage?.let { msg ->
                        EaseText(text = msg, style = MaterialTheme.typography.labelSmall, color = colors.error)
                    }

                    // Row 6: 淡雅冰蓝磨砂双胶囊按钮（左：浅雾修改 | 右：淡冰蓝微描边确认保存）
                    if (!preview.ambiguous) {
                        val canSubmit = !saving && !savedConfirmed && currentCents > 0L && chosen != null
                        val submitInteraction = remember { MutableInteractionSource() }
                        val submitPressed by submitInteraction.collectIsPressedAsState()
                        val submitScale by animateFloatAsState(
                            targetValue = if (submitPressed && canSubmit) 0.96f else 1f,
                            animationSpec = spring(dampingRatio = 0.52f, stiffness = 620f),
                            label = "quickSubmitScale"
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // 左钮：浅雾描边「修改 / 完成」
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                                    .clip(CircleShape)
                                    .background(secondaryBtnBg)
                                    .border(0.75.dp, secondaryBtnBorder, CircleShape)
                                    .clickable(enabled = !saving && !savedConfirmed) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        if (editingTime) {
                                            parts = timeBeforeEdit
                                            editingTime = false
                                            focusManager.clearFocus()
                                            keyboard?.hide()
                                        } else editExpanded = !editExpanded
                                        if (!editExpanded) {
                                            editingAmount = false
                                            focusManager.clearFocus()
                                            keyboard?.hide()
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                EaseText(
                                    text = if (editingTime) "取消时间修改" else if (editExpanded) "完成" else "修改",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.onSurface.copy(alpha = 0.76f)
                                )
                            }

                            // 右钮：淡冰蓝高质感「确认保存」（清透不刺眼，比实心重蓝更高级柔和）
                            Box(
                                modifier = Modifier
                                    .weight(1.35f)
                                    .height(46.dp)
                                    .graphicsLayer {
                                        scaleX = submitScale
                                        scaleY = submitScale
                                        alpha = if (canSubmit) 1f else 0.45f
                                    }
                                    .clip(CircleShape)
                                    .background(primaryPillBrush)
                                    .border(0.9.dp, primaryPillBorder, CircleShape)
                                    .clickable(
                                        interactionSource = submitInteraction,
                                        indication = null,
                                        enabled = canSubmit
                                    ) {
                                        saving = true
                                        errorMessage = null
                                        val edited = if (currentCents != page.cents || page.cents <= 0L) currentCents else null
                                        val timestamp = requireNotNull(chosen)
                                        val editedTime = timestamp.toLocalTime().takeIf { timestamp != initialTime }
                                        onSave(selected, category, noteValue.text, timestamp.toLocalDate(), editedTime, isIncome, edited) { err ->
                                            if (err != null) {
                                                saving = false
                                                errorMessage = err
                                            } else {
                                                savedConfirmed = true
                                            }
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                EaseText(
                                    text = if (saving && !savedConfirmed) "保存中…" else "确认保存",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = primaryPillInk
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. 顶部清透蓝白趣味「飞钞落袋 + 彩屑绽放」记账成功提示（100% 透传触摸不挡底层 App）
        if (pillVisible) {
            val enter = pillProgress.value
            val exit = pillExit.value
            val sp = pillSpark.value
            val cb = cashBounce.value
            val sh = cardSheen.value
            val heroDenom = remember(currentCents) {
                if (currentCents <= 0L) null
                else cashBreakdown(formatMoneyPlain(currentCents), ExpenseCurrency.CNY).firstOrNull()?.denomination
            }
            val celebrateSurface = if (dark) Color(0xF71E2430) else Color(0xFCFFFFFF)
            val celebrateAccent = if (isIncome) incomeGreen else confirmBlue
            val headlineText = when {
                selected != null -> "¥${formatMoneyPlain(currentCents)} 补全好啦"
                isIncome -> "+¥${formatMoneyPlain(currentCents)} 收入记好啦"
                else -> "¥${formatMoneyPlain(currentCents)} 记好啦"
            }
            val subText = buildString {
                category?.takeIf { it.isNotBlank() }?.let {
                    append(it)
                    append(" · ")
                }
                append("已记到账本")
            }

            // 固定高度容器承载彩屑画布与成功胶囊：避免彩屑延迟出现/消失时把父 Box 撑高又塌回导致胶囊上下跳位
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp),
                contentAlignment = Alignment.Center
            ) {
                // 12 枚多彩立体小彩纸/金币火花向外轻快绽放（始终占位、按进度绘制，绝不改布局尺寸）
                val confettiPalette = remember {
                    listOf(
                        Color(0xFFF6B93B),
                        Color(0xFF4B74F5),
                        Color(0xFF2CB685),
                        Color(0xFFF06F50),
                        Color(0xFF8B6EF3),
                        Color(0xFF38A5F0)
                    )
                }
                Canvas(Modifier.size(width = 300.dp, height = 104.dp)) {
                    if (sp !in 0.01f..0.99f) return@Canvas
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.50f
                    for (i in 0 until 12) {
                        val angle = -PI * 0.92 + (PI * 1.84) * i / 11.0
                        val reach = 42.dp.toPx() + (50.dp.toPx() + (i % 3) * 12.dp.toPx()) * sp
                        val px = cx + cos(angle).toFloat() * reach * 1.12f
                        val py = cy + sin(angle).toFloat() * reach * 0.52f + (sp * sp) * 12.dp.toPx()
                        val fade = (1f - sp * sp).coerceIn(0f, 1f) * 0.92f
                        val col = confettiPalette[i % confettiPalette.size].copy(alpha = fade)
                        when (i % 3) {
                            0 -> drawCircle(col, radius = (3.4f - 1.2f * sp).dp.toPx(), center = Offset(px, py))
                            1 -> rotate(degrees = sp * 160f + i * 35f, pivot = Offset(px, py)) {
                                drawRoundRect(
                                    color = col,
                                    topLeft = Offset(px - 4.dp.toPx(), py - 1.8.dp.toPx()),
                                    size = Size(8.dp.toPx(), 3.6.dp.toPx()),
                                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                                )
                            }
                            else -> drawCircle(
                                color = col,
                                radius = (4.0f - 1.2f * sp).dp.toPx(),
                                center = Offset(px, py),
                                style = Stroke(width = 1.4.dp.toPx())
                            )
                        }
                    }
                }

                // 亮白蓝调灵动祝贺胶囊卡（左：翻滚弹落真钞/硬币 + 勾标 | 右：金额入账两行轻快文案）
                Row(
                    modifier = Modifier
                        .graphicsLayer {
                            val combinedAlpha = (enter * 1.5f).coerceIn(0f, 1f) * (1f - exit).coerceIn(0f, 1f)
                            alpha = combinedAlpha
                            val s = 0.88f + 0.12f * enter - 0.05f * exit
                            scaleX = s
                            scaleY = s
                            translationY = -(1f - enter) * 12.dp.toPx() - exit * 14.dp.toPx()
                        }
                        .shadow(
                            elevation = 16.dp,
                            shape = RoundedCornerShape(24.dp),
                            clip = false,
                            ambientColor = celebrateAccent.copy(alpha = 0.16f),
                            spotColor = celebrateAccent.copy(alpha = 0.24f)
                        )
                        .clip(RoundedCornerShape(24.dp))
                        .background(celebrateSurface)
                        .border(1.dp, celebrateAccent.copy(alpha = if (dark) 0.34f else 0.22f), RoundedCornerShape(24.dp))
                        .drawWithContent {
                            drawContent()
                            if (sh in 0.01f..0.99f) {
                                val band = size.width * 0.38f
                                val startX = -band + (size.width + band * 2f) * sh
                                val glint = (1f - abs(sh * 2f - 1f)).coerceIn(0f, 1f) * (if (dark) 0.14f else 0.38f)
                                drawRect(
                                    brush = Brush.linearGradient(
                                        colors = listOf(Color.Transparent, Color.White.copy(alpha = glint), Color.Transparent),
                                        start = Offset(startX, 0f),
                                        end = Offset(startX + band, size.height)
                                    )
                                )
                            }
                        }
                        .padding(start = 12.dp, end = 18.dp, top = 11.dp, bottom = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 趣味真钞/硬币翻滚弹落小徽章 + 右下角自绘对勾
                    Box(
                        modifier = Modifier.size(44.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(celebrateAccent.copy(alpha = if (dark) 0.20f else 0.10f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (heroDenom != null) {
                                val isCoin = heroDenom.coin
                                Image(
                                    painter = painterResource(heroDenom.artRes),
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .size(
                                            width = if (isCoin) 26.dp else 34.dp,
                                            height = if (isCoin) 26.dp else 20.dp
                                        )
                                        .graphicsLayer {
                                            val arc = sin((1f - cb.coerceIn(0f, 1f)) * PI).toFloat()
                                            translationY = -(1f - cb) * 14.dp.toPx() - arc * 5.dp.toPx()
                                            rotationZ = if (isCoin) (1f - cb) * -220f else -8f + (1f - cb) * 28f
                                            val sc = 0.72f + 0.28f * cb.coerceIn(0f, 1.15f)
                                            scaleX = sc
                                            scaleY = sc
                                        }
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(19.dp)
                                .clip(CircleShape)
                                .background(celebrateAccent)
                                .border(1.5.dp, celebrateSurface, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            AnimatedCheckMark(checkStroke.value, Color.White, Modifier.size(10.dp))
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        EaseText(
                            text = headlineText,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (isIncome) incomeGreen else colors.onSurface,
                            maxLines = 1
                        )
                        EaseText(
                            text = subText,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PaymentTimeFields(parts: List<String>, invalid: Boolean, onDone: () -> Unit, onChange: (Int, String) -> Unit) {
    val labels = listOf("年", "月", "日", "时", "分", "秒")
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        parts.forEachIndexed { index, part ->
            val limit = if (index == 0) 4 else 2
            var field by remember { mutableStateOf(TextFieldValue(part)) }
            var focused by remember { mutableStateOf(false) }
            Column(Modifier.weight(if (index == 0) 1.55f else 1f), horizontalAlignment = Alignment.CenterHorizontally) {
                EaseText(labels[index], style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                BasicTextField(
                    value = field,
                    onValueChange = { next ->
                        if (next.text.length <= limit && next.text.all { it in '0'..'9' }) {
                            field = next
                            onChange(index, next.text)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                        .semantics { contentDescription = labels[index] + "输入框" }
                        .onFocusChanged {
                            focused = it.isFocused
                            if (focused) field = field.copy(selection = TextRange(0, field.text.length))
                        }
                        .background(colors.primary.copy(alpha = if (focused) .15f else .06f), RoundedCornerShape(9.dp))
                        .padding(vertical = 10.dp),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface, textAlign = TextAlign.Center),
                    cursorBrush = SolidColor(colors.primary),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number,
                        imeAction = if (index == 5) ImeAction.Done else ImeAction.Next),
                    keyboardActions = KeyboardActions(onDone = { onDone() })
                )
            }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        androidx.compose.material3.TextButton(onClick = onDone, enabled = !invalid) {
            EaseText("完成时间编辑")
        }
    }
    if (invalid) EaseText("请检查日期和时间", color = colors.error, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun ReceiptDetailRow(
    label: String,
    value: String,
    mutedValue: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onClick)
                        .padding(vertical = 2.dp)
                } else Modifier.padding(vertical = 1.dp)
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        EaseText(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant.copy(alpha = 0.68f)
        )
        EaseText(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (mutedValue) FontWeight.Normal else FontWeight.Medium,
            color = if (mutedValue) colors.onSurfaceVariant.copy(alpha = 0.48f) else colors.onSurface.copy(alpha = 0.86f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 16.dp)
        )
    }
}

@Composable
private fun AnimatedCheckMark(progress: Float, color: Color, modifier: Modifier = Modifier) {
    val fullPath = remember { Path() }
    val segmentPath = remember { Path() }
    val measure = remember { PathMeasure() }
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        fullPath.reset()
        fullPath.moveTo(w * 0.16f, h * 0.52f)
        fullPath.lineTo(w * 0.42f, h * 0.78f)
        fullPath.lineTo(w * 0.86f, h * 0.26f)
        measure.setPath(fullPath, false)
        segmentPath.reset()
        measure.getSegment(0f, measure.length * progress.coerceIn(0f, 1f), segmentPath, true)
        drawPath(
            path = segmentPath,
            color = color,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
private fun BouncyQuickCategory(
    name: String,
    icon: com.healthdiary.app.ui.icons.EaseGlyph,
    tint: Color,
    checked: Boolean,
    dark: Boolean,
    idleFill: Color,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.52f, stiffness = 560f),
        label = "quickCatScale"
    )
    val bg by animateColorAsState(
        targetValue = if (checked) tint.copy(alpha = if (dark) 0.24f else 0.14f) else idleFill,
        animationSpec = tween(140),
        label = "quickCatBg"
    )
    val border by animateColorAsState(
        targetValue = if (checked) tint.copy(alpha = 0.70f) else Color.Transparent,
        animationSpec = tween(140),
        label = "quickCatBorder"
    )
    Row(
        modifier = Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .background(bg)
            .border(if (checked) 1.2.dp else 0.dp, border, CircleShape)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick)
            .padding(start = 8.dp, end = 11.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = if (checked) 0.24f else if (dark) 0.18f else 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            EaseIcon(glyph = icon, contentDescription = null, tint = tint, modifier = Modifier.size(11.5.dp))
        }
        EaseText(
            text = name,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Medium,
            color = if (checked) (if (dark) Color.White else tint) else colors.onSurface
        )
    }
}

private fun quickNoteSuggestionsFor(category: String?, isIncome: Boolean): List<String> = if (isIncome) {
    when (category) {
        "工资" -> listOf("月薪", "绩效", "补贴")
        "奖金" -> listOf("奖金", "分红", "激励")
        "红包" -> listOf("红包", "转账")
        else -> listOf("收款", "退款", "转账")
    }
} else {
    when (category) {
        "正餐" -> listOf("午饭", "晚饭", "外卖")
        "饮品" -> listOf("咖啡", "奶茶", "饮料")
        "零食" -> listOf("水果", "夜宵", "零食")
        "交通" -> listOf("地铁", "打车", "加油")
        "购物" -> listOf("网购", "超市", "快递")
        "日用" -> listOf("日用品", "洗护")
        "娱乐" -> listOf("电影", "聚餐")
        else -> listOf("午饭", "奶茶", "打车")
    }
}

private fun formatMoneyPlain(cents: Long): String =
    BigDecimal.valueOf(cents.coerceAtLeast(0L), 2).toPlainString()

private fun sanitizeDecimalInput(raw: String): String? {
    if (raw.isEmpty()) return ""
    val cleaned = raw.replace('，', '.').replace(',', '.')
    if (!Regex("^\\d{0,8}(?:\\.\\d{0,2})?$").matches(cleaned)) return null
    return cleaned
}

private fun parseMoneyInputToCents(text: String): Long? = runCatching {
    if (text.isBlank() || text == ".") return null
    BigDecimal(text).setScale(2, RoundingMode.HALF_UP)
        .movePointRight(2).longValueExact().takeIf { it in 1..9_999_999_999L }
}.getOrNull()
