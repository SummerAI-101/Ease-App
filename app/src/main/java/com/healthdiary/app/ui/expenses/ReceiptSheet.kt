package com.healthdiary.app.ui.expenses

import com.healthdiary.app.ui.components.EaseActivityDots
import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.DesignSegments
import androidx.compose.material3.Switch
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.CompositionLocalProvider
import com.healthdiary.app.data.ExpenseCurrency
import com.healthdiary.app.data.ExpenseExchangeRate
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.SheetGap
import com.healthdiary.app.ui.components.rememberMotionEnabled
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.PosterShare
import com.healthdiary.app.util.planReceiptRender
import com.healthdiary.app.util.saveReceiptToGallery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.healthdiary.app.ui.components.EaseSecondaryButton
import com.healthdiary.app.ui.components.EasePrimaryButton

private const val ReceiptPrintMs = 1080

/**
 * 「导出小票」面板。
 *
 * ## 预览和导出是同一份 ReceiptCard
 *
 * [RenderHost] 只录制小票纸面。打印机和出纸动效在预览层绘制。
 *
 * ## 为什么强制 LocalDensity
 *
 * 录制出来的像素尺寸 = 布局尺寸(dp) × density。把 density 定死，就同时得到两件事：
 * ①「2 倍分辨率」有了确定的含义（360dp × 2 = 720px 宽）；
 * ② 换一台密度不同的手机，导出的图**尺寸完全一样**。
 *
 * 选定类型和时间段内没有记录时，保存和分享按钮均不可用。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptSheet(
    container: AppContainer,
    onDismiss: () -> Unit,
    /**
     * 导出结束、面板已经收起来之后回调，交给页面弹提示。
     *
     * 第二个参数是**这次是不是失败**——成功与失败在这里混着走同一个回调
     * （导出失败 / 保存失败 / 分享失败 / 已保存到相册），
     * 由产生消息的一方直接标出来，不要靠调用方去猜文案里有没有「失败」两个字。
     */
    onFinished: (String, Boolean) -> Unit,
    currency: ExpenseCurrency = ExpenseCurrency.CNY,
    exchangeRate: ExpenseExchangeRate? = null,
    initialKind: ReceiptKind = ReceiptKind.EXPENSE,
    initialMonth: String? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var open by remember { mutableStateOf(true) }

    // 自己触发的收尾：先把弹层滑下去再从组合里摘掉，直接 open=false 会「啪」地消失
    val closeThen: (String, Boolean) -> Unit = { msg, isError ->
        scope.launch {
            runCatching { sheetState.hide() }
            open = false
            onFinished(msg, isError)
        }
    }

    var kind by rememberSaveable { mutableStateOf(initialKind) }
    var range by rememberSaveable { mutableStateOf(if (initialMonth != null) ReceiptRange.MONTH else ReceiptRange.DAY) }
    var layout by rememberSaveable { mutableStateOf(ReceiptLayout.CLASSIC) }
    var anchor by rememberSaveable { mutableStateOf(initialMonth ?: DateUtils.today()) }
    // **默认展开**：周/月小票的正文就是逐条明细，汇总行只是分组标题
    var expanded by rememberSaveable { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }

    // 量文字行数用。**用当前真实密度量 dp 宽度**：小票渲染时会把密度强制成 2f，
    // 但字号是 sp、跟着密度一起放大，所以「宽度(dp) ÷ 字号」与密度无关，
    // 这里量出来的行数和 2 倍密度下渲染出来的一致（否则估算会先于密度、循环依赖）
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val counter = remember(measurer, density) {
        LineCounter { text, widthDp ->
            measurer.measure(
                text = text,
                style = ReceiptBodyStyle,
                constraints = Constraints(maxWidth = (widthDp * density.density).toInt().coerceAtLeast(1))
            ).lineCount
        }
    }

    // Isolate each request so export cannot pick up the previous paper while switching.
    var loadError by remember(kind, range, anchor, currency, exchangeRate) { mutableStateOf<String?>(null) }
    val data by key(kind, range, anchor, currency, exchangeRate) {
        produceState<ReceiptData?>(initialValue = null) {
            try {
                value = withContext(Dispatchers.IO) {
                    buildReceipt(range, anchor, container.repository, currency, exchangeRate, kind)
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                loadError = error.message ?: "小票加载失败，请重试"
            }
        }
    }
    val plan = remember(data, expanded, counter, layout) {
        data?.let { planReceiptRender(it, expanded, counter, layout) }
    }

    val d = data
    val motionEnabled = rememberMotionEnabled()
    val printProgress = remember(kind, range, anchor, currency, d?.filenameTag, motionEnabled) {
        Animatable(if (motionEnabled) 0f else 1f)
    }
    val paperReady = d != null && plan != null
    val printed by remember(printProgress) { derivedStateOf { printProgress.value >= 1f } }
    val canExport = paperReady && printed && !d.isEmpty && !busy
    LaunchedEffect(printProgress, paperReady) {
        if (paperReady && motionEnabled) {
            printProgress.animateTo(1f, tween(ReceiptPrintMs, delayMillis = 100, easing = FastOutSlowInEasing))
        }
    }

    fun shareReceipt(layer: GraphicsLayer) {
        val receipt = d ?: return
        if (!canExport || busy) return
        busy = true
        scope.launch {
            val bitmap = runCatching { layer.toImageBitmap().asAndroidBitmap() }.getOrNull()
            if (bitmap == null) {
                closeThen("导出失败 · 请重试", true)
                return@launch
            }
            val file = try {
                withContext(Dispatchers.IO) {
                    PosterShare.writeToCache(context, bitmap, "Ease_小票_${layout.fileTag(receipt)}")
                }
            } finally {
                bitmap.recycle()
            }
            val shared = file != null && PosterShare.shareCached(context, file)
            closeThen(if (shared) "" else "分享失败 · 请重试", !shared)
        }
    }

    if (!open) return

    AppBottomSheet(onDismiss = onDismiss, sheetState = sheetState) {
        // Record and display in the same window. Hold the layer through paper and template changes.
        val layer = rememberGraphicsLayer()
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("导出小票 · ${currency.label}", modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                DesignSegments(
                    labels = ReceiptKind.entries.map { it.label },
                    selected = kind.ordinal,
                    onSelect = { kind = ReceiptKind.entries[it] },
                    modifier = Modifier.weight(.86f),
                    enabled = !busy
                )
            }
            SheetGap(12.dp)

            // ---- 日 / 周 / 月 / 年 ----
            DesignSegments(
                labels = ReceiptRange.entries.map { it.label },
                selected = range.ordinal,
                onSelect = { index ->
                    range = ReceiptRange.entries[index]
                    anchor = DateUtils.today()
                },
                enabled = !busy
            )
            SheetGap(10.dp)

            // ---- 左右翻范围 ----
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { anchor = range.shift(anchor, next = false) }, enabled = !busy) {
                    Icon(EaseIcons.KeyboardArrowLeft, "上一个${range.label}")
                }
                AnimatedContent(
                    targetState = d?.title ?: "",
                    transitionSpec = {
                        val dir = if (targetState < initialState) -1 else 1
                        (slideInHorizontally(tween(220)) { w -> dir * w / 2 } + fadeIn(tween(220)))
                            .togetherWith(
                                slideOutHorizontally(tween(200)) { w -> -dir * w / 2 } + fadeOut(tween(200))
                            )
                    },
                    modifier = Modifier.weight(1f),
                    label = "receiptRangeLabel"
                ) { title ->
                    Text(
                        title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                IconButton(onClick = { anchor = range.shift(anchor, next = true) }, enabled = !busy) {
                    Icon(EaseIcons.KeyboardArrowRight, "下一个${range.label}")
                }
            }

            // ---- 展开逐条明细（只有周/月有）----
            if (range == ReceiptRange.WEEK || range == ReceiptRange.MONTH) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "展开逐条明细",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = expanded, onCheckedChange = { expanded = it }, enabled = !busy)
                }
            }
            SheetGap(8.dp)

            Box(Modifier.fillMaxWidth().weight(1f, fill = false)) {
                if (d == null || plan == null) {
                    Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                        if (loadError != null) Text(loadError!!, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        else EaseActivityDots(Modifier.size(22.dp))
                    }
                } else {
                    ReceiptPrinterPreview(
                        renderDensity = plan.density,
                        progress = printProgress,
                        printed = printed,
                        motionEnabled = motionEnabled,
                        layout = layout,
                        templatesEnabled = !busy,
                        onLayoutChange = { layout = it }
                    ) {
                        RenderHost(layer = layer, density = plan.density) {
                            ReceiptCard(
                                data = d,
                                expanded = expanded,
                                detailLimit = plan.detailLimit,
                                counter = counter,
                                layout = layout
                            )
                        }
                    }
                }
            }

            SheetGap(12.dp)

            if (d != null && d.isEmpty) {
                Text(
                    if (kind == ReceiptKind.INCOME) "这段时间没有收入" else "这段时间没有支出",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                )
                SheetGap(8.dp)
            }

            // ---- 两个操作 ----
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                EaseSecondaryButton(
                    onClick = {
                        val cur = d ?: return@EaseSecondaryButton
                        if (busy || !canExport) return@EaseSecondaryButton
                        busy = true
                        scope.launch {
                            // 录制与 toImageBitmap 在主线程（走 Compose 绘制阶段，绕不开）；
                            // PNG 压缩 + 写相册在 IO —— 那才是耗时的大头
                            val bitmap = runCatching { layer.toImageBitmap().asAndroidBitmap() }.getOrNull()
                            if (bitmap == null) {
                                busy = false
                                closeThen("导出失败 · 请重试", true)
                                return@launch
                            }
                            val ok = try {
                                withContext(Dispatchers.IO) {
                                    saveReceiptToGallery(context, bitmap, layout.fileTag(cur))
                                }
                            } finally {
                                bitmap.recycle()
                            }
                            closeThen(if (ok) "小票已保存到相册" else "保存失败 · 请重试", !ok)
                        }
                    },
                    enabled = canExport,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(EaseIcons.SaveAlt, null, Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("保存到相册")
                }
                EasePrimaryButton(
                    onClick = { shareReceipt(layer) },
                    enabled = canExport,
                    modifier = Modifier.weight(1f)
                ) {
                    if (busy) {
                        EaseActivityDots(Modifier.size(18.dp))
                    } else {
                        Icon(EaseIcons.Share, null, Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("系统分享")
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

private fun ReceiptLayout.fileTag(data: ReceiptData): String =
    if (this == ReceiptLayout.CLASSIC) data.filenameTag else "${data.filenameTag}_$label"

/**
 * 把小票**同时**画到屏幕上、并录进 [layer]。
 *
 * `record { drawContent() }` 记的是这一层的显示列表，跟屏幕上的可见区域无关 ——
 * 所以预览被 `verticalScroll` 裁掉的部分照样在录制范围内。
 * （这条是整套方案里唯一没有先例可抄的地方，装机后必须肉眼确认导出的图是完整的。）
 */
@Composable
private fun RenderHost(
    layer: GraphicsLayer,
    density: Float,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalDensity provides Density(density, 1f)) {
        Box(
            Modifier.drawWithContent {
                layer.record { this@drawWithContent.drawContent() }
                drawLayer(layer)
            }
        ) {
            content()
        }
    }
}
