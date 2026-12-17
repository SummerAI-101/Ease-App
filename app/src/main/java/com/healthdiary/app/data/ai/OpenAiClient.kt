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

/**
 * OpenAI 兼容「chat/completions」客户端（当前接入：硅基流动 SiliconFlow）。
 * 端点 = {baseUrl}/chat/completions，鉴权 = Authorization: Bearer。
 * 用于「AI 每日反馈」（纯文本）。
 *
 * ## ⚠️ 2026-10-15：去掉了 `BuildConfig.AI_API_KEY` 这个默认值
 *
 * 原来三个参数都有默认值，兜底指向 `local.properties` 里的 `AI_API_KEY` ——
 * 也就是**把开发者的付费 Key 打进 APK**。这既是安全红线，也是个隐患：
 * 一旦本地配了那个字段，任何忘了传参的地方都会**悄悄用开发者的 Key 发请求**，
 * 用户看不到、账单记在开发者头上。
 *
 * 现在 Key / baseUrl / model **一律由调用方显式传入**（12 个调用点本来就都传了
 * `cfg.apiKey, cfg.baseUrl, cfg.model`，所以这一改零影响）。
 */
class OpenAiClient(
    private val apiKey: String,
    baseUrl: String,
    model: String
) {

    companion object {
        /** 默认接硅基流动（国内可直连）。要换阿里云百炼等，改 local.properties 的 AI_BASE_URL/AI_MODEL 即可 */
        const val DEFAULT_BASE_URL = "https://api.siliconflow.cn/v1"
        const val DEFAULT_MODEL = "Qwen/Qwen3-VL-8B-Instruct"
        /** 短文本（每日反馈）够用；长分析传 [ANALYSIS_TEXT_TOKENS] */
        const val DEFAULT_TEXT_TOKENS = 300
        /** 报表/周报深度 AI 分析（过去·现在·未来结构化长报告），需要足够输出空间避免截断 */
        const val ANALYSIS_TEXT_TOKENS = 2800
    }

    private val baseUrl = baseUrl.ifBlank { DEFAULT_BASE_URL }
    private val model = model.ifBlank { DEFAULT_MODEL }

    /** 是否配置了 Key（local.properties → BuildConfig；未配置时 AI 特性不发起调用） */
    val isConfigured: Boolean get() = apiKey.isNotBlank()

    /** 诊断用（脱敏）：EMPTY 或 "前缀…(长度)" */
    fun keyMaskedForLog(): String =
        if (apiKey.isBlank()) "EMPTY" else "${apiKey.take(4)}…(len=${apiKey.length})"

    /** 生效配置摘要（URL/模型名/Key 状态），调用前打日志便于一眼核对 */
    fun configSummary(): String =
        "base='$baseUrl' model='$model' key=${keyMaskedForLog()}"

    /** 兼容个别服务商把 content 返回为文本数组（[{type:text,text:..}]）的情况 */
    private fun extractTextFromContentArray(message: JSONObject?): String {
        val arr = message?.optJSONArray("content") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until arr.length()) {
            val part = arr.optJSONObject(i) ?: continue
            val t = part.optString("text")
            if (t.isNotEmpty()) sb.append(t)
        }
        return sb.toString().trim()
    }

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .callTimeout(90, TimeUnit.SECONDS)
            .build()
    }

    /**
     * 纯文本对话（每日反馈 / 报表分析）。
     * [maxTokens] 默认 300（够放 5~6 句短反馈）；报表与周报分析这类长文本传 1000。
     */
    internal fun textRequestBody(
        prompt: String, maxTokens: Int, systemPrompt: String = "", turns: List<RecordPrompts.Message> = emptyList()
    ): JSONObject {
        val messages = JSONArray()
        if (systemPrompt.isNotBlank()) messages.put(JSONObject().put("role", "system").put("content", systemPrompt))
        turns.ifEmpty { listOf(RecordPrompts.Message("user", prompt)) }.forEach { turn ->
            messages.put(JSONObject().put("role", turn.role).put("content", turn.content))
        }
        val body = JSONObject()
            .put("model", model)
            .putCompletionOptions(baseUrl, model, maxTokens)
            .put("messages", messages)
        // 智谱默认会思考（实测一次短回答 36 个输出 token 里 29 个是推理），关掉更快
        val thinking = ThinkingToggle.bodyFor(baseUrl, model)
        if (thinking != null) body.put("thinking", thinking)
        if (disableQwenThinking(baseUrl, model)) body.put("enable_thinking", false)
        return body
    }

    /** Optional system instructions let chat keep rules separate from quoted user context. */
    suspend fun completeText(
        prompt: String, maxTokens: Int = DEFAULT_TEXT_TOKENS, systemPrompt: String = "",
        turns: List<RecordPrompts.Message> = emptyList()
    ): Result<String> {
        val body = textRequestBody(prompt, maxTokens, systemPrompt, turns)
        val thinking = body.optJSONObject("thinking")
        val result = post(body, "feedback")
        // 兜底：该模型不接受 thinking 字段时去掉重发，别让 AI 建议整体挂掉
        if (result.isFailure && thinking != null && ThinkingToggle.looksRejected(result.exceptionOrNull())) {
            Log.w(TAG, "[feedback] 该模型不接受 thinking 字段，去掉后重试")
            val retry = JSONObject(body.toString()).apply { remove("thinking") }
            return post(retry, "feedback")
        }
        return result
    }

    private suspend fun post(body: JSONObject, label: String): Result<String> = withContext(Dispatchers.IO) {
        val startedAt = System.currentTimeMillis()
        val hasImage = body.toString().contains("image_url")
        var inTok = 0
        var outTok = 0
        var cachedTok = 0
        var ok = false
        try {
            val request = Request.Builder()
                .url("$baseUrl/chat/completions")
                .addHeader("Content-Type", "application/json")
                .addHeader("Authorization", "Bearer $apiKey")
                .post(body.toString().toRequestBody(jsonMedia))
                .build()
            // ⚠️ 日志里**只留元信息**：URL、模型名、有没有带图、Key 的前缀长度。
            // 原来这里会把**完整请求体**打出来 —— 那是用户这一餐的照片（base64）和
            // 他的健康记录，logcat 是任何能连 adb 的机器都读得到的。
            // 用量统计也不需要正文，只要 usage 那几个数。
            Log.i(TAG, "[$label] POST ${request.url} model='$model' hasImage=$hasImage key=${keyMaskedForLog()}")
            client.newCall(request).awaitAiPayload().let { resp ->
                val text = resp.body
                Log.i(TAG, "[$label] HTTP ${resp.code}")
                if (!resp.isSuccessful) {
                    // 失败时**保留**原始返回：401/404/400 的具体报错全在这里，
                    // 少了它根本没法排查（「模型不存在」和「Key 无效」长得完全不同）
                    Log.i(TAG, "[$label] 失败返回=${text}")
                    Result.failure(AiHttpException(resp.code, text))
                } else {
                    val json = JSONObject(text)
                    // OpenAI 兼容：文本在 choices[0].message.content（个别服务商 content 是文本数组，也兼容解析）
                    val message = json.optJSONArray("choices")
                        ?.optJSONObject(0)?.optJSONObject("message")
                    val content = message?.optString("content").orEmpty().trim()
                        .ifBlank { extractTextFromContentArray(message) }
                    // 用量：服务商不返回 usage 时留 0，**不要编一个估算值**
                    json.optJSONObject("usage")?.let { u ->
                        inTok = u.optInt("prompt_tokens", 0)
                        outTok = u.optInt("completion_tokens", 0)
                        cachedTok = u.optJSONObject("prompt_tokens_details")?.optInt("cached_tokens", 0) ?: 0
                    }
                    if (content.isNotEmpty()) { ok = true; Result.success(content) }
                    else Result.failure(AiEmptyContentException())
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "[$label] request failed: ${e::class.simpleName}: ${e.message}", e)
            Result.failure(e)
        } finally {
            // 成功失败都记 —— 失败也花了时间和（部分服务商的）token，
            // 只记成功的话「这个月为什么这么贵」永远查不出来
            AiUsage.record(
                at = startedAt,
                day = AiUsage.dayOf(startedAt),
                baseUrl = baseUrl,
                modelId = model,
                inputTokens = inTok,
                outputTokens = outTok,
                cachedTokens = cachedTok,
                latencyMs = System.currentTimeMillis() - startedAt,
                ok = ok
            )
        }
    }
}
