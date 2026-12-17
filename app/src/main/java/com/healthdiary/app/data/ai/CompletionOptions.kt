package com.healthdiary.app.data.ai

import java.net.URI
import org.json.JSONObject

/** Keep parameter changes scoped to the official endpoints and supported model families. */
internal fun JSONObject.putCompletionOptions(
    baseUrl: String,
    model: String,
    maxTokens: Int,
    temperature: Double? = null
): JSONObject {
    val host = runCatching { URI(baseUrl).host?.lowercase() }.getOrNull()
    val id = model.lowercase()
    return when {
        host == "api.openai.com" && (id.startsWith("gpt-6-luna") || id.startsWith("gpt-6.1-terra")) ->
            put("max_completion_tokens", maxTokens).put("reasoning_effort", "none")
        host == "generativelanguage.googleapis.com" && id in setOf("gemini-3.5-flash-lite", "gemini-4-hydrogen") ->
            put("max_tokens", maxTokens + 1024).put("reasoning_effort", "low")
        host in setOf("api.moonshot.cn", "api.moonshot.ai") && id == "kimi-k3.1-pro" ->
            put("max_completion_tokens", maxTokens + 1024).put("reasoning_effort", "low")
        host == "ark.cn-beijing.volces.com" && id == "doubao-seed-2-1-lite-260915" ->
            put("max_tokens", maxTokens).put("thinking", JSONObject().put("type", "disabled"))
        else -> put("max_tokens", maxTokens).apply { if (temperature != null) put("temperature", temperature) }
    }
}
