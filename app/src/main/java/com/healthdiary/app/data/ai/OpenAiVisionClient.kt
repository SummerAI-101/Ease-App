package com.healthdiary.app.data.ai

import android.util.Log
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "EaseAI"

internal data class VisionCompletion(val content: String, val finishReason: String)

/**
 * OpenAI 兼容「chat/completions」视觉客户端（图片识别专用，多段 content 携带 base64 图片）。
 * 端点为 {baseUrl}/chat/completions、鉴权 Authorization: Bearer，
 * 配置经 local.properties → BuildConfig 注入（AI_API_KEY/AI_BASE_URL/AI_MODEL，默认硅基流动 + Qwen2.5-VL）。
 *
 * 与文本版 [OpenAiClient] 分开，是因为识别请求体会包含整张图的 base64——
 * 这里刻意**不打印完整请求体/响应体**（避免 Logcat 被刷屏），只打脱敏诊断。
 */
class OpenAiVisionClient(
    private val apiKey: String,
    baseUrl: String,
    model: String
) {

    companion object {
        /** 与 OpenAiClient 同源的默认接入（国内可直连）；换服务商改 local.properties 即可 */
        const val DEFAULT_BASE_URL = "https://api.siliconflow.cn/v1"
        const val DEFAULT_MODEL = "Qwen/Qwen3-VL-8B-Instruct"

        /**
         * 识别输出上限。900 对「一桌十几道菜 + 每道带 nutrition_per_100g」偏紧——
         * 截断后 JSON 不闭合，抽取会整盘失败并伪装成「没认出食物」。
         */
        const val DEFAULT_VISION_TOKENS = 1400
        /** 只识别单个营养成分表，输出很短 */
        const val LABEL_VISION_TOKENS = 600
        // Share DNS, TLS connections and the pool across photos and model switches.
        private val sharedClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .callTimeout(120, TimeUnit.SECONDS)
            .build()
    }

    private val baseUrl = baseUrl.ifBlank { DEFAULT_BASE_URL }
    private val model = model.ifBlank { DEFAULT_MODEL }

    /** 是否配置了 Key；未配置时识别入口应隐藏/停用 */
    val isConfigured: Boolean get() = apiKey.isNotBlank()

    private fun keyMaskedForLog(): String =
        if (apiKey.isBlank()) "EMPTY" else "${apiKey.take(4)}…(len=${apiKey.length})"

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private val client: OkHttpClient get() = sharedClient

    /**
     * 发送一张图片 + 一段文字提示，返回识别出的文本（期望是 JSON）。
     * @param promptText  提示词
     * @param base64Jpeg  图片的 base64（调用方已压成长边 ≤1024 的 JPEG）
     * @param maxTokens   输出上限；多菜识别用默认值，单张成分表可传 [LABEL_VISION_TOKENS]
     */
    suspend fun completeVision(
        promptText: String,
        base64Jpeg: String,
        maxTokens: Int = DEFAULT_VISION_TOKENS
    ): Result<String> = completeVisionWithStatus(promptText, base64Jpeg, maxTokens).map { it.content }

    internal suspend fun completeVisionWithStatus(
        promptText: String,
        base64Jpeg: String,
        maxTokens: Int
    ): Result<VisionCompletion> =
        withContext(Dispatchers.IO) {
            try {
                val content = JSONArray()
                    .put(JSONObject().put("type", "text").put("text", promptText))
                    .put(
                        JSONObject().put("type", "image_url")
                            .put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$base64Jpeg"))
                    )
                val messages = JSONArray().put(
                    JSONObject().put("role", "user").put("content", content)
                )
                val thinking = ThinkingToggle.bodyFor(baseUrl, model)
                fun buildBody(withThinking: Boolean): JSONObject = JSONObject()
                    .put("model", model)
                    .putCompletionOptions(baseUrl, model, maxTokens, temperature = 0.1)
                    .put("messages", messages)
                    .also {
                        if (withThinking && thinking != null) it.put("thinking", thinking)
                        if (disableQwenThinking(baseUrl, model)) it.put("enable_thinking", false)
                    }

                var result = execute(buildBody(withThinking = true), base64Jpeg)
                // 兜底：万一这个模型不接受 thinking 字段（黑名单没覆盖到的新模型），
                // 去掉它重发一次，别让整个识别功能挂掉
                if (result.isFailure && thinking != null && ThinkingToggle.looksRejected(result.exceptionOrNull())) {
                    Log.w(TAG, "[vision] 该模型不接受 thinking 字段，去掉后重试")
                    result = execute(buildBody(withThinking = false), base64Jpeg)
                }
                result
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "[vision] request failed: ${e::class.simpleName}: ${e.message}", e)
                Result.failure(e)
            }
        }

    /** 发一次请求（不含重试）；thinking 是否带由调用方在 body 里决定 */
    private suspend fun execute(body: JSONObject, base64Jpeg: String): Result<VisionCompletion> {
        // 排查用诊断：只打脱敏信息 + 响应尾段，不打图片本体
        Log.i(TAG, "[vision] POST $baseUrl/chat/completions model='$model' " +
            "imageBytes≈${base64Jpeg.length * 3 / 4} key=${keyMaskedForLog()} " +
            "thinking=${body.optJSONObject("thinking")?.optString("type") ?: "默认"}")
        val request = Request.Builder()
            .url("$baseUrl/chat/completions")
            .addHeader("Content-Type", "application/json")
            .addHeader("Authorization", "Bearer $apiKey")
            .post(body.toString().toRequestBody(jsonMedia))
            .build()
        val startedAt = System.currentTimeMillis()
        var inTok = 0; var outTok = 0; var cachedTok = 0; var ok = false
        try {
            return client.newCall(request).awaitAiPayload().let { resp ->
                val text = resp.body
                Log.i(TAG, "[vision] HTTP ${resp.code} responseBytes=${text.length}")
                if (!resp.isSuccessful) {
                    // 带状态码与服务端原文，界面才能区分 401/404/400/429/5xx
                    Result.failure(AiHttpException(resp.code, text))
                } else {
                    val json = JSONObject(text)
                    val choice = json.optJSONArray("choices")?.optJSONObject(0)
                    val message = choice?.optJSONObject("message")
                    val finish = choice?.optString("finish_reason").orEmpty()

                    // ⚠️ **响应结构诊断**。各家「思考型」模型的字段摆法不一样：
                    // 有的把推理放 `reasoning_content`、正文放 `content`；
                    // 有的**把推理直接写进 `content`**（正文为空）。不先把结构打出来，
                    // 就只能在「解析失败」这个结果上猜，而猜错的代价是静默给出错数据。
                    //
                    // 只打**字段名和长度**，不打任何内容 —— 这里是识别结果，属于用户数据。
                    runCatching {
                        val keys = mutableListOf<String>()
                        val it1 = json.keys(); while (it1.hasNext()) keys += it1.next()
                        val mKeys = mutableListOf<String>()
                        message?.let { val it2 = it.keys(); while (it2.hasNext()) mKeys += it2.next() }
                        Log.i(
                            TAG,
                            "[vision] 结构 keys=$keys msgKeys=$mKeys finish=$finish " +
                                "content=${message?.optString("content")?.length ?: -1} " +
                                "reasoning=${message?.optString("reasoning_content")?.length ?: -1}"
                        )
                    }

                    val contentText = extractContentArray(message)
                        .ifBlank { (message?.opt("content") as? String).orEmpty().trim() }
                    json.optJSONObject("usage")?.let { u ->
                        inTok = u.optInt("prompt_tokens", 0)
                        outTok = u.optInt("completion_tokens", 0)
                        cachedTok = u.optJSONObject("prompt_tokens_details")?.optInt("cached_tokens", 0) ?: 0
                    }
                    if (contentText.isNotEmpty()) { ok = true; Result.success(VisionCompletion(contentText, finish)) }
                    else Result.failure(AiEmptyContentException())
                }
            }
        } finally {
            AiUsage.record(
                at = startedAt, day = AiUsage.dayOf(startedAt),
                baseUrl = baseUrl, modelId = model,
                inputTokens = inTok, outputTokens = outTok, cachedTokens = cachedTok,
                latencyMs = System.currentTimeMillis() - startedAt, ok = ok
            )
        }
    }

    /** 兼容个别服务商把 content 返回为文本数组（[{type:text,text:..}]） */
    private fun extractContentArray(message: JSONObject?): String {
        val arr = message?.optJSONArray("content") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until arr.length()) {
            val part = arr.optJSONObject(i) ?: continue
            val t = part.optString("text")
            if (t.isNotEmpty()) sb.append(t)
        }
        return sb.toString().trim()
    }
}
