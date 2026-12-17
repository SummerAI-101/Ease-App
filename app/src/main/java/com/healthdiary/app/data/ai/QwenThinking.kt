package com.healthdiary.app.data.ai

import java.net.URI

/** Official DashScope hybrid models support skipping reasoning for interactive recognition. */
internal fun disableQwenThinking(baseUrl: String, model: String): Boolean {
    val host = runCatching { URI(baseUrl).host?.lowercase() }.getOrNull() ?: return false
    val official = host == "dashscope.aliyuncs.com" || host.endsWith(".aliyuncs.com")
    return official && listOf("qwen4-max", "qwen3.8-", "qwen3.7-", "qwen3.6-", "qwen3.5-", "qwen3-vl-")
        .any { model.lowercase().startsWith(it) }
}
