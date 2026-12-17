package com.healthdiary.app.ui.diet

import com.healthdiary.app.util.PreparedPhoto
import com.healthdiary.app.util.ScanPhoto

import androidx.compose.ui.graphics.asAndroidBitmap
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.PortionHabit
import com.healthdiary.app.data.ai.AiRetry
import com.healthdiary.app.data.ai.OpenAiClient
import com.healthdiary.app.data.ai.ScanModelChoice
import com.healthdiary.app.data.ai.OpenAiVisionClient
import com.healthdiary.app.data.entity.FoodEntity
import com.healthdiary.app.data.entity.FoodOverrideEntity
import com.healthdiary.app.data.entity.ScanFeedbackEntity
import com.healthdiary.app.data.entity.FoodRecordEntity
import com.healthdiary.app.data.foodscan.MalformedModelOutputException
import com.healthdiary.app.data.foodscan.CookingAdditions
import com.healthdiary.app.data.foodscan.Per100g
import com.healthdiary.app.data.foodscan.ScanFailure
import com.healthdiary.app.data.foodscan.ScanTiming
import com.healthdiary.app.data.foodscan.ScannedFood
import com.healthdiary.app.data.foodscan.scanCookingNutrition
import com.healthdiary.app.data.nutrition.FoodLabelScan
import com.healthdiary.app.data.nutrition.NutritionEntry
import com.healthdiary.app.data.nutrition.NutritionNormalizer
import com.healthdiary.app.data.nutrition.source.UnifiedNutritionEngine
import com.healthdiary.app.util.DateUtils
import java.io.IOException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Job
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.withTimeoutOrNull
import com.healthdiary.app.data.nutrition.source.BooheeNutrient
import com.healthdiary.app.data.nutrition.source.encodeBooheeNutrients
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.healthdiary.app.util.Cutout
import com.healthdiary.app.util.StickerArt
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.launch

/** 营养来源：营养库命中 / AI 估值兜底 */
enum class NutritionSource { DB, AI }

/** 「补一次 AI 营养估算」的输出上限。只要一个 JSON 对象，300 够用（和录入弹窗同一档） */
private const val ESTIMATE_TOKENS = 300
sealed interface ScanProblem {
    data object NothingFound : ScanProblem
    data object Malformed : ScanProblem
    data class Service(val failure: ScanFailure) : ScanProblem
}

/** 一条待确认的食物（可编辑名称/克数；营养随名称/克数自动派生） */
data class ScanItem(
    val id: Long,
    val name: String,
    val grams: Float,
    val portionReferenceGrams: Float = grams,
    val gramsMin: Float? = null,
    val gramsMax: Float? = null,
    val confidence: Float = 0.5f,
    val category: String? = null,
    val note: String? = null,
    val dbPer100: Per100g? = null,     // 营养库命中值（每100g）
    val aiPer100: Per100g? = null,      // AI 估值兜底（每100g）
    val favorite: Boolean = false,      // 确认写入时是否同时收藏到“我的常吃”（合并套餐用）
    // 份量：营养库命中且该条目按「份」计时带上（品牌单品/套餐），
    // 只影响 UI 呈现（给「1份/2份」快捷选项），计算仍是 克数 × 每100g
    val servingGrams: Float? = null,
    val servingLabel: String? = null,
    // 用户手动改过营养（每100g）：确认写入时不许被营养库重新查询覆盖
    val macrosEdited: Boolean = false,
    // 命中的是品牌数据（公开营养信息整理，有误差）——界面要据实标注，别装作是国标成分表
    val brandEstimate: Boolean = false,
    /**
     * 库里没这条时的「相近推荐」（名字相近为主、热量相近为辅）。
     * **只是建议，绝不自动替换**——静默换成一个近似条目会悄悄污染用户的热量统计。
     */
    val suggestions: List<NutritionEntry> = emptyList(),
    /**
     * 营养值实际取自哪个库内条目——**仅当它与识别出的名字不同**时才有值。
     * 这是把「模糊命中」从静默变成可见：用户看到「识别的是 X，但按 Y 算的」才能发现错配。
     */
    val matchedVia: String? = null,
    /**
     * 这条营养值的**来源名**（如「USDA FoodData Central（美国农业部 · 英文条目）」）。
     * 只有走外部数据源时才有值 —— 本地内置库不标（那是 App 自己的数据，标了是噪音）。
     *
     * 为什么必须让用户看见：USDA 是**英文条目**，「红烧肉」在那边可能匹配到
     * "Pork, cured, bacon" 这类近邻，热量能差三倍。数字对不对，用户得先知道它是谁给的。
     */
    val entrySource: String? = null,
    val booheeCode: String? = null,
    /**
     * 你平时吃这道菜的克数（从历史记录学出来）。
     * 用途有两个：AI 没给克数时当默认值；以及给一个「常吃 N g」快捷项。
     * **不覆盖 AI 本次的估计**——AI 看的是这张照片，比历史平均更贴近这一餐。
     */
    val habitGrams: Float? = null,
    /** 模型凭这张照片估的克数（保留原始值，用于和「常吃份量」对比——用户改了 grams 也不受影响） */
    val aiGrams: Float? = null,
    /** 模型估份量时依据的参照物，如「标准饭碗约一碗」。份量无法凭空核对，把依据摊开才可判断 */
    val sizeHint: String? = null,
    /**
     * 价格（元），选填。填了就写进 FoodRecordEntity.price —— **饮食记录的 price 本来
     * 就是「每日开销」页的饮食支出源**（ExpensesViewModel.foodTotal 直接 SUM 它），
     * 所以这里写进去，开销页的总额/柱状图/分类饼图/明细行会自动带上，
     * **不能再另建一条 expense_entry**，否则同一笔钱会被算两次。
     */
    val price: Double? = null,
    /**
     * 这条的 AI 营养估算**试过了、但没估出来**。
     *
     * 为什么要单独记这一位：估算失败原本是**完全静默**的 —— 界面只显示
     * 「营养数据缺失」，用户无从分辨「AI 正在估」「AI 估了但不会」还是「压根没试」。
     * 2026-10-15 真机上就卡在这儿：模型给了菜名和克数、营养是空的，
     * 而没有一处能说明 AI 到底试没试过。
     */
    val estimateTried: Boolean = false,
    val cookingEvidence: CookingAdditions? = null,
    val appliedCooking: CookingAdditions? = null
) {
    val hasNutrition: Boolean get() = dbPer100 != null || aiPer100 != null
    val source: NutritionSource get() = if (dbPer100 != null) NutritionSource.DB else NutritionSource.AI

    /** 可按份计量：有份量元数据才显示份数快捷选项 */
    val byServing: Boolean get() = (servingGrams ?: 0f) > 0f && !servingLabel.isNullOrBlank()

    /** 当前克数相当于几份（仅展示提示） */
    val servingCount: Float get() = (servingGrams ?: 0f).let { if (it > 0f) grams / it else 0f }

    private fun pick(db: (Per100g) -> Float, ai: (Per100g) -> Float): Float =
        (dbPer100?.let(db)) ?: (aiPer100?.let(ai)) ?: 0f

    val kcalPer100g: Float get() = pick({ it.kcal }, { it.kcal })
    val proteinPer100g: Float get() = pick({ it.protein }, { it.protein })
    val carbPer100g: Float get() = pick({ it.carb }, { it.carb })
    val fatPer100g: Float get() = pick({ it.fat }, { it.fat })

    private fun scaled(v: Float): Float = v * grams / 100f
    val kcal: Float get() = scaled(kcalPer100g)
    val protein: Float get() = scaled(proteinPer100g)
    val carb: Float get() = scaled(carbPer100g)
    val fat: Float get() = scaled(fatPer100g)
}

/**
 * 拍照识别 VM：图片 → [com.healthdiary.app.data.foodscan.FoodScanner] → 逐项按营养库折算 → 可编辑列表 → recordFood 写入。
 * 另支持：手动补项（可来自食物库）、勾选多道合并成一个“套餐”单条记录并自动收藏。
 */
class ScanFoodViewModel(private val container: AppContainer,
                        foodScannerOverride: com.healthdiary.app.data.foodscan.FoodScanner? = null,
                        private val cutoutOverride: (suspend (Bitmap) -> Bitmap?)? = null,
                        private val tipsGeneratorOverride: (suspend (List<ScanItem>) -> String?)? = null) : ViewModel() {

    private val app = container
    private val scanner = foodScannerOverride ?: container.foodScanner
    private val nutritionDb = container.nutritionDb
    private val nutritionEngine = container.nutritionEngine
    private val repo = container.repository

    /** 上一次图片处理的耗时，供整链路的耗时汇总使用 */
    private var lastImageMs = 0L

    private val _items = MutableStateFlow<List<ScanItem>>(emptyList())
    val items: StateFlow<List<ScanItem>> = _items.asStateFlow()
    private val nutrientRequests = mutableMapOf<String, Deferred<List<BooheeNutrient>?>>()
    private val _extraNutrients = MutableStateFlow<Map<String, List<BooheeNutrient>>>(emptyMap())
    internal val extraNutrients = _extraNutrients.asStateFlow()

    private fun requestExtraNutrients(code: String) = nutrientRequests.getOrPut(code) {
        viewModelScope.async {
            withTimeoutOrNull(3_500L) { nutritionEngine.booheeDetail(code)?.getOrNull() }
                ?.also { nutrients -> _extraNutrients.update { it + (code to nutrients) } }
        }
    }

    // ------------------------------------------------------------------
    // 解码后即开始抠图，与食物识别独立运行。
    // ------------------------------------------------------------------

    private val _sticker = MutableStateFlow<Bitmap?>(null)
    val sticker: StateFlow<Bitmap?> = _sticker.asStateFlow()
    private val _cutoutSubject = MutableStateFlow<Bitmap?>(null)
    val cutoutSubject = _cutoutSubject.asStateFlow()
    private val _stickerBusy = MutableStateFlow(false)
    val stickerBusy: StateFlow<Boolean> = _stickerBusy.asStateFlow()
    private val _stickerFailed = MutableStateFlow(false)
    val stickerFailed: StateFlow<Boolean> = _stickerFailed.asStateFlow()

    /**
     * 当前贴纸对应的是哪一次识别。
     *
     * ⚠️ 用户拍完又换一张、或点重试时，上一张的抠图可能还在跑（抠图是秒级的）。
     * 不带这个号的话，**后发的那张会先到、先发的那张后到**，页面上就会停着上一张的贴纸——
     * 而且这种错位看起来完全正常（就是一张食物贴纸），极难发现。
     * 每次生成自增，回来时对不上就丢掉。
     */
    private var stickerToken = 0
    private val photoGate = com.healthdiary.app.util.ScanTaskGate()
    private var photoJob: Job? = null
    private var scanJob: Job? = null
    private var stickerJob: Job? = null
    private var guidedStickerJob: Job? = null
    private var recognitionAttempt = 0L
    private var savedImage: String? = null

    private val _photo = MutableStateFlow<PreparedPhoto?>(null)
    val photo = _photo.asStateFlow()
    private val _photoPreview = MutableStateFlow<androidx.compose.ui.graphics.ImageBitmap?>(null)
    val photoPreview = _photoPreview.asStateFlow()
    private val _reading = MutableStateFlow(false)
    val reading = _reading.asStateFlow()
    private val _readFailed = MutableStateFlow(false)
    val readFailed = _readFailed.asStateFlow()
    private val _problem = MutableStateFlow<ScanProblem?>(null)
    val problem = _problem.asStateFlow()
    private var stickerRegions = emptyList<com.healthdiary.app.data.foodscan.FoodPhotoRegion>()

    fun reportReadFailure() { _readFailed.value = true }
    fun clearReadFailure() { _readFailed.value = false }

    fun cancelProcessing() {
        photoGate.cancel()
        recognitionAttempt++
        stickerToken++
        photoJob?.cancel()
        scanJob?.cancel()
        stickerJob?.cancel()
        guidedStickerJob?.cancel()
        _busy.value = false
        _stickerBusy.value = false
        _reading.value = false
        _retryNotice.value = null
        _problem.value = null
    }

    private var openedInitialPhoto: String? = null

    // The same navigation entry can recompose after returning from the camera.
    fun consumeInitialPhoto(uri: String): Boolean {
        if (openedInitialPhoto == uri) return false
        openedInitialPhoto = uri
        return true
    }

    fun resetPhoto() {
        stickerRegions = emptyList()
        cancelProcessing()
        _photo.value = null
        _photoPreview.value = null
        _items.value = emptyList()
        _sticker.value = null
        lastJpegBase64 = null
        savedImage = null
        _stickerFailed.value = false
        _cutoutSubject.value = null
        clearAdvice()
    }

    fun preparePhoto(uri: android.net.Uri) {
        resetPhoto()
        val task = photoGate.current
        _reading.value = true
        _readFailed.value = false
        photoJob = viewModelScope.launch {
            try {
                val started = System.currentTimeMillis()
                val prepared = ScanPhoto.prepare(app.appContext, uri, fineDetail.value) { decoded ->
                    withContext(Dispatchers.Main) {
                        if (photoGate.accepts(task)) {
                            _photoPreview.value = decoded
                            makeSticker(base64Jpeg = null, preview = decoded)
                        }
                    }
                }
                lastImageMs = System.currentTimeMillis() - started
                if (!photoGate.accepts(task)) return@launch
                _photo.value = prepared
                if (prepared == null) {
                    stickerToken++
                    stickerJob?.cancel()
                    _stickerBusy.value = false
                    _photoPreview.value = null
                    _sticker.value = null
                    _readFailed.value = true
                } else {
                    val base64 = Base64.encodeToString(prepared.jpegBytes, Base64.NO_WRAP)
                    lastJpegBase64 = base64
                    recognize(base64)
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (_: Throwable) {
                if (photoGate.accepts(task)) {
                    _photo.value = null
                    _readFailed.value = true
                }
            } finally { if (photoGate.accepts(task)) _reading.value = false }
        }
    }

    /** Only a successfully generated transparent sticker may become the record image. */
    suspend fun imageForSave(): String? {
        guidedStickerJob?.join()
        stickerJob?.join()
        savedImage?.let { return it }
        val task = photoGate.current
        val token = stickerToken
        val subject = _cutoutSubject.value ?: return null
        return withContext(Dispatchers.IO) {
            val master = StickerArt.renderMaster(subject)
            val result = try {
                StickerArt.savePng(app.appContext, master, "stickers", "scan_" + System.currentTimeMillis() + ".png")
            } finally { master.recycle() }
            if (token != stickerToken || !photoGate.accepts(task) || subject !== _cutoutSubject.value) return@withContext null
            savedImage = result
            result
        }
    }
    override fun onCleared() { photoGate.cancel(); super.onCleared() }

    /** 最近一次识别用的原图（base64）。重试贴纸时要拿它重跑，不能只留抠图结果 */
    private var lastJpegBase64: String? = null

    /**
     * 生成贴纸：原图 → 抠图（食物+容器+配件）→ 白色描边 → 透明 PNG。
     *
     * 全程在 IO 线程上跑，**不阻塞识别结果先显示出来**——识别和抠图是两件事，
     * 抠图失败绝不能让用户看不到他刚识别出来的食物。
     */
    private fun makeSticker(
        base64Jpeg: String?,
        preview: androidx.compose.ui.graphics.ImageBitmap? = _photo.value?.preview ?: _photoPreview.value,
        regions: List<com.healthdiary.app.data.foodscan.FoodPhotoRegion> = emptyList(),
        fallbackToWholePhoto: Boolean = false
    ) {
        val token = ++stickerToken
        val task = photoGate.current
        stickerJob?.cancel()
        _stickerFailed.value = false
        _stickerBusy.value = true
        stickerJob = viewModelScope.launch {
            var generated: Bitmap? = null
            var subject: Bitmap? = null
            try {
                withContext(Dispatchers.IO) {
                    val src = preview?.asAndroidBitmap() ?: base64Jpeg?.let {
                        val bytes = Base64.decode(it, Base64.DEFAULT)
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    }
                    if (src != null) {
                        try {
                            kotlinx.coroutines.currentCoroutineContext().ensureActive()
                            val cut = if (cutoutOverride != null) {
                                cutoutOverride.invoke(src)
                            } else {
                                val result = Cutout.runLocal(app.appContext, src, regions)
                                (result ?: if (fallbackToWholePhoto && regions.isNotEmpty()) {
                                    Cutout.runFastLocal(app.appContext, src)
                                } else null)?.bitmap
                            }
                            subject = cut?.let { if (it === src) it.copy(Bitmap.Config.ARGB_8888, true) else it }
                            generated = subject?.let { StickerArt.renderThumb(it, 1080) }
                        } finally { if (preview == null) src.recycle() }
                    }
                }
                if (token != stickerToken || !photoGate.accepts(task)) { generated?.recycle(); subject?.recycle(); return@launch }
                if (generated != null) {
                    savedImage = null
                    _cutoutSubject.value = subject
                    _sticker.value = generated
                }
                _stickerFailed.value = _sticker.value == null
            } catch (e: kotlinx.coroutines.CancellationException) { generated?.recycle(); subject?.recycle(); throw e }
            catch (e: OutOfMemoryError) { generated?.recycle(); subject?.recycle(); if (token == stickerToken && photoGate.accepts(task)) _stickerFailed.value = _sticker.value == null }
            catch (e: LinkageError) { generated?.recycle(); subject?.recycle(); if (token == stickerToken && photoGate.accepts(task)) _stickerFailed.value = _sticker.value == null }
            catch (e: Exception) { subject?.recycle(); if (token == stickerToken && photoGate.accepts(task)) _stickerFailed.value = _sticker.value == null }
            finally {
                if (token == stickerToken && photoGate.accepts(task)) _stickerBusy.value = false
            }
        }
    }

    /** 贴纸失败后的重试。识别结果一个字段都不动，只重跑抠图那一半 */
    fun retrySticker() {
        lastJpegBase64?.let {
            makeSticker(it, regions = stickerRegions, fallbackToWholePhoto = _sticker.value == null)
        }
    }

    suspend fun applySubjectEdits(edited: Bitmap) {
        val task = photoGate.current
        val token = stickerToken
        val accepted = edited.copy(Bitmap.Config.ARGB_8888, true)
        val pixels = IntArray(accepted.width * accepted.height)
        accepted.getPixels(pixels, 0, accepted.width, 0, 0, accepted.width, accepted.height)
        if (pixels.none { (it ushr 24) >= 24 }) { accepted.recycle(); error("请至少保留一部分主体") }
        val art = try { withContext(Dispatchers.IO) { StickerArt.renderThumb(accepted, 1080) } }
        catch (failure: Throwable) { accepted.recycle(); throw failure }
        if (token != stickerToken || !photoGate.accepts(task)) {
            accepted.recycle(); art.recycle(); error("照片已更换 请重新调整")
        }
        _cutoutSubject.value = accepted; _sticker.value = art
        _stickerFailed.value = false; savedImage = null
    }

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _recognizedNothing = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val recognizedNothing: SharedFlow<Unit> = _recognizedNothing.asSharedFlow()

    /** 服务/网络层失败：带状态码与服务端原文，界面据此给正确的动作而不是一律「重试」 */
    private val _serviceError = MutableSharedFlow<ScanFailure>(extraBufferCapacity = 1)
    val serviceError: SharedFlow<ScanFailure> = _serviceError.asSharedFlow()

    private val _savedCount = MutableSharedFlow<Int>(extraBufferCapacity = 1)
    val savedCount: SharedFlow<Int> = _savedCount.asSharedFlow()

    /**
     * 模型有响应但输出不是约定的 JSON：多半是配了文本模型（无视觉）、
     * 输出被截断、或返回了散文。与 [recognizedNothing] 分开，用户才知道该去换模型而不是重拍。
     */
    private val _malformedResponse = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val malformedResponse: SharedFlow<Unit> = _malformedResponse.asSharedFlow()

    /** 本次识别实际用的模型名，供「输出格式异常」时提示用户自查是不是配错了模型 */
    private val _lastModelUsed = MutableStateFlow<String?>(null)
    val lastModelUsed: StateFlow<String?> = _lastModelUsed.asStateFlow()

    /** 自动重试时的提示（非空说明正在退避等待）。重试是静默发生的，不说明会让人以为卡住了 */
    private val _retryNotice = MutableStateFlow<String?>(null)
    val retryNotice: StateFlow<String?> = _retryNotice.asStateFlow()

    // ---- 识别页模型选择（只影响识别，不动「设置→AI 服务」里的全局模型） ----

    /** 当前识别模型：显示名 + 存储键（空 = 跟随设置） */
    private val _scanModelLabel = MutableStateFlow("跟随设置")
    val scanModelLabel: StateFlow<String> = _scanModelLabel.asStateFlow()

    private val _scanModelKey = MutableStateFlow("")
    val scanModelKey: StateFlow<String> = _scanModelKey.asStateFlow()

    private val _scanModelChoices = MutableStateFlow<List<ScanModelChoice>>(emptyList())
    val scanModelChoices: StateFlow<List<ScanModelChoice>> = _scanModelChoices.asStateFlow()

    /** 精细识别（更高分辨率）。多菜/小碟/包装标签字小时开，代价是更慢更费。 */
    val fineDetail: StateFlow<Boolean> = app.settingsStore.scanFineDetail
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /**
     * 「拍照识别」总开关。关掉后**这个页面一个请求都不发**。
     *
     * ⚠️ 以前这道闸只装在**入口**上：饮食页那行「拍照识别」跟着开关隐藏就算完事。
     * 但这个页面有**第二条进去的路**——`GuideScreen` 的新手指引里
     * 「拍照识别食物 → 去试一试」直接 navigate 过来，从不看开关；
     * 而设置里那行文案写的是「关闭后不再发送」。
     * **入口藏得再干净也不等于闸门**，所以真正的闸设在 [recognize] 的第一行。
     */
    val photoScanEnabled: StateFlow<Boolean> = app.settingsStore.photoScan
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    fun setFineDetail(value: Boolean) {
        viewModelScope.launch { app.settingsStore.setScanFineDetail(value) }
    }

    init {
        refreshScanModels()
        // Load while the user is opening the camera, rather than after taking a photo.
        if (cutoutOverride == null) viewModelScope.launch(Dispatchers.IO) {
            if (app.settingsStore.photoScan.first()) {
                com.healthdiary.app.util.RmbgCutout.warmUpPreview(app.appContext)
            }
        }
    }

    fun refreshScanModels() {
        viewModelScope.launch {
            _scanModelChoices.value = runCatching { app.scanModelChoicesOnce() }.getOrDefault(emptyList())
            _scanModelKey.value = runCatching { app.settingsStore.scanModelChoice() }.getOrDefault("")
            _scanModelLabel.value = runCatching { app.scanModelLabelOnce() }.getOrDefault("跟随设置")
        }
    }

    /** 标记某条识别结果不对（写一条本地反馈，供「识别反馈」页汇总） */
    fun markWrong(item: ScanItem, reason: String) {
        viewModelScope.launch {
            runCatching {
                repo.scanFeedbackDao.insert(
                    ScanFeedbackEntity(
                        date = DateUtils.today(),
                        recognizedName = item.name.trim(),
                        // 当时命中的库内条目，用来区分「库里没有」还是「认错了条目」
                        matchedName = if (item.source == NutritionSource.DB) item.matchedVia else null,
                        source = item.source.name,
                        reason = reason,
                        model = _lastModelUsed.value,
                        createdAt = DateUtils.nowMillis()
                    )
                )
            }
        }
    }

    /** 切换识别模型；传空字符串 = 回到「跟随设置」 */
    fun chooseScanModel(storageKey: String) {
        viewModelScope.launch {
            app.settingsStore.setScanModelChoice(storageKey)
            refreshScanModels()
        }
    }

    /** 拍“成分表”校正某条识别食物时的忙碌与提示 */
    private val _labelBusy = MutableStateFlow<Long?>(null)
    val labelBusy: StateFlow<Long?> = _labelBusy.asStateFlow()
    private val _labelNotice = MutableStateFlow<String?>(null)
    val labelNotice: StateFlow<String?> = _labelNotice.asStateFlow()
    fun clearLabelNotice() { _labelNotice.value = null }

    private val _foodTips = MutableStateFlow(ScanFoodTipsState())
    internal val foodTips: StateFlow<ScanFoodTipsState> = _foodTips.asStateFlow()
    private val foodTipsCache = linkedMapOf<String, List<ScanFoodTip>>()

    init {
        viewModelScope.launch {
            _items.collect { rows ->
                rows.mapNotNull { it.booheeCode }.distinct().forEach { requestExtraNutrients(it) }
            }
        }
        viewModelScope.launch {
            combine(_items, _busy) { rows, processing -> rows to processing }
                .distinctUntilChangedBy { (rows, processing) -> foodTipsKey(rows) to processing }
                .collectLatest { (rows, processing) ->
                    val key = foodTipsKey(rows)
                    if (key.isEmpty()) { _foodTips.value = ScanFoodTipsState(); return@collectLatest }
                    val fallback = localMealFoodTips(rows)
                    val cached = foodTipsCache[key]
                    _foodTips.value = ScanFoodTipsState(key, cached ?: fallback)
                    // Publish useful local advice immediately; generate once nutrition enrichment settles.
                    if (processing || cached != null) return@collectLatest
                    delay(600)
                    val cfg = if (tipsGeneratorOverride == null) app.aiClientConfigOnce().let {
                        if (it.isConfigured) it else app.scanClientConfigOnce()
                    } else null
                    if (tipsGeneratorOverride == null && cfg?.isConfigured != true) return@collectLatest
                    _foodTips.value = ScanFoodTipsState(key, fallback, generating = true)
                    try {
                        val raw = kotlinx.coroutines.withTimeoutOrNull(15_000L) {
                            if (tipsGeneratorOverride != null) tipsGeneratorOverride.invoke(rows)
                            else OpenAiClient(cfg!!.apiKey, cfg.baseUrl, cfg.model)
                                .completeText(ScanFoodTipsAi.prompt(rows), 650).getOrNull()
                        }
                        if (foodTipsKey(_items.value) != key) return@collectLatest
                        val parsed = raw?.let { ScanFoodTipsAi.parse(it, rows) } ?: fallback
                        // Cache only successful generation; never label fallback copy as AI output.
                        if (parsed.any { it.fromAi }) {
                            if (foodTipsCache.size >= 12) foodTipsCache.remove(foodTipsCache.keys.first())
                            foodTipsCache[key] = parsed
                        }
                        _foodTips.value = ScanFoodTipsState(key, parsed)
                    } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                    catch (_: Exception) {
                        if (foodTipsKey(_items.value) == key) _foodTips.value = ScanFoodTipsState(key, fallback)
                    }
                }
        }
    }

    /** 识别后的本地饮食参考 + 可选 AI 点评 */
    private val _advice = MutableStateFlow<String?>(null)
    val advice: StateFlow<String?> = _advice.asStateFlow()
    private val _aiText = MutableStateFlow<String?>(null)
    val aiText: StateFlow<String?> = _aiText.asStateFlow()
    private val _aiBusy = MutableStateFlow(false)
    val aiBusy: StateFlow<Boolean> = _aiBusy.asStateFlow()
    private var adviceJob: Job? = null

    /** 结果变化后刷新本地参考（防抖 200ms） */
    fun refreshAdvice() {
        adviceJob?.cancel()
        adviceJob = viewModelScope.launch {
            delay(200)
            val itemsNow = _items.value
            if (itemsNow.isEmpty()) { _advice.value = null; return@launch }
            val meal = itemsNow.filter { it.grams > 0f }.sumOf { it.kcal.toDouble() }.toFloat()
            val today = DateUtils.today()
            val soFar = repo.foodRecordDao.byRange(today, today).sumOf { it.kcal.toDouble() }.toFloat()
            val target = dailyTargetNow()
            _advice.value = buildLocalAdvice(meal, soFar, target)
        }
    }

    fun clearAdvice() {
        _advice.value = null
        _aiText.value = null
    }

    /** AI 一句话点评：这餐偏多/合理/偏少 */
    fun askAiAdvice() {
        if (_aiBusy.value) return
        _aiBusy.value = true
        viewModelScope.launch {
            val cfg = app.aiClientConfigOnce()
            if (!cfg.isConfigured) { _aiBusy.value = false; return@launch }
            val itemsNow = _items.value
            val meal = itemsNow.filter { it.grams > 0f }.sumOf { it.kcal.toDouble() }.toFloat()
            val today = DateUtils.today()
            val soFar = repo.foodRecordDao.byRange(today, today).sumOf { it.kcal.toDouble() }.toFloat()
            val target = dailyTargetNow()
            val foods = itemsNow.filter { it.grams > 0f && it.name.trim().isNotEmpty() }
                .joinToString("、") { "${it.name.trim()}(${it.kcal.toInt()}kcal/${it.grams.toInt()}g)" }
            val prompt = "你是温和、不说教的减脂助手。以下是我这餐识别出的食物与热量：$foods。\n" +
                "这餐合计约 ${meal.toInt()} kcal；今天此前已记录 ${soFar.toInt()} kcal；全天目标 ${(target?.toInt() ?: 0)} kcal。\n" +
                "用不超过35个字点评这餐偏多/合理/偏少，并给一条能执行的小建议；不要用感叹号堆砌、不要列数字清单。"
            val res = OpenAiClient(cfg.apiKey, cfg.baseUrl, cfg.model).completeText(prompt)
            _aiBusy.value = false
            _aiText.value = res.getOrNull()?.trim()?.takeIf { it.isNotEmpty() }
                ?: "AI 暂时没回话 · 以上面参考为准"
        }
    }

    /** 今日目标摄入。走统一口径（`util/DailyEnergy.kt`），和首页/饮食页同一个数 */
    private suspend fun dailyTargetNow(): Float? {
        val e = container.energy.once(DateUtils.today())
        return e.targetIntake.takeIf { e.ready && it > 0f }
    }

    private fun buildLocalAdvice(meal: Float, soFar: Float, target: Float?): String {
        val after = meal + soFar
        val base = "这餐合计约 ${meal.toInt()} kcal；今日此前已记录 ${soFar.toInt()} kcal，合计约 ${after.toInt()} kcal。"
        val t = target ?: return base + "填写档案后可给出全天建议"
        val pct = if (t > 0f) (after / t * 100).toInt() else 0
        val tip = "这是当前记录的估算，单餐热量不能代表饮食质量，请结合全天餐食与个人情况查看。"
        return "$base 占全天目标 $pct%。$tip"
    }

    private var relookupJob: Job? = null
    private var nextId = 0L

    /** 用户常用份量（归一化食物名 → 克数）。识别时读一次，整批结果共用。 */
    @Volatile
    private var habits: Map<String, Float> = emptyMap()

    private suspend fun loadHabitsOnce() {
        if (habits.isNotEmpty()) return
        habits = runCatching {
            PortionHabit.learn(repo.foodRecordDao.recentPortions(PortionHabit.PORTION_LIMIT))
        }.getOrDefault(emptyMap())
    }

    fun recognize(base64Jpeg: String) {
        if (_busy.value || !photoScanEnabled.value) return
        val task = photoGate.current
        val attempt = ++recognitionAttempt
        // 新的一次识别 = 旧结果作废。preparePhoto 走的是 resetPhoto 那条路已经清过了，
        // 但错误页上的「重试」直接调 recognize（图没换），这里不清的话，
        // 上一轮那份已经过期的识别结果会跟新的进度条同时挂在屏幕上。
        _items.value = emptyList()
        _busy.value = true; _problem.value = null
        if (lastJpegBase64 != base64Jpeg) {
            lastJpegBase64 = base64Jpeg
            stickerRegions = emptyList()
            savedImage = null
            _sticker.value = null
            _cutoutSubject.value = null
            makeSticker(base64Jpeg, preview = null)
        }
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            try {
                if (!app.settingsStore.photoScan.first()) return@launch
                loadHabitsOnce()
                _lastModelUsed.value = app.scanClientConfigOnce().model.ifBlank { OpenAiVisionClient.DEFAULT_MODEL }
                val tScan = System.currentTimeMillis()
                val result = AiRetry.withRetry(onRetry = { _, _ ->
                    if (photoGate.accepts(task) && recognitionAttempt == attempt) {
                        _retryNotice.value = "等待重试"
                    }
                }) {
                    if (photoGate.accepts(task) && recognitionAttempt == attempt) _retryNotice.value = null
                    scanner.recognize(base64Jpeg)
                }
                val tScanDone = System.currentTimeMillis()
                if (!photoGate.accepts(task) || recognitionAttempt != attempt) return@launch
                result.fold(onSuccess = { list ->
                    if (cutoutOverride == null) {
                        val regions = list.mapNotNull { it.photoRegion }.filter { it.isValid() }.distinct().take(12)
                        if (regions.isNotEmpty() && regions != stickerRegions) {
                            stickerRegions = regions
                            val originalJob = stickerJob
                            val originalToken = stickerToken
                            guidedStickerJob?.cancel()
                            guidedStickerJob = viewModelScope.launch {
                                originalJob?.join()
                                if (!photoGate.accepts(task) || originalToken != stickerToken || recognitionAttempt != attempt) return@launch
                                val subject = _cutoutSubject.value
                                if (Cutout.shouldRefineWithRegions(regions, subject)) {
                                    makeSticker(base64Jpeg, regions = regions, fallbackToWholePhoto = subject == null)
                                }
                            }
                        }
                    }
                    val tNutri = System.currentTimeMillis()
                    val drafts = buildDrafts(list, onEnriched = { row ->
                        if (photoGate.accepts(task) && recognitionAttempt == attempt) {
                            _items.update { current -> current.map {
                                if (it.id == row.id) mergeScanNutrition(it, row) else it
                            } }
                        }
                    }) { initial ->
                        if (photoGate.accepts(task) && recognitionAttempt == attempt) _items.value = initial
                    }
                    // 分阶段真实耗时。⚠️ 必须和「同一张照片 + 同一个模型」一起对比，
                    // 换个模型再比数字是没有意义的（模型推理时间本来就是链路里最大的一段）
                    ScanTiming.pipeline(
                        model = _lastModelUsed.value.orEmpty(),
                        imageMs = lastImageMs,
                        aiMs = tScanDone - tScan,
                        nutritionMs = System.currentTimeMillis() - tNutri,
                        totalMs = lastImageMs + (tScanDone - tScan),
                        itemCount = drafts.size
                    )
                    if (photoGate.accepts(task) && recognitionAttempt == attempt) {
                        // Enrichment must preserve edits, removals and saves made while it ran.
                        val enriched = drafts.associateBy { it.id }
                        _items.update { current -> current.map { row ->
                            enriched[row.id]?.let { mergeScanNutrition(row, it) } ?: row
                        } }
                        if (drafts.isEmpty()) _problem.value = ScanProblem.NothingFound
                    }
                }, onFailure = { e ->
                    _problem.value = if (e is MalformedModelOutputException) ScanProblem.Malformed
                        else ScanProblem.Service(ScanFailure.classify(e, _lastModelUsed.value))
                })
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) {
                if (photoGate.accepts(task) && recognitionAttempt == attempt && _items.value.isEmpty())
                    _problem.value = ScanProblem.Service(ScanFailure.classify(e, _lastModelUsed.value))
            }
            finally { if (photoGate.accepts(task) && recognitionAttempt == attempt) { _busy.value = false; _retryNotice.value = null } }
        }
    }

    /** Resolve each recognized name once before showing values the user can save. */
    private suspend fun buildDrafts(
        foods: List<ScannedFood>,
        onEnriched: (ScanItem) -> Unit,
        onInitial: (List<ScanItem>) -> Unit
    ): List<ScanItem> {
        val names = foods.map { it.name }.distinct()
        val byName = if (nutritionEngine.booheeEnabled()) coroutineScope {
            names.map { name -> async {
                name to kotlinx.coroutines.withTimeoutOrNull(3_500L) { nutritionEngine.lookupBoohee(name) }
            } }.awaitAll().toMap()
        } else emptyMap()
        val initial = foods.map { food -> toDraft(food, byName[food.name] ?: nutritionDb.lookup(food.name)) }
        onInitial(initial)
        // Existing local or model nutrition can be shown immediately. Only fill real gaps.
        val missNames = foods.filterIndexed { i, _ -> !initial[i].hasNutrition }
            .map { it.name }.distinct()
        val remote: Map<String, UnifiedNutritionEngine.Resolved> =
            if (missNames.isEmpty()) emptyMap()
            else coroutineScope {
                missNames.map { n -> async {
                    val resolved = kotlinx.coroutines.withTimeoutOrNull(4_000L) { nutritionEngine.resolve(n, tryBoohee = false) }
                    resolved?.entry?.let { entry ->
                        initial.filter { it.name == n }.forEach { row -> onEnriched(withResolvedNutrition(row, entry)) }
                    }
                    n to resolved
                } }.awaitAll().mapNotNull { (name, value) -> value?.let { name to it } }.toMap()
            }
        val enriched = initial.map { row ->
            val entry = remote[row.name]?.entry ?: return@map row
            withResolvedNutrition(row, entry)
        }
        return fillMissingNutrition(enriched, onEnriched)
    }

    private fun withResolvedNutrition(row: ScanItem, entry: NutritionEntry): ScanItem {
        val cooked = scanCookingNutrition(entry, row.name, row.cookingEvidence)
        return row.copy(
            dbPer100 = cooked.nutrition,
            appliedCooking = cooked.added,
            servingGrams = entry.servingGrams.takeIf { it > 0f } ?: row.servingGrams,
            servingLabel = entry.servingLabel.takeIf { it.isNotBlank() } ?: row.servingLabel,
            brandEstimate = entry.estimatedFromBrand,
            matchedVia = entry.name.takeIf { NutritionNormalizer.normalize(it) != NutritionNormalizer.normalize(row.name) },
            entrySource = entry.source,
            booheeCode = entry.booheeCode,
            suggestions = emptyList()
        )
    }

    /**
     * 识别出来了、但两条路都没拿到营养的那几条，补一次 AI 估算。
     *
     * ## 为什么必须有这一步
     *
     * 视觉提示词**故意允许模型不给营养**（「没把握就别写，绝不编造」），
     * 而本地库只有 1181 条中文菜。两条都落空时，条目就只剩名字和克数 ——
     * 用户看到的是「营养数据缺失 · 确认加入(0)」，第一反应是「识别坏了」。
     * 这一步把那种情况接住。
     *
     * ## 为什么用文本模型再问一次，而不是把图片重发一遍
     *
     * 这一步只问「炸鸡排每 100 克大概多少」，**和那张照片已经无关**。
     * 重发图片更慢、更贵，而且视觉模型刚才正是在这个问题上没把握 —— 再问一次多半还是没把握。
     *
     * ## 估算不出来就**保持为空**
     *
     * [FoodEstimate.parse] 在模型答不出时会返回 null，这里就原样留着空。
     * 绝不用 0 去填：0 会被下游当成「这个食物没有热量」，那是比空缺更坏的错。
     */
    private suspend fun fillMissingNutrition(items: List<ScanItem>, onEnriched: (ScanItem) -> Unit): List<ScanItem> {
        val needs = items.filter { !it.hasNutrition && it.name.isNotBlank() }
        if (needs.isEmpty()) return items
        val cfg = app.aiClientConfigOnce()
        if (!cfg.isConfigured) return items

        val estimates: Map<Long, com.healthdiary.app.data.ai.FoodEstimate.Value> = coroutineScope {
            needs.map { item ->
                async {
                    val v = kotlinx.coroutines.withTimeoutOrNull(6_000L) {
                        OpenAiClient(cfg.apiKey, cfg.baseUrl, cfg.model)
                            .completeText(
                                com.healthdiary.app.data.ai.FoodEstimate.prompt(item.name),
                                ESTIMATE_TOKENS
                            )
                            .getOrNull()
                            ?.let(com.healthdiary.app.data.ai.FoodEstimate::parse)
                    }
                    onEnriched(item.copy(
                        aiPer100 = v?.let { Per100g(it.kcalPer100g, it.proteinPer100g, it.carbPer100g, it.fatPer100g) },
                        estimateTried = true
                    ))
                    item.id to v
                }
            }.mapNotNull { d ->
                val (id, v) = d.await()
                if (v == null) null else id to v
            }
        }.toMap()

        // 注意：这里**不能**在 estimates 为空时提前 return ——
        // 那样一个条目都不会被标成 estimateTried，界面又会退回到「不知道 AI 试没试」
        val needIds = needs.map { it.id }.toSet()
        return items.map { cur ->
            if (cur.id !in needIds) return@map cur
            val v = estimates[cur.id]
            // ⚠️ 只补**仍然是空的**那些。用户在等这几秒里可能已经手改了名字或营养，
            // 那份迟到的估算必须丢掉 —— 否则会把用户刚填进去的数字盖掉。
            // 这和「旧请求覆盖新结果」是同一类坑。
            if (v == null || cur.hasNutrition || cur.name.isBlank()) {
                // 估不出来也记一笔，界面据此说「AI 也估不出这条」而不是一句无法分辨的「缺失」
                if (cur.hasNutrition) cur else cur.copy(estimateTried = true)
            } else {
                cur.copy(
                    aiPer100 = Per100g(v.kcalPer100g, v.proteinPer100g, v.carbPer100g, v.fatPer100g),
                    estimateTried = true
                )
            }
        }
    }

    private suspend fun toDraft(food: ScannedFood, db: NutritionEntry?): ScanItem {
        val cooked = db?.let { scanCookingNutrition(it, food.name, food.cooking) }
        // 库里有份量就用库的（权威）；否则退回模型给的份量描述；都没有就按 100g
        val servingGrams = db?.servingGrams?.takeIf { it > 0f } ?: food.servingGrams
        val servingLabel = db?.servingLabel?.takeIf { it.isNotBlank() } ?: food.servingLabel
        val habitGrams = PortionHabit.gramsFor(habits, food.name)
        // 模型没给克数时的默认值，按可信度排序：
        // ① 库里的「1 份」（品牌/套餐，权威）② 你自己的常吃份量 ③ 留 0 让用户填
        val grams = if (food.gramsEstimate > 0f) {
            food.gramsEstimate
        } else {
            servingGrams ?: habitGrams ?: 0f
        }
        return ScanItem(
            id = nextId++,
            name = food.name,
            grams = grams,
            gramsMin = food.gramsMin,
            gramsMax = food.gramsMax,
            confidence = food.confidence,
            category = food.category,
            note = food.note,
            dbPer100 = cooked?.nutrition,
            aiPer100 = food.per100g,
            servingGrams = servingGrams,
            servingLabel = servingLabel,
            brandEstimate = db?.estimatedFromBrand == true,
            // 只有库没命中才有推荐的意义（命中了直接用库值，不需要替代品）
            suggestions = if (db == null) {
                nutritionDb.suggest(food.name, food.per100g?.kcal, food.category)
            } else {
                emptyList()
            },
            matchedVia = db?.name?.takeIf {
                NutritionNormalizer.normalize(it) != NutritionNormalizer.normalize(food.name)
            },
            // Local references and recipe estimates have different reliability: show their actual source too.
            entrySource = db?.source,
            booheeCode = db?.booheeCode,
            habitGrams = habitGrams,
            aiGrams = food.gramsEstimate.takeIf { it > 0f },
            sizeHint = food.sizeHint,
            cookingEvidence = food.cooking,
            appliedCooking = cooked?.added
        )
    }

    fun clearItems() {
        _items.value = emptyList()
    }

    fun onNameChanged(id: Long, newName: String) {
        // 改名意味着这道菜换了一样东西：之前手改的每100g 不再适用，交还给营养库。
        // 判据必须在改名**之前**取，改完再比就恒等了。
        val oldName = _items.value.find { it.id == id }?.name?.trim()
        val changed = oldName != null && oldName != newName.trim()
        updateItem(id) { if (changed) it.copy(name = newName, macrosEdited = false,
            dbPer100 = null, aiPer100 = null, matchedVia = null, entrySource = null, booheeCode = null,
            brandEstimate = false, suggestions = emptyList(), estimateTried = false,
            servingGrams = null, servingLabel = null, cookingEvidence = null, appliedCooking = null)
            else it.copy(name = newName) }
        scheduleLookup(id, newName)
    }

    fun onGramsChanged(id: Long, grams: Float) {
        updateItem(id) { it.withPortionGrams(grams) }
    }

    /** 价格（元），选填；null = 未填，写入时不会在开销页留下一条空明细 */
    fun onPriceChanged(id: Long, price: Double?) {
        updateItem(id) { it.copy(price = price?.takeIf { p -> p > 0.0 }) }
    }

    fun removeItem(id: Long) {
        _items.update { list -> list.filterNot { it.id == id } }
    }

    /**
     * 对某条识别结果：再拍一次它的营养成分表 → 用该表数值校正这条的每100g，
     * 同时按当前食物名写入覆盖表（以后识别同名自动用校正值）。
     */
    fun applyLabelToItem(itemId: Long, base64Jpeg: String) {
        if (_labelBusy.value != null) return
        _labelBusy.value = itemId
        viewModelScope.launch {
            val cfg = app.aiClientConfigOnce()
            val res = if (!cfg.isConfigured) {
                Result.failure(Exception("AI 未配置"))
            } else {
                OpenAiVisionClient(cfg.apiKey, cfg.baseUrl, cfg.model)
                    .completeVision(FoodLabelScan.prompt(), base64Jpeg)
            }
            _labelBusy.value = null
            res.fold(
                onSuccess = { text ->
                    val v = FoodLabelScan.parse(text)
                    if (v.hasEnergy) {
                        val kcal = v.kcalPer100g!!
                        val p = v.proteinPer100g ?: 0f
                        val c = v.carbPer100g ?: 0f
                        val f = v.fatPer100g ?: 0f
                        updateItem(itemId) {
                            it.copy(dbPer100 = Per100g(kcal, p, c, f), appliedCooking = null,
                                macrosEdited = true, entrySource = "成分表录入", matchedVia = null, booheeCode = null)
                        }
                        val cur = _items.value.find { it.id == itemId }
                        val nm = cur?.name?.trim()
                        if (!nm.isNullOrEmpty()) {
                            repo.foodOverrideDao.upsert(
                                FoodOverrideEntity(
                                    name = NutritionNormalizer.normalize(nm),
                                    displayName = nm,
                                    kcalPer100g = kcal,
                                    proteinPer100g = p,
                                    carbPer100g = c,
                                    fatPer100g = f,
                                    source = "成分表录入"
                                )
                            )
                        }
                        _labelNotice.value = "已用成分表数值校正这条，并记住“$nm”"
                    } else {
                        _labelNotice.value = "没从图里读出成分表数值，请拍更清晰的营养成分表"
                    }
                },
                onFailure = { e -> _labelNotice.value = "识别失败：${e.message.orEmpty().take(160)}" }
            )
        }
    }

    /** 弹窗手动添加：可来自食物库条目（带准确营养）或自定义名称+手动填每100g营养 */
    fun addManualFood(
        name: String,
        grams: Float,
        food: FoodEntity?,
        kcal100: Float? = null,
        protein100: Float? = null,
        carb100: Float? = null,
        fat100: Float? = null,
        entrySource: String? = null,
        booheeCode: String? = null
    ) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val db = food?.let { Per100g(it.kcalPer100g, it.proteinPer100g, it.carbPer100g, it.fatPer100g) }
            ?: if (kcal100 != null || protein100 != null || carb100 != null || fat100 != null) {
                Per100g(kcal100 ?: 0f, protein100 ?: 0f, carb100 ?: 0f, fat100 ?: 0f)
            } else null
        _items.update { list ->
            list + ScanItem(id = nextId++, name = trimmed, grams = grams.coerceIn(0f, 3000f), dbPer100 = db,
                entrySource = entrySource?.takeIf { it.isNotBlank() }, booheeCode = booheeCode)
        }
    }

    /** 手动修正某条的每100g营养（非库内/识别不准时用） */
    fun setItemMacros(id: Long, kcal100: Float, protein100: Float, carb100: Float, fat100: Float) {
        updateItem(id) {
            it.copy(
                dbPer100 = Per100g(
                    kcal100.coerceAtLeast(0f),
                    protein100.coerceAtLeast(0f),
                    carb100.coerceAtLeast(0f),
                    fat100.coerceAtLeast(0f)
                ),
                macrosEdited = true,
                booheeCode = null,
                appliedCooking = null
            )
        }
    }

    fun applyOfficialNutrition(id: Long, entry: NutritionEntry) {
        require(entry.source.startsWith(com.healthdiary.app.data.nutrition.SOURCE_CN_PLATFORM))
        updateItem(id) { row ->
            row.copy(dbPer100 = Per100g(entry.kcalPer100g, entry.proteinPer100g, entry.carbPer100g, entry.fatPer100g),
                entrySource = entry.source, matchedVia = entry.name.takeIf { it != row.name }, booheeCode = null,
                brandEstimate = false, macrosEdited = true, appliedCooking = null)
        }
    }

    private fun updateItem(id: Long, transform: (ScanItem) -> ScanItem) {
        _items.update { list -> list.map { if (it.id == id) transform(it) else it } }
    }

    /** 改名称后防抖重查营养（300ms），来源徽标与数值即时联动 */
    private fun scheduleLookup(id: Long, rawName: String) {
        relookupJob?.cancel()
        val name = rawName.trim()
        relookupJob = viewModelScope.launch {
            delay(300)
            val resolved = if (name.isNotEmpty()) nutritionEngine.resolve(name) else null
            val db = resolved?.entry
            val cur = _items.value.find { it.id == id } ?: return@launch
            if (cur.name != name) return@launch
            // 改名后推荐也要跟着刷新：换了名字，原来的相近项就不作数了
            val freshSuggestions = if (db == null) {
                nutritionDb.suggest(name, cur.aiPer100?.kcal, cur.category)
            } else {
                emptyList()
            }
            val cooked = db?.let { scanCookingNutrition(it, name, cur.cookingEvidence) }
            updateItem(id) {
                if (it.macrosEdited) it else it.copy(
                    dbPer100 = cooked?.nutrition,
                    appliedCooking = cooked?.added,
                    servingGrams = db?.servingGrams?.takeIf { g -> g > 0f } ?: it.servingGrams,
                    servingLabel = db?.servingLabel?.takeIf { s -> s.isNotBlank() } ?: it.servingLabel,
                    suggestions = freshSuggestions,
                    // 库没命中时没有「按谁算的」这回事，只有模糊命中才有
                    matchedVia = db?.name?.takeIf { n ->
                        NutritionNormalizer.normalize(n) != NutritionNormalizer.normalize(name)
                    },
                    // 改了名 → 换了一种食物，上一条的来源徽标必须跟着换。
                    // 不写这一行的话，改了名之后旧来源会一直挂在新食物上
                    entrySource = db?.source,
                    booheeCode = db?.booheeCode
                )
            }
        }
    }

    /** Save all recognized food and its combined nutrition as one meal. */
    private val confirmMutex = kotlinx.coroutines.sync.Mutex()
    suspend fun confirm(mealType: String, date: String, thumbPath: String?): Int {
        if (!confirmMutex.tryLock()) return 0
        try {
            val valid = _items.value.filter { it.grams > 0f && it.name.isNotBlank() }
            val hasPhoto = _photo.value != null
            val plan = planPhotoMealSave(valid, hasPhoto, combine = true)
            val accepted = plan.items
            val requests = accepted.mapNotNull { it.booheeCode }.distinct()
                .associateWith(::requestExtraNutrients)
            val records = accepted.map { item ->
                val nutrients = item.booheeCode?.let { requests[it]?.await() }
                FoodRecordEntity(date = date, mealType = mealType, foodName = item.name.trim(),
                    portionReferenceGrams = item.portionReferenceGrams.takeIf { it>0f && it.isFinite() },
                    grams = item.grams, kcal = item.kcal, protein = item.protein,
                    carb = item.carb, fat = item.fat, price = item.price,
                    expenseCategory = item.price?.let { defaultExpenseCategory(mealType) },
                    imagePath = thumbPath.takeIf { plan.usePhotoOnRecord }, booheeCode = item.booheeCode,
                    booheeNutrientsJson = nutrients?.encodeBooheeNutrients())
            }
            if (records.isEmpty()) return 0
            repo.recordScanMeal(records, accepted.mapIndexedNotNull { i, item -> if (item.favorite) i else null }.toSet(),
                thumbPath?.let { com.healthdiary.app.data.entity.DayCardEntity(date = date, imagePath = it, createdAt = System.currentTimeMillis()) },
                photoCategories = accepted.map { it.category })
            _items.value = emptyList()
            return records.size
        } finally { confirmMutex.unlock() }
    }

}
