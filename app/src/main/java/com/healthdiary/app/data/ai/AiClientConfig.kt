package com.healthdiary.app.data.ai

import com.healthdiary.app.BuildConfig

/**
 * 一次调用使用的 AI 客户端配置（服务商 + Key + Base + 模型）。
 * 来源：App 设置里用户填写的运行时配置优先，未设置时回落到
 * local.properties → BuildConfig 的编译期配置（[fromBuildConfig]）。
 */
data class AiClientConfig(
    val provider: String = "",
    val apiKey: String = "",
    val baseUrl: String = "",
    val model: String = ""
) {
    /** 是否具备可用 Key（未配置时调用方应提示而不是发请求） */
    val isConfigured: Boolean get() = apiKey.isNotBlank()

    companion object {
        fun fromBuildConfig(): AiClientConfig = AiClientConfig(
            apiKey = BuildConfig.AI_API_KEY,
            baseUrl = BuildConfig.AI_BASE_URL,
            model = BuildConfig.AI_MODEL
        )
    }
}
