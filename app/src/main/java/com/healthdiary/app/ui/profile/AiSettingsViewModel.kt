package com.healthdiary.app.ui.profile

import android.graphics.Bitmap
import android.util.Base64
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.BuildConfig
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.ai.AiProviderPreset
import com.healthdiary.app.data.ai.AiProviders
import com.healthdiary.app.data.ai.AiRetry
import com.healthdiary.app.ui.components.EaseToast
import com.healthdiary.app.data.ai.OpenAiClient
import com.healthdiary.app.data.ai.OpenAiVisionClient
import com.healthdiary.app.data.foodscan.ScanFailure
import com.healthdiary.app.data.vision.VolcVisionClient
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** 某服务商的 Key 保存状态（用于“已存 Key”列表展示） */
data class ProviderKeyState(
    val id: String,
    val label: String,
    val keyTail: String?          // 形如 sk-…abcd；null=未存
)

/**
 * 「设置 → AI 服务」VM：
 * - Key 明文存本机 DataStore，并**按服务商分别记忆**；切换服务商自动带回该家 Key（同一家再点不会误清）。
 * - 首次进入会把已填的“当前 Key”迁到所属服务商名下，避免切一下就不见。
 * - 输入只允许 ASCII 可打印（防 vivo 安全键盘/输入法混入中文导致 Authorization 报错）。
 */
class AiSettingsViewModel(container: AppContainer) : ViewModel() {
    private val settings = container.settingsStore

    private val _provider = MutableStateFlow("")
    val provider: StateFlow<String> = _provider.asStateFlow()

    private val _apiKey = MutableStateFlow("")
    val apiKey: StateFlow<String> = _apiKey.asStateFlow()

    private val _baseUrl = MutableStateFlow("")
    val baseUrl: StateFlow<String> = _baseUrl.asStateFlow()

    private val _model = MutableStateFlow("")
    val model: StateFlow<String> = _model.asStateFlow()

    private val _testing = MutableStateFlow(false)
    val testing: StateFlow<Boolean> = _testing.asStateFlow()

    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()

    /** 各家已保存的 Key */
    private val keysMap = HashMap<String, String>()

    // ---- 云端抠图（火山引擎视觉智能）配置 ----

    private val _cutoutAk = MutableStateFlow("")
    val cutoutAk: StateFlow<String> = _cutoutAk.asStateFlow()

    private val _cutoutSk = MutableStateFlow("")
    val cutoutSk: StateFlow<String> = _cutoutSk.asStateFlow()

    private val _cutoutReqKey = MutableStateFlow(VolcVisionClient.DEFAULT_REQ_KEY)
    val cutoutReqKey: StateFlow<String> = _cutoutReqKey.asStateFlow()

    private val _cutoutTesting = MutableStateFlow(false)
    val cutoutTesting: StateFlow<Boolean> = _cutoutTesting.asStateFlow()

    /** 云端分割开关：开=优先云端（失败回退本地），关=始终本地模型。改动立即落库生效 */
    private val _cutoutCloudFirst = MutableStateFlow(false)
    val cutoutCloudFirst: StateFlow<Boolean> = _cutoutCloudFirst.asStateFlow()

    /** “已存 Key”一览（标注服务商与 Key 尾号） */
    private val _savedKeys = MutableStateFlow<List<ProviderKeyState>>(emptyList())
    val savedKeys: StateFlow<List<ProviderKeyState>> = _savedKeys.asStateFlow()

    init {
        viewModelScope.launch {
            val p = settings.aiRuntimePrefs()
            keysMap.putAll(settings.aiKeysMap())
            // 迁移：当前已在用的 Key，挂到所属服务商名下（老用户之前只存了单份）
            if (p.provider.isNotBlank() && p.apiKey.isNotBlank() && keysMap[p.provider].isNullOrBlank()) {
                keysMap[p.provider] = p.apiKey
                settings.setAiKeyForProvider(p.provider, p.apiKey)
            }
            _provider.value = p.provider
            _apiKey.value = sanitizeKey(p.apiKey)
            _baseUrl.value = p.baseUrl
            _model.value = p.model
            if (AiProviders.removedPreset(p.provider, p.model)) {
                _notice.value = "当前模型已移出预设 · 请重新选择模型"
            }
            rebuildSavedKeys()

            val c = settings.cutoutPrefs()
            _cutoutAk.value = sanitizeKey(c.accessKey)
            _cutoutSk.value = sanitizeKey(c.secretKey)
            _cutoutReqKey.value = c.reqKey.ifBlank { VolcVisionClient.DEFAULT_REQ_KEY }
            _cutoutCloudFirst.value = c.cloudFirst
        }
    }

    /** 开关不跟「保存」按钮走，拨动即生效，免得多一步且语义更直观 */
    fun setCutoutCloudFirst(enabled: Boolean) {
        _cutoutCloudFirst.value = enabled
        viewModelScope.launch { settings.setCutoutCloudFirst(enabled) }
    }

    fun setCutoutAk(v: String) { _cutoutAk.value = sanitizeKey(v) }
    fun setCutoutSk(v: String) { _cutoutSk.value = sanitizeKey(v) }
    fun setCutoutReqKey(v: String) { _cutoutReqKey.value = v }

    fun saveCutout() {
        viewModelScope.launch {
            settings.setCutoutConfig(
                accessKey = _cutoutAk.value,
                secretKey = _cutoutSk.value,
                reqKey = _cutoutReqKey.value
            )
            // 纯成功回执走底部胶囊；`notice` 只留给**需要读完的诊断**（测试连接的失败详情）
            EaseToast.showSuccess("已保存")
        }
    }

    /** 用一张内置的测试位图验证 AK/SK 与签名是否正确（能跑通说明整条链路可用） */
    fun testCutout() {
        if (!_cutoutTesting.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                val config = VolcVisionClient.Config(
                    accessKey = _cutoutAk.value,
                    secretKey = _cutoutSk.value,
                    reqKey = _cutoutReqKey.value.ifBlank { VolcVisionClient.DEFAULT_REQ_KEY }
                )
                if (!config.isConfigured) {
                    _notice.value = "请先填写 AccessKey 与 SecretKey"
                    return@launch
                }
                val probe = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888).apply {
                    eraseColor(0xFFEEEEEE.toInt())
                    // 画一个色块当作"被摄物体"，保证接口有东西可分割
                    for (y in 80 until 176) for (x in 80 until 176) setPixel(x, y, 0xFFCC5522.toInt())
                }
                val r = try { VolcVisionClient.testConnection(config, probe) } finally { probe.recycle() }
                _notice.value = r.fold(
                    onSuccess = { it },
                    onFailure = { "抠图服务连接失败：${it.message.orEmpty().take(160)}" }
                )
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _notice.value = "测试失败，请检查网络和服务配置后重试"
            } finally {
                _cutoutTesting.value = false
            }
        }
    }

    private fun sanitizeKey(raw: String): String =
        raw.filter { it.code in 0x21..0x7E }   // 仅 ASCII 可打印（不含空格/中文）

    fun setApiKey(v: String) { _apiKey.value = sanitizeKey(v) }
    fun setBaseUrl(v: String) { _baseUrl.value = v }
    fun setModel(v: String) { _model.value = v }

    /** 选中服务商：填 Base/模型；自动带回该家保存过的 Key。同一家再点不清 Key */
    fun applyPreset(preset: AiProviderPreset) {
        _baseUrl.value = preset.baseUrl
        _model.value = preset.suggestedModel
        val sameProvider = preset.id == _provider.value
        if (sameProvider && _apiKey.value.isNotEmpty()) {
            // 已是同一家且手上有 Key：保留，避免误清
        } else {
            _apiKey.value = keysMap[preset.id] ?: ""
        }
        _provider.value = preset.id
    }

    /** 点“模型推荐”里的某个模型：填入模型框 */
    fun chooseModel(modelId: String) {
        if (modelId.isNotBlank()) _model.value = modelId
    }

    fun save() {
        viewModelScope.launch {
            val key = sanitizeKey(_apiKey.value)
            val provider = _provider.value
            settings.setAiRuntime(provider = provider, apiKey = key, baseUrl = _baseUrl.value, model = _model.value)
            if (provider != "custom") {
                keysMap[provider] = key
                settings.setAiKeyForProvider(provider, key)
            }
            _apiKey.value = key
            rebuildSavedKeys()
            EaseToast.showSuccess("已保存")
        }
    }

    fun clearNotice() { _notice.value = null; _offerChangeModel.value = false }

    private fun rebuildSavedKeys() {
        _savedKeys.value = AiProviders.list
            .filter { it.id != "custom" }
            .map { preset ->
                val k = keysMap[preset.id]
                ProviderKeyState(
                    id = preset.id,
                    label = preset.label,
                    keyTail = k?.takeIf { it.isNotEmpty() }?.let { "…${it.takeLast(4)}" }
                )
            }
    }

    /**
     * 这次测试是不是**因为模型本身**失败（不存在 / 无权限 / 不吃图）。
     *
     * 为 true 时设置页把提示做成「更换模型 / 知道了」两个按钮 ——
     * 用户看到「当前模型暂不可用」之后，下一步该点的就是换模型，
     * 不该让他自己去满屏找入口。
     */
    private val _offerChangeModel = MutableStateFlow(false)
    val offerChangeModel: StateFlow<Boolean> = _offerChangeModel.asStateFlow()

    fun testConnection() {
        if (!_testing.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                val key = sanitizeKey(_apiKey.value)
                if (key.isEmpty()) {
                    _notice.value = "请先填写 API Key"
                    return@launch
                }
                // Base/模型必须至少由“运行时填写或编译期 BuildConfig”补全其一；
                // 都为空时不偷偷回落硅基流动（否则换别家 Key 只会得到 Model not exist 之类的误导报错）
                val base = _baseUrl.value.trim().ifBlank { BuildConfig.AI_BASE_URL }
                val model = _model.value.trim().ifBlank { BuildConfig.AI_MODEL }
                if (base.isBlank() || model.isBlank()) {
                    _notice.value = "Base URL 与模型名为空：请先点选上方对应的服务商预设（会自动补全），或手动填齐后再测试"
                    return@launch
                }
                val textOnly = AiProviders.knownTextOnly(_provider.value, model)
                // ① 文本通道（免费模型高峰期 429 很常见，先退避重试再判定失败）
                val textClient = OpenAiClient(key, base, model)
                val textResult = AiRetry.withRetry { textClient.completeText("请只回复两个字母：ok") }
                if (textResult.isFailure) {
                    val e = textResult.exceptionOrNull()
                    val f = if (e != null) ScanFailure.classify(e, model) else null
                    // ⚠️ 必须写出**测的是哪个模型**。之前只说「连接失败」，而识别页用的是
                    // 另一个模型 —— 用户测通了却识别失败，完全无从判断是哪儿的问题。
                    // 原因只给一句短标签：服务端原文属于技术信息，不进界面。
                    _notice.value = "当前模型不可用 ✗\n\n原因：" +
                        (f?.shortLabel ?: "识别失败") + "\n测试模型：" + model
                    _offerChangeModel.value = true
                    return@launch
                }

                if (textOnly) {
                    _offerChangeModel.value = false
                    _notice.value = "文字测试通过。当前模型用于文字任务。\n\n测试模型：$model"
                    return@launch
                }

                // ② 图片通道 —— **必须单独测**：一个模型能回文本不代表它吃图片。
                // 以前只测文本，于是「测试连接成功」给人虚假的安全感，装到识别页却一直失败。
                val visionClient = OpenAiVisionClient(key, base, model)
                val visionResult = AiRetry.withRetry {
                    visionClient.completeVision(
                        promptText = "这张图片是什么颜色？只回复一个词。",
                        base64Jpeg = tinyJpegBase64(),
                        maxTokens = 64
                    )
                }
                // 三件事分开说：能连上服务商 ≠ 这个模型能用 ≠ 这个模型能吃图。
                // 原来只有「成功/失败」两种结局，前两件事从来没被单独确认过 ——
                // 用户看到「成功」以为万事俱备，其实只是文本通道通了。
                _notice.value = visionResult.fold(
                    onSuccess = {
                        _offerChangeModel.value = false
                        "文字和图片测试均通过。\n\n测试模型：$model"
                    },
                    onFailure = { e ->
                        // 能走到这一步说明文本通道已经通了，所以前两项是**已验证**的，如实标 ✓
                        _offerChangeModel.value = true
                        val reason = ScanFailure.classify(e, model).shortLabel
                        "文字测试通过。图片测试未通过。\n原因：$reason\n\n测试模型：$model"
                    }
                )
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _notice.value = "测试失败，请检查网络和服务配置后重试"
            } finally {
                _testing.value = false
            }
        }
    }

    /**
     * 生成一张极小的 JPEG 用于探测图片通道。
     * 用 64×64 纯白而不是 1×1：部分服务商会拒收过小的图，那样测出来的失败是假阳性。
     */
    private fun tinyJpegBase64(): String {
        val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(android.graphics.Color.WHITE)
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 80, out)
        bmp.recycle()
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }
}
