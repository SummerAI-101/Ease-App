@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
package com.healthdiary.app.ui.expenses

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import com.healthdiary.app.ui.components.EaseLazyRow as LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.data.*
import com.healthdiary.app.data.entity.*
import com.healthdiary.app.data.payments.PaymentSource
import com.healthdiary.app.data.payments.paymentEditorNote
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.EaseGlassDropdownMenu
import com.healthdiary.app.ui.components.EaseIcon as Icon
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.easeFieldColors
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.ui.theme.InputFieldShape
import com.healthdiary.app.ui.theme.LocalDarkTheme
import com.healthdiary.app.util.DateUtils
import java.math.BigDecimal
import java.math.RoundingMode
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.first

internal fun expenseDraftDate(selectedCalendarDate: String?, today: String = DateUtils.today()) =
    selectedCalendarDate ?: today

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, FlowPreview::class)
@Composable
internal fun ExpenseEditDialog(
    title: String, start: String, end: String, initial: ExpenseEntryEntity?,
    categories: List<ExpenseCategoryEntity>,
    onCreateCategory: (Boolean) -> Unit,
    onEditCategory: (ExpenseCategoryEntity) -> Unit,
    onConfirm: (Double, String, String, String, Boolean, ExpenseCurrency, (Boolean) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    initialCurrency: ExpenseCurrency = ExpenseCurrency.CNY,
    onCurrencyChange: (ExpenseCurrency) -> Unit = {},
    exchangeRate: ExpenseExchangeRate? = LocalExpenseExchangeRate.current,
    exchangeRateState: ExchangeRateState = ExchangeRateState(exchangeRate),
    onRefreshExchangeRate: () -> Unit = {},
    initialRecordCurrency: ExpenseCurrency = ExpenseCurrency.CNY,
    onRecordCurrencyChange: (ExpenseCurrency) -> Unit = {},
    initialDate: String = DateUtils.today(),
    initialIncome: Boolean = false,
    detailsOnly: Boolean = false
) {
    var displayCurrency by rememberSaveable(initial?.uid, initial?.id) { mutableStateOf(initialCurrency) }
    var recordCurrency by rememberSaveable(initial?.uid, initial?.id) {
        mutableStateOf(initial?.let { ExpenseCurrency.fromCode(it.currency) } ?: initialRecordCurrency)
    }
    var amount by rememberSaveable(initial?.uid, initial?.id) {
        mutableStateOf(initial?.amount?.let {
            BigDecimal.valueOf(it).setScale(recordCurrency.decimals, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
        } ?: "")
    }
    var income by rememberSaveable(initial?.uid, initial?.id) { mutableStateOf(initial?.isIncomeBool ?: initialIncome) }
    var date by rememberSaveable(initial?.uid, initial?.id) { mutableStateOf(initial?.date ?: initialDate) }
    val autoFillNote = initial?.let { PaymentSource.fromUid(it.uid)?.isUnfilledNote(it.note) } == true
    var note by rememberSaveable(initial?.uid, initial?.id, stateSaver = TextFieldValue.Saver) {
        val text = initial?.let { paymentEditorNote(it.uid, it.note) }.orEmpty()
        mutableStateOf(TextFieldValue(text, TextRange(if (autoFillNote) 0 else text.length)))
    }
    var saving by remember(initial?.uid, initial?.id) { mutableStateOf(false) }
    var saveFailed by remember(initial?.uid, initial?.id) { mutableStateOf(false) }
    var noteExpanded by rememberSaveable(initial?.uid, initial?.id) { mutableStateOf(autoFillNote) }
    var currencyMenu by remember { mutableStateOf(false) }
    var displayMenu by remember { mutableStateOf(false) }
    var rateDetails by remember { mutableStateOf(false) }
    var pendingDisplay by remember { mutableStateOf(false) }
    val available = remember(categories, income) {
        val type = if (income) 1 else 0
        (categories + defaultExpenseCategories()).filter { it.isIncome == type }
            .distinctBy { it.name }.associateBy { it.name }
    }
    val originalCategory = initial?.category?.takeIf {
        it.isNotBlank() && !(autoFillNote && it == "待补充") && initial.isIncomeBool == income
    }
    val names = (available.keys + listOfNotNull(originalCategory)).toList()
    var category by rememberSaveable(initial?.uid, initial?.id, income) {
        mutableStateOf(originalCategory ?: if (initial?.isIncomeBool == income) "其他" else names.first())
    }
    val selectedCategory = category.takeIf { it in names } ?: names.first()
    LaunchedEffect(exchangeRate) {
        if (pendingDisplay && (displayCurrency == ExpenseCurrency.CNY || exchangeRate?.canConvert(ExpenseCurrency.CNY, displayCurrency) == true)) {
            pendingDisplay = false
            onCurrencyChange(displayCurrency)
        }
    }
    val value = if (detailsOnly) initial?.amount else amount.toDoubleOrNull()
    val valid = value != null && value.isFinite() && (detailsOnly || value > 0 ||
        (value == 0.0 && initial?.amount == 0.0))
    val preview = value?.let { runCatching { convertExpenseAmount(it, recordCurrency, displayCurrency, exchangeRate) }.getOrNull() }
    val haptic = LocalHapticFeedback.current
    fun save() {
        if (!valid || saving) return
        saving = true
        saveFailed = false
        onConfirm(value!!, date, selectedCategory, note.text.trim(), income, recordCurrency) { ok ->
            saving = false
            saveFailed = !ok
            if (ok) onDismiss()
        }
    }
    if (detailsOnly) {
        ExpenseDetailsSheet(note, { note = it }, ::save, onDismiss, saving, saveFailed, autoFillNote) {
            Text(
                "分类",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            ExpenseCategoryStrip(
                names = names, available = available, selected = selectedCategory,
                income = income, recordUid = initial?.uid, enabled = !saving,
                onSelect = { category = it },
                onCreate = { onCreateCategory(income) }, onEdit = onEditCategory,
                horizontalPadding = 0.dp
            )
        }
        return
    }
    if (rateDetails) ExchangeRateDetailsDialog(exchangeRateState, onRefreshExchangeRate, { rateDetails = false })
    AppBottomSheet(
        onDismiss = { if (!saving) onDismiss() },
        dismissOnBackPress = !saving && !noteExpanded,
        dismissOnClickOutside = !saving && !noteExpanded
    ) {
        val focus = LocalFocusManager.current
        val keyboard = LocalSoftwareKeyboardController.current
        val noteFocus = remember { FocusRequester() }
        val keyboardVisible by rememberUpdatedState(WindowInsets.isImeVisible)
        val colors = MaterialTheme.colorScheme
        val dark = LocalDarkTheme.current
        val incomeTint = if (dark) Color(0xFF5ED39B) else Color(0xFF1D8F5B)
        val accent by animateColorAsState(
            targetValue = if (income) incomeTint else colors.primary,
            animationSpec = tween(180),
            label = "editorAccent"
        )
        val softSurface = colors.onSurface.copy(alpha = if (dark) 0.08f else 0.048f)

        fun finishNote() {
            focus.clearFocus()
            keyboard?.hide()
            if (!keyboardVisible) noteExpanded = false
        }
        if (noteExpanded) {
            androidx.activity.compose.BackHandler { finishNote() }
            LaunchedEffect(Unit) {
                noteFocus.requestFocus()
                delay(120)
                keyboard?.show()
                // Keep the keypad out until the IME has finished closing.
                snapshotFlow { keyboardVisible }.debounce(200)
                    .dropWhile { !it }.drop(1).first { !it }
                focus.clearFocus()
                noteExpanded = false
            }
        }
        com.healthdiary.app.ui.theme.WallpaperOverlay {
            val screenHeightDp = LocalConfiguration.current.screenHeightDp.dp
            val density = LocalDensity.current
            val imeBottomDp = with(density) { WindowInsets.ime.getBottom(this).toDp() }
            val keypadBlockHeight = 226.dp
            val bridgeSpacerDp by animateDpAsState(
                targetValue = if (noteExpanded) (keypadBlockHeight - imeBottomDp).coerceAtLeast(0.dp) else 0.dp,
                animationSpec = tween(160),
                label = "noteImeBridge"
            )
            val cashStageHeight = when {
                noteExpanded -> 88.dp
                screenHeightDp < 700.dp -> if (preview == null) 96.dp else 128.dp
                else -> if (preview == null) 110.dp else 156.dp
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                // 1. 精炼顶栏：标题 + 收支切换胶囊（无右上角叉号，下滑或点外部关闭）
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, top = 2.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface
                    )
                    Spacer(Modifier.weight(1f))
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(softSurface)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        listOf(false to "支出", true to "收入").forEach { (isInc, label) ->
                            val selected = income == isInc
                            val pillBg by animateColorAsState(
                                targetValue = when {
                                    selected && isInc -> incomeTint
                                    selected -> colors.primary
                                    else -> Color.Transparent
                                },
                                animationSpec = tween(160),
                                label = "editorDirPill"
                            )
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(pillBg)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        enabled = !saving
                                    ) {
                                        if (income != isInc) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            income = isInc
                                        }
                                    }
                                    .padding(horizontal = 13.dp, vertical = 5.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (selected) colors.onPrimary else colors.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (saveFailed) {
                    Text(
                        "保存失败，输入已保留",
                        Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.error
                    )
                }

                // 2. 视觉舞台：纸币/硬币扇面与大号金额紧密相邻，所见即所得
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ExpenseCashVisual(
                        amount = preview?.toString().orEmpty(),
                        currency = displayCurrency,
                        height = cashStageHeight,
                        editor = true
                    )

                    Spacer(Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            if (income) "+${recordCurrency.symbol}" else recordCurrency.symbol,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (amount.isEmpty()) colors.onSurfaceVariant.copy(alpha = 0.55f) else accent,
                            modifier = Modifier.padding(bottom = 5.dp, end = 5.dp)
                        )
                        Text(
                            amount.ifEmpty { recordCurrency.format(0.0) },
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontSize = if (amount.length > 10) 28.sp else 38.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.5).sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = colors.onSurface.copy(alpha = if (amount.isEmpty()) 0.22f else 1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 280.dp)
                        )
                    }

                    if (recordCurrency != displayCurrency) {
                        Text(
                            if (preview == null && value != null) "折合${displayCurrency.label}：等待汇率" else
                                "折合${displayCurrency.label} ${displayCurrency.symbol}${displayCurrency.format(preview ?: 0.0)}",
                            Modifier.fillMaxWidth().padding(top = 2.dp),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant
                        )
                    }

                    // 轻量币种切换行（收拢为柔和胶囊，不抢主视觉）
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(softSurface)
                                    .clickable(enabled = !saving) { currencyMenu = true }
                                    .padding(horizontal = 10.dp, vertical = 4.5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "记录 ${recordCurrency.label} ${recordCurrency.symbol} ▾",
                                    fontSize = 11.sp,
                                    color = colors.onSurfaceVariant
                                )
                            }
                            EaseGlassDropdownMenu(currencyMenu, { currencyMenu = false }) {
                                ExpenseCurrency.entries.forEach { option ->
                                    CurrencyOption(option, recordCurrency == option) {
                                        if (option.decimals == 0) {
                                            amount.toBigDecimalOrNull()?.let {
                                                amount = it.setScale(0, RoundingMode.HALF_UP).toPlainString()
                                            }
                                        }
                                        recordCurrency = option
                                        currencyMenu = false
                                        onRecordCurrencyChange(option)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Box {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(softSurface)
                                    .semantics { contentDescription = "切换显示币种" }
                                    .clickable(enabled = !saving) { displayMenu = true }
                                    .padding(horizontal = 10.dp, vertical = 4.5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "显示 ${displayCurrency.label} ${displayCurrency.symbol} ▾",
                                    fontSize = 11.sp,
                                    color = colors.onSurfaceVariant
                                )
                            }
                            EaseGlassDropdownMenu(displayMenu, { displayMenu = false }) {
                                ExpenseCurrency.entries.forEach { option ->
                                    CurrencyOption(option, displayCurrency == option) {
                                        displayMenu = false
                                        displayCurrency = option
                                        if (option == ExpenseCurrency.CNY || exchangeRate?.canConvert(ExpenseCurrency.CNY, option) == true)
                                            onCurrencyChange(option)
                                        else {
                                            pendingDisplay = true
                                            onRefreshExchangeRate()
                                        }
                                    }
                                }
                                TextButton(onClick = { displayMenu = false; rateDetails = true }) {
                                    Text("汇率详情", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }

                // 3. 分类横向条
                ExpenseCategoryStrip(
                    names = names,
                    available = available,
                    selected = selectedCategory,
                    income = income,
                    recordUid = initial?.uid,
                    enabled = !saving,
                    onSelect = { category = it },
                    onCreate = { onCreateCategory(income) },
                    onEdit = onEditCategory,
                    horizontalPadding = 18.dp
                )

                // 4. 日期与备注紧凑行
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1.15f)
                                .height(38.dp)
                                .clip(CircleShape)
                                .background(softSurface)
                                .padding(horizontal = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { date = DateUtils.addDays(date, -1) },
                                enabled = date > start && !saving,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(EaseIcons.KeyboardArrowLeft, "前一天", Modifier.size(17.dp))
                            }
                            Text(
                                DateUtils.display(date),
                                Modifier
                                    .weight(1f)
                                    .semantics { contentDescription = "记账日期 $date" },
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.onSurface,
                                maxLines = 1
                            )
                            IconButton(
                                onClick = { date = DateUtils.addDays(date, 1) },
                                enabled = date < end && !saving,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(EaseIcons.KeyboardArrowRight, "后一天", Modifier.size(17.dp))
                            }
                        }

                        Row(
                            modifier = Modifier
                                .weight(0.85f)
                                .height(38.dp)
                                .clip(CircleShape)
                                .background(if (noteExpanded) accent.copy(alpha = 0.12f) else softSurface)
                                .clickable(enabled = !saving) {
                                    if (noteExpanded) finishNote() else noteExpanded = true
                                }
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                EaseIcons.EditNote,
                                null,
                                Modifier.size(15.dp),
                                tint = if (noteExpanded || note.text.isNotBlank()) accent else colors.onSurfaceVariant
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                note.text.ifBlank { "写备注" },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (noteExpanded || note.text.isNotBlank()) colors.onSurface else colors.onSurfaceVariant
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = noteExpanded,
                        enter = expandVertically(tween(150)) + fadeIn(tween(140)),
                        exit = shrinkVertically(tween(120)) + fadeOut(tween(100))
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ExpenseNoteField(
                                note = note,
                                onNoteChange = { note = it },
                                onDone = ::finishNote,
                                enabled = !saving,
                                modifier = Modifier.focusRequester(noteFocus)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(0.85f)
                                        .height(44.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(softSurface)
                                        .clickable(enabled = !saving) { finishNote() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "返回键盘",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1.45f)
                                        .height(44.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (valid && !saving) accent else accent.copy(alpha = 0.30f))
                                        .clickable(enabled = valid && !saving) { save() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "保存",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.onPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                if (noteExpanded && bridgeSpacerDp > 0.dp) {
                    Spacer(Modifier.height(bridgeSpacerDp))
                }

                // 5. 拇指友好 4 列记账键盘：数字区在左，退格/清空与加高「保存」键就在右下拇指热区
                if (!noteExpanded) {
                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.32f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        val keyHeight = 48.dp
                        val keyGap = 7.dp

                        // 左 3 列数字区
                        Column(
                            modifier = Modifier.weight(3f),
                            verticalArrangement = Arrangement.spacedBy(keyGap)
                        ) {
                            listOf(
                                listOf("1", "2", "3"),
                                listOf("4", "5", "6"),
                                listOf("7", "8", "9"),
                                listOf(".", "0", "00")
                            ).forEach { keys ->
                                Row(horizontalArrangement = Arrangement.spacedBy(keyGap)) {
                                    keys.forEach { key ->
                                        val enabledKey = !saving && (key != "." || recordCurrency.decimals > 0)
                                        KeypadButton(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(keyHeight)
                                                .semantics {
                                                    contentDescription = when (key) {
                                                        "." -> "小数点"
                                                        "00" -> "双零"
                                                        else -> key
                                                    }
                                                },
                                            containerColor = softSurface,
                                            enabled = enabledKey,
                                            onClick = {
                                                amount = if (key == "00") {
                                                    val once = expenseAmountInput(amount, "0", recordCurrency.decimals)
                                                    expenseAmountInput(once, "0", recordCurrency.decimals)
                                                } else {
                                                    expenseAmountInput(amount, key, recordCurrency.decimals)
                                                }
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                        ) {
                                            Text(
                                                key,
                                                style = if (key == "00") MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.Medium,
                                                color = colors.onSurface.copy(alpha = if (enabledKey) 1f else 0.28f)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 右侧功能列：退格 + 清空 + 占两行高度的「保存」主按钮
                        Column(
                            modifier = Modifier.weight(1.16f),
                            verticalArrangement = Arrangement.spacedBy(keyGap)
                        ) {
                            // 退格（长按清空）
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(keyHeight)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(softSurface)
                                    .semantics {
                                        contentDescription = "删除一位，长按清空"
                                        role = Role.Button
                                    }
                                    .combinedClickable(
                                        enabled = !saving,
                                        onClick = {
                                            amount = expenseAmountInput(amount, "delete", recordCurrency.decimals)
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        },
                                        onLongClick = {
                                            amount = ""
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "⌫",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = colors.onSurface.copy(alpha = if (amount.isNotEmpty()) 0.88f else 0.36f)
                                )
                            }

                            // 清空
                            KeypadButton(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(keyHeight),
                                containerColor = softSurface,
                                enabled = !saving && amount.isNotEmpty(),
                                onClick = {
                                    amount = ""
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            ) {
                                Text(
                                    "清空",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.onSurfaceVariant.copy(alpha = if (amount.isNotEmpty()) 0.90f else 0.35f)
                                )
                            }

                            // 加高保存主按钮（跨两行高度，自然落在拇指位置）
                            val saveInteraction = remember { MutableInteractionSource() }
                            val savePressed by saveInteraction.collectIsPressedAsState()
                            val saveScale by animateFloatAsState(
                                targetValue = if (savePressed && valid && !saving) 0.95f else 1f,
                                animationSpec = spring(dampingRatio = 0.58f, stiffness = 620f),
                                label = "editorSaveScale"
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(keyHeight * 2 + keyGap)
                                    .graphicsLayer {
                                        scaleX = saveScale
                                        scaleY = saveScale
                                    }
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (valid && !saving) accent else accent.copy(alpha = 0.28f))
                                    .semantics { role = Role.Button }
                                    .clickable(
                                        interactionSource = saveInteraction,
                                        indication = null,
                                        enabled = valid && !saving
                                    ) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        save()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "保存",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.onPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KeypadButton(
    modifier: Modifier,
    containerColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    content: @Composable BoxScope.() -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 650f),
        label = "keypadScale"
    )
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(14.dp))
            .background(if (pressed && enabled) containerColor.copy(alpha = (containerColor.alpha * 1.8f).coerceAtMost(0.22f)) else containerColor)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center,
        content = content
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExpenseDetailsSheet(
    note: TextFieldValue,
    onNoteChange: (TextFieldValue) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
    saving: Boolean,
    saveFailed: Boolean,
    autoFillNote: Boolean,
    categories: @Composable ColumnScope.() -> Unit
) {
    AppBottomSheet(
        onDismiss = onDismiss,
        scrollable = true,
        dismissOnBackPress = !saving,
        dismissOnClickOutside = !saving
    ) {
        val colors = MaterialTheme.colorScheme
        val focus = LocalFocusManager.current
        val keyboard = LocalSoftwareKeyboardController.current
        val noteFocus = remember { FocusRequester() }
        LaunchedEffect(autoFillNote) {
            if (autoFillNote) {
                noteFocus.requestFocus()
                delay(120)
                keyboard?.show()
            }
        }
        Column(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(EaseIcons.EditNote, null, Modifier.size(20.dp), tint = colors.primary)
                Text("备注与分类", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            ExpenseNoteField(note, onNoteChange, {
                focus.clearFocus()
                keyboard?.hide()
            }, enabled = !saving, modifier = Modifier.focusRequester(noteFocus))
            categories()
            if (saveFailed) Text("保存失败 输入已保留", style = MaterialTheme.typography.labelMedium, color = colors.error)
            Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(onClick = onDismiss, enabled = !saving) { Text("取消") }
                FilledTonalButton(
                    onClick = onSave,
                    modifier = Modifier.weight(1f),
                    enabled = !saving,
                    shape = InputFieldShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = colors.primary.copy(alpha = .10f),
                        contentColor = colors.primary
                    )
                ) { Text("保存") }
            }
        }
    }
}

@Composable
private fun ExpenseNoteField(
    note: TextFieldValue,
    onNoteChange: (TextFieldValue) -> Unit,
    onDone: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = note,
        onValueChange = onNoteChange,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().onPreviewKeyEvent { event ->
            if (event.key != Key.Enter && event.key != Key.NumPadEnter) return@onPreviewKeyEvent false
            if (event.type == KeyEventType.KeyUp) onDone()
            true
        },
        label = { Text("备注") },
        placeholder = { Text("例如：午饭、车费、超市购物") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        colors = easeFieldColors(),
        shape = InputFieldShape
    )
}

@Composable
private fun ExpenseCategoryStrip(
    names: List<String>,
    available: Map<String, ExpenseCategoryEntity>,
    selected: String,
    income: Boolean,
    recordUid: String?,
    enabled: Boolean,
    onSelect: (String) -> Unit,
    onCreate: () -> Unit,
    onEdit: (ExpenseCategoryEntity) -> Unit,
    horizontalPadding: Dp = 24.dp
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = horizontalPadding)) {
        key(income, recordUid) {
            val listState = rememberLazyListState()
            LazyRow(
                modifier = Modifier.fillMaxWidth().pointerInput(Unit) {
                    // The horizontal list gets first use of each drag. Keep vertical
                    // movement that starts on its chips from dragging the sheet.
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val drag = awaitVerticalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                        if (drag != null) verticalDrag(drag.id) { it.consume() }
                    }
                },
                state = listState,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically,
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(names, key = { it }) { name ->
                    val entry = available[name]
                    val preset = expenseCategoryPreset(name, income)
                    val tint = Color(entry?.color ?: preset?.color ?: 0xFFB0BEC5)
                    val isSelected = name == selected
                    Row(
                        Modifier
                            .height(38.dp)
                            .clip(CircleShape)
                            .background(tint.copy(alpha = if (isSelected) .20f else .08f))
                            .then(if (isSelected) Modifier.border(1.dp, tint.copy(alpha = .62f), CircleShape) else Modifier)
                            .semantics { this.selected = isSelected }
                            .combinedClickable(
                                enabled = enabled,
                                onClick = { onSelect(name) },
                                onLongClick = entry?.takeUnless { it.isDefault }?.let { { onEdit(it) } }
                            )
                            .padding(start = 10.dp, end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            expenseCategoryIcon(entry?.icon ?: preset?.icon ?: CategoryIcons.PAYMENTS),
                            null,
                            Modifier.size(16.dp),
                            tint = tint
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                item {
                    val colors = MaterialTheme.colorScheme
                    // 与其他分类保持完全相同的 38dp 高度、内边距与平行基线（避免 Surface 强制 48dp 最小点击高度导致错位）
                    Row(
                        Modifier
                            .height(38.dp)
                            .clip(CircleShape)
                            .background(colors.primary.copy(alpha = .08f))
                            .clickable(enabled = enabled, role = Role.Button, onClick = onCreate)
                            .padding(start = 10.dp, end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(EaseIcons.Add, null, Modifier.size(16.dp), tint = colors.primary)
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "新增分类",
                            maxLines = 1,
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.primary
                        )
                    }
                }
            }
        }
    }
}
