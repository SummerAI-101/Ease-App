package com.healthdiary.app.ui.notify

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityButtonController
import android.app.KeyguardManager
import android.content.ComponentName
import android.content.Context
import android.database.ContentObserver
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.provider.Telephony
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.widget.Toast
import androidx.compose.ui.graphics.toArgb
import com.healthdiary.app.data.BootSnapshot
import com.healthdiary.app.ui.theme.AppTheme
import com.healthdiary.app.ui.theme.easeTokens
import com.healthdiary.app.ui.theme.themePalette
import com.healthdiary.app.HealthDiaryApp
import com.healthdiary.app.data.payments.PaymentPageParser
import com.healthdiary.app.data.payments.PaymentPage
import com.healthdiary.app.data.payments.PaymentSource
import com.healthdiary.app.data.payments.ScoredPageText
import com.healthdiary.app.data.payments.BankSmsParser
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import java.lang.ref.WeakReference

internal enum class PaymentPageAccess {
    OFF, CONNECTING, READY
}

// Keep the service component so existing system grants carry over after an update.
class AlipaySuccessService : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var request: Job? = null
    private var popup: PaymentPagePopup? = null
    private var windowCheck: Job? = null
    private var readingIndicator: android.widget.TextView? = null
    private val textReader = lazy {
        com.google.mlkit.vision.text.TextRecognition.getClient(
            com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions.Builder().build())
    }
    private val shortcut = object : AccessibilityButtonController.AccessibilityButtonCallback() {
        override fun onClicked(controller: AccessibilityButtonController) = recognize(false)
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        connected = WeakReference(this)
        connectionReady.value = true
        accessibilityButtonController.unregisterAccessibilityButtonCallback(shortcut)
        accessibilityButtonController.registerAccessibilityButtonCallback(shortcut)
        val pending = pendingLaunch
        pendingLaunch = null
        if (pending != null && SystemClock.uptimeMillis() <= pending.second) recognize(pending.first)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        // Window events only dismiss stale previews. Read text exclusively on request.
        val shown = popup ?: return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOWS_CHANGED) return
        if (getSystemService(KeyguardManager::class.java).isKeyguardLocked) {
            shown.close()
            return
        }
        // Some devices briefly remove the underlying window from this list during shortcut transitions.
        if (windowCheck?.isActive == true) return
        windowCheck = scope.launch {
            delay(300)
            val foreground = windows.firstOrNull { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
            if (foreground != null && windows.none { it.id == shown.sourceWindow } && popup === shown) shown.close()
        }
    }

    private fun recognize(fromTile: Boolean) {
        val app = application as? HealthDiaryApp ?: return
        if (!app.packageTrusted || getSystemService(KeyguardManager::class.java).isKeyguardLocked) return
        if (popup != null || request?.isActive == true) return
        val store = app.container.paymentCapture
        if (!store.state.value.alipayPage) {
            report("请在 Ease 的自动记账里开启「识别当前页面」")
            return
        }
        store.reportPageStatus("正在读取页面")
        val now = System.currentTimeMillis()
        request = scope.launch {
            try {
                var readFailure: String? = null
                var recognized: Pair<Int, PaymentPage>? = null
                var bestWindowId = -1
                var bestSource = "page"
                var a11yTexts: List<PageText> = emptyList()
                if (fromTile) delay(100)
                // The shade, OEM launch transition, and in-app order sheet can temporarily hide the node tree.
                for (attempt in 0 until 8) {
                    if (attempt > 0) delay(if (attempt <= 2) 100 else 240)
                    val roots = currentPageRoots()
                    if (roots.isEmpty()) continue
                    val primary = roots.first()
                    bestWindowId = primary.windowId
                    bestSource = primary.packageName?.toString().orEmpty().ifBlank { "page" }
                    // Traverse each remote accessibility tree once per attempt.
                    val snapshots = roots.map { it to collectPageTexts(it) }
                    val combined = snapshots.flatMap { it.second }
                    if (combined.size > a11yTexts.size) a11yTexts = combined
                    recognized = snapshots.firstNotNullOfOrNull { (root, rows) ->
                        readPage(root, rows)?.let { root.windowId to it }
                    } ?: parseStrictRows(bestSource, combined)?.let { bestWindowId to it }
                    if (recognized != null) break
                    if (attempt >= 2 && a11yTexts.isNotEmpty()) break
                }

                val visibleAmount = recognized?.second
                val needsVisual = visibleAmount == null || visibleAmount.cents % 100 == 0L ||
                    (visibleAmount.description == null && visibleAmount.merchant == null) ||
                    visibleAmount.paidAt == null
                var ocrLines: List<PageText> = emptyList()
                var ocrElements: List<PageText> = emptyList()
                if (needsVisual && Build.VERSION.SDK_INT >= 30) {
                    val current = currentPageRoots().firstOrNull()
                    if (current != null &&
                        current.packageName?.toString() != Telephony.Sms.getDefaultSmsPackage(this@AlipaySuccessService) &&
                        (recognized == null || recognized.first == current.windowId)) {
                        bestWindowId = current.windowId
                        bestSource = current.packageName?.toString().orEmpty().ifBlank { bestSource }
                        val ocr = readVisiblePageTexts(current.windowId, bestSource) { readFailure = it }
                        if (ocr != null) {
                            ocrLines = ocr.first
                            ocrElements = ocr.second
                        } else if (readFailure == null) {
                            readFailure = "读取页面超时"
                        }
                        val merged = mergePageTexts(a11yTexts, ocrLines)
                        val visual = parseStrictRows(bestSource, ocrLines)
                            ?: parseStrictRows(bestSource, ocrElements)
                            ?: parseStrictRows(bestSource, merged)
                        if (visual != null && (visibleAmount == null || (visibleAmount.cents % 100 == 0L &&
                                visual.cents / 100 == visibleAmount.cents / 100 && visual.cents % 100 != 0L))) {
                            recognized = current.windowId to visual
                        } else if (visual != null && visibleAmount != null && visual.cents == visibleAmount.cents) {
                            recognized = current.windowId to visibleAmount.copy(
                                description = visibleAmount.description ?: visual.description,
                                merchant = visibleAmount.merchant ?: visual.merchant,
                                paidAt = visibleAmount.paidAt ?: visual.paidAt,
                                categoryHint = visibleAmount.categoryHint ?: visual.categoryHint,
                                isIncome = visibleAmount.isIncome || visual.isIncome
                            )
                        }
                    }
                }

                // 通用兜底识别：严格规则未命中时，结合视觉字号、位置与上下文对任意页面打分提取
                if (recognized == null) {
                    val allTexts = mergePageTexts(ocrLines, a11yTexts)
                    val universal = parseUniversalRows(bestSource, allTexts)
                        ?: parseUniversalRows(bestSource, ocrElements)
                        ?: parseUniversalRows(bestSource, a11yTexts)
                    if (universal != null) {
                        recognized = bestWindowId to universal
                    }
                }

                // 极端兜底（如银行安全页禁止截屏或无数字页）：直接弹出可输入金额的快捷记账弹窗
                val (windowId, detected) = recognized ?: run {
                    val fallbackSource = PaymentSource.fromPackage(bestSource)?.code ?: "page"
                    val hint = when {
                        readFailure?.contains("禁止读取画面") == true -> "当前页面受隐私保护，可直接输入金额记账"
                        readFailure != null -> "$readFailure，可直接输入金额"
                        else -> "未自动定位到金额，可直接输入记账"
                    }
                    bestWindowId to PaymentPage(
                        cents = 0L,
                        source = fallbackSource,
                        platform = null,
                        description = null,
                        merchant = null,
                        paidAt = null,
                        manualHint = hint
                    )
                }

                // The accessibility tree and OCR can each contain only one of the two times.
                val page = if (detected.isIncome) {
                    val texts = listOf(a11yTexts, ocrLines, ocrElements).flatMap { rows ->
                        orderIntoLines(rows).map { line -> line.map { it.value }.distinct().joinToString(" ") }
                    }
                    detected.copy(paidAt = PaymentPageParser.incomeTime(texts) ?: detected.paidAt)
                } else detected
                val preview = app.container.paymentLedger.previewPage(page, now)
                if (preview == null) {
                    report("请在当前账本开启页面识别")
                    return@launch
                }
                if (getSystemService(KeyguardManager::class.java).isKeyguardLocked ||
                    (windowId >= 0 && currentPageRoots().none { it.windowId == windowId })) {
                    report("账单页面已切换，请回到原页面再试")
                    return@launch
                }
                hideReadingIndicator()
                popup = PaymentPagePopup(this@AlipaySuccessService, windowId, preview, scope,
                    app.container.paymentLedger) { popup = null }.also { it.show() }
                store.reportPageStatus(if (page.cents > 0L) "已显示账单确认窗口" else "已打开快捷记账窗口")
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                report("无法显示账单确认窗口，请重试")
            } finally {
                hideReadingIndicator()
            }
        }
    }

    @androidx.annotation.RequiresApi(30)
    private suspend fun readVisiblePageTexts(
        windowId: Int,
        source: String,
        onFailureDetail: (String) -> Unit
    ): Pair<List<PageText>, List<PageText>>? =
        withTimeoutOrNull(15_000) {
            suspendCancellableCoroutine { continuation ->
                val callback = object : TakeScreenshotCallback {
                    private var usingDisplay = Build.VERSION.SDK_INT < 34
                    private var retried = false
                    private var retriedEmptyWithDisplay = false

                    override fun onFailure(errorCode: Int) {
                        if (continuation.isActive && !retried &&
                            (errorCode == ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT ||
                                (!usingDisplay && errorCode in setOf(ERROR_TAKE_SCREENSHOT_INVALID_WINDOW, ERROR_TAKE_SCREENSHOT_INTERNAL_ERROR)))) {
                            retried = true
                            val useDisplay = usingDisplay || errorCode != ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT
                            val retryCallback = this
                            scope.launch {
                                delay(450)
                                if (!continuation.isActive) return@launch
                                val current = currentPageRoots().firstOrNull()
                                if (current?.windowId != windowId || current.packageName?.toString() != source) {
                                    onFailureDetail("读取时前台窗口发生了变化")
                                    continuation.resumeWith(Result.success(null))
                                    return@launch
                                }
                                usingDisplay = useDisplay
                                if (!usingDisplay && Build.VERSION.SDK_INT >= 34) takeScreenshotOfWindow(windowId, mainExecutor, retryCallback)
                                else takeScreenshot(android.view.Display.DEFAULT_DISPLAY, mainExecutor, retryCallback)
                            }
                            return
                        }
                        if (continuation.isActive) {
                            val reason = when (errorCode) {
                                ERROR_TAKE_SCREENSHOT_SECURE_WINDOW -> "当前窗口禁止读取画面"
                                ERROR_TAKE_SCREENSHOT_INVALID_WINDOW -> "系统未找到要读取的窗口"
                                ERROR_TAKE_SCREENSHOT_NO_ACCESSIBILITY_ACCESS -> "系统未授予页面读取权限"
                                ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT -> "系统限制了连续读取"
                                else -> "系统读取窗口失败"
                            }
                            onFailureDetail("$reason（系统代码 $errorCode）")
                            continuation.resumeWith(Result.success(null))
                        }
                    }

                    override fun onSuccess(result: ScreenshotResult) {
                        val bitmap = result.hardwareBuffer.use { buffer ->
                            android.graphics.Bitmap.wrapHardwareBuffer(buffer, result.colorSpace)?.let { hardware ->
                                try { hardware.copy(android.graphics.Bitmap.Config.ARGB_8888, false) }
                                finally { hardware.recycle() }
                            }
                        }
                        if (bitmap == null || !continuation.isActive) {
                            bitmap?.recycle()
                            if (continuation.isActive) {
                                onFailureDetail("系统未返回可读取的页面画面")
                                continuation.resumeWith(Result.success(null))
                            }
                            return
                        }
                        showReadingIndicator()
                        textReader.value.process(com.google.mlkit.vision.common.InputImage.fromBitmap(bitmap, 0))
                            .addOnCompleteListener { task ->
                                bitmap.recycle()
                                if (!continuation.isActive) return@addOnCompleteListener
                                val rawLines = if (task.isSuccessful) task.result.textBlocks.flatMap { it.lines } else emptyList()
                                val lines = rawLines.mapNotNull { line -> line.boundingBox?.let { PageText(line.text, it) } }
                                val elements = rawLines.flatMap { it.elements }.mapNotNull { element ->
                                    element.boundingBox?.let { PageText(element.text, it) }
                                }
                                // 某些弹层/小程序/WebView 独立绘制在另一 Surface 上，单窗口截图可能为空，此时回退全屏截图重识一次
                                if (lines.isEmpty() && !usingDisplay && !retriedEmptyWithDisplay) {
                                    retriedEmptyWithDisplay = true
                                    usingDisplay = true
                                    val retryCallback = this
                                    scope.launch {
                                        delay(380)
                                        if (!continuation.isActive) return@launch
                                        takeScreenshot(android.view.Display.DEFAULT_DISPLAY, mainExecutor, retryCallback)
                                    }
                                    return@addOnCompleteListener
                                }
                                if (!task.isSuccessful) onFailureDetail("页面文字识别失败")
                                else if (lines.isEmpty()) onFailureDetail("窗口已读取，但没有可识别的文字")
                                continuation.resumeWith(Result.success(lines to elements))
                            }
                    }
                }
                if (Build.VERSION.SDK_INT >= 34) takeScreenshotOfWindow(windowId, mainExecutor, callback)
                else takeScreenshot(android.view.Display.DEFAULT_DISPLAY, mainExecutor, callback)
            }
        }

    private fun showReadingIndicator() {
        if (readingIndicator != null) return
        val density = resources.displayMetrics.density
        val appearance = BootSnapshot.read(this)
        val theme = AppTheme.fromId(appearance.themeId)
        val dark = appearance.dark(this)
        val palette = themePalette(theme, dark)
        val tokens = easeTokens(theme, dark)
        val view = android.widget.TextView(this).apply {
            text = "✦  Ease · 正在识别账单"
            textSize = 14f
            letterSpacing = 0.02f
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            setTextColor(palette.onSurface.toArgb())
            val padH = (18 * density).toInt()
            val padV = (10 * density).toInt()
            setPadding(padH, padV, padH, padV)
            elevation = 8 * density
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(tokens.overlay.fill.toArgb())
                cornerRadius = 999f
                setStroke((1 * density).toInt().coerceAtLeast(1), tokens.overlay.border.toArgb())
            }
        }
        val params = android.view.WindowManager.LayoutParams(-2, -2,
            android.view.WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            android.graphics.PixelFormat.TRANSLUCENT).apply {
            gravity = android.view.Gravity.TOP or android.view.Gravity.CENTER_HORIZONTAL
            y = (64 * density).toInt()
        }
        runCatching { getSystemService(android.view.WindowManager::class.java).addView(view, params) }
            .onSuccess {
                readingIndicator = view
                view.startAnimation(android.view.animation.AlphaAnimation(.72f, 1f).apply {
                    duration = 680L
                    repeatCount = android.view.animation.Animation.INFINITE
                    repeatMode = android.view.animation.Animation.REVERSE
                })
            }
    }

    private fun hideReadingIndicator() {
        readingIndicator?.let { it.clearAnimation(); runCatching { getSystemService(android.view.WindowManager::class.java).removeView(it) } }
        readingIndicator = null
    }

    private fun currentPageRoots(): List<AccessibilityNodeInfo> {
        val active = rootInActiveWindow
        val applications = windows.filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
            .mapNotNull { it.root }
            .filter {
                val pkg = it.packageName?.toString()
                pkg != null && pkg != packageName && pkg != "com.android.systemui"
            }
        val primary = applications.firstOrNull { it.windowId == active?.windowId }
            ?: applications.firstOrNull() ?: return emptyList()
        return (listOf(primary) + applications.filter { it.packageName == primary.packageName }).distinctBy { it.windowId }
    }

    private data class PageText(val value: String, val bounds: Rect)

    private fun collectPageTexts(root: AccessibilityNodeInfo): List<PageText> {
        val rows = mutableListOf<PageText>()
        val pending = ArrayDeque<AccessibilityNodeInfo>()
        pending.add(root)
        var visited = 0
        while (pending.isNotEmpty() && visited++ < 4_000) {
            val node = pending.removeLast()
            if (node.isPassword || node.isEditable) continue
            val children = node.childCount
            if (node.isVisibleToUser) {
                val bounds = Rect().also(node::getBoundsInScreen)
                listOfNotNull(node.text?.toString(), node.contentDescription?.toString()).distinct()
                    .filter { it.isNotBlank() }.forEach { rows.add(PageText(it.take(1_000), bounds)) }
            }
            for (i in children - 1 downTo 0) node.getChild(i)?.let(pending::addLast)
        }
        return rows
    }

    private fun readPage(root: AccessibilityNodeInfo, rows: List<PageText>): PaymentPage? {
        val source = root.packageName?.toString().orEmpty()
        if (source == Telephony.Sms.getDefaultSmsPackage(this)) {
            val parsedList = rows.mapNotNull { row ->
                BankSmsParser.parse("", row.value)?.let { row.bounds.bottom to it }
            }.sortedByDescending { it.first }.distinctBy { it.second.cents to it.second.merchant to it.second.isIncome }
            val latest = parsedList.firstOrNull()?.second ?: return null
            val others = parsedList.drop(1).map { it.second.cents }.filter { it != latest.cents }.distinct().take(3)
            return PaymentPage(
                cents = latest.cents,
                source = latest.source.code,
                platform = null,
                description = null,
                merchant = latest.merchant,
                paidAt = null,
                isIncome = latest.isIncome,
                candidateCents = others
            )
        }
        return parseStrictRows(source, rows)
    }

    private fun mergePageTexts(primary: List<PageText>, secondary: List<PageText>): List<PageText> {
        if (primary.isEmpty()) return secondary
        if (secondary.isEmpty()) return primary
        val seen = primary.map { it.value.trim() }.toHashSet()
        return primary + secondary.filter { seen.add(it.value.trim()) }
    }

    private fun orderIntoLines(rows: List<PageText>): List<List<PageText>> {
        val readingOrder = rows.sortedWith(compareBy({ it.bounds.centerY() }, { it.bounds.left }))
        val lines = mutableListOf<MutableList<PageText>>()
        for (node in readingOrder.filterNot { it.bounds.isEmpty }) {
            val previous = lines.lastOrNull()?.firstOrNull()
            if (previous != null && kotlin.math.abs(node.bounds.centerY() - previous.bounds.centerY()) <=
                minOf(node.bounds.height(), previous.bounds.height()) * .55) {
                lines.last().add(node)
            } else lines.add(mutableListOf(node))
        }
        return lines.map { line -> line.sortedBy { it.bounds.left } }
    }

    private fun parseStrictRows(source: String, rows: List<PageText>): PaymentPage? {
        if (rows.isEmpty()) return null
        val orderedLines = orderIntoLines(rows)
        val ordered = orderedLines.map { line -> line.map { it.value }.distinct() }
        val byRow = ordered.flatMap { it }
        val joined = ordered.map { it.joinToString(" ") }
        return PaymentPageParser.parse(source, byRow)?.let { parsed ->
            val alternative = PaymentPageParser.parse(source, joined)?.takeIf { it.cents == parsed.cents }
            parsed.copy(
                description = parsed.description ?: alternative?.description,
                merchant = parsed.merchant ?: alternative?.merchant,
                paidAt = parsed.paidAt ?: alternative?.paidAt,
                categoryHint = parsed.categoryHint ?: alternative?.categoryHint
            )
        } ?: PaymentPageParser.parse(source, joined)
            ?: PaymentPageParser.parse(source, rows.map { it.value })
    }

    private fun parseUniversalRows(source: String, rows: List<PageText>): PaymentPage? {
        if (rows.isEmpty()) return null
        val screenHeight = resources.displayMetrics.heightPixels
        val orderedLines = orderIntoLines(rows)
        val byItem = orderedLines.flatMap { line ->
            line.distinctBy { it.value }.map {
                ScoredPageText(it.value, it.bounds.height(), it.bounds.top, it.bounds.left, screenHeight)
            }
        }
        val joined = orderedLines.map { line ->
            val distinct = line.distinctBy { it.value }
            ScoredPageText(
                value = distinct.joinToString(" ") { it.value },
                heightPx = distinct.maxOfOrNull { it.bounds.height() } ?: 0,
                topPx = distinct.minOfOrNull { it.bounds.top } ?: 0,
                leftPx = distinct.minOfOrNull { it.bounds.left } ?: 0,
                screenHeight = screenHeight
            )
        }
        val raw = rows.map {
            ScoredPageText(it.value, it.bounds.height(), it.bounds.top, it.bounds.left, screenHeight)
        }
        return PaymentPageParser.parseUniversal(source, byItem)
            ?: PaymentPageParser.parseUniversal(source, joined)
            ?: PaymentPageParser.parseUniversal(source, raw)
    }

    private fun report(text: String) {
        (application as HealthDiaryApp).container.paymentCapture.reportPageStatus(text)
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
    }

    override fun onInterrupt() {
        request?.cancel()
        windowCheck?.cancel()
        popup?.close()
        hideReadingIndicator()
    }
    override fun onUnbind(intent: android.content.Intent?): Boolean {
        accessibilityButtonController.unregisterAccessibilityButtonCallback(shortcut)
        clearConnection()
        onInterrupt()
        return super.onUnbind(intent)
    }
    override fun onDestroy() {
        clearConnection()
        onInterrupt()
        scope.cancel()
        if (textReader.isInitialized()) textReader.value.close()
        super.onDestroy()
    }

    private fun clearConnection() {
        if (connected.get() !== this) return
        connected.clear()
        connectionReady.value = false
    }

    companion object {
        private var connected = WeakReference<AlipaySuccessService>(null)
        private val connectionReady = MutableStateFlow(false)
        private var pendingLaunch: Pair<Boolean, Long>? = null
        private val grantKey = Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        private val enabledKey = Settings.Secure.ACCESSIBILITY_ENABLED

        internal fun launchRecognition(context: Context, fromTile: Boolean): PaymentPageAccess {
            val service = connected.get()
            if (service != null) {
                service.recognize(fromTile)
                return PaymentPageAccess.READY
            }
            val granted = hasSystemGrant(context)
            if (granted) pendingLaunch = fromTile to (SystemClock.uptimeMillis() + 2_000)
            val text = if (granted) "无障碍已授权，等系统连接后再试"
                else "请在系统无障碍设置中开启「Ease 页面账单识别」"
            (context.applicationContext as? HealthDiaryApp)?.takeIf { it.packageTrusted }
                ?.container?.paymentCapture?.reportPageStatus(text)
            Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
            return if (granted) PaymentPageAccess.CONNECTING else PaymentPageAccess.OFF
        }

        private fun hasSystemGrant(context: Context): Boolean {
            val resolver = context.contentResolver
            if (Settings.Secure.getInt(resolver, enabledKey, 0) != 1) return false
            val expected = ComponentName(context, AlipaySuccessService::class.java)
            return Settings.Secure.getString(resolver, grantKey).orEmpty().split(':').any {
                ComponentName.unflattenFromString(it) == expected
            }
        }

        internal fun observeAccess(context: Context) = callbackFlow<Unit> {
            val resolver = context.contentResolver
            val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) { trySend(Unit) }
            }
            resolver.registerContentObserver(Settings.Secure.getUriFor(grantKey), false, observer)
            resolver.registerContentObserver(Settings.Secure.getUriFor(enabledKey), false, observer)
            trySend(Unit)
            awaitClose { resolver.unregisterContentObserver(observer) }
        }.combine(connectionReady) { _, ready ->
            when {
                ready -> PaymentPageAccess.READY
                hasSystemGrant(context) -> PaymentPageAccess.CONNECTING
                else -> PaymentPageAccess.OFF
            }
        }.distinctUntilChanged()
    }
}
