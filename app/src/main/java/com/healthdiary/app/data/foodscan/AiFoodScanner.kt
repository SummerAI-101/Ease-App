package com.healthdiary.app.data.foodscan

import com.healthdiary.app.data.ai.AiClientConfig
import com.healthdiary.app.data.ai.OpenAiVisionClient

/**
 * 默认识别实现：云端 OpenAI 兼容视觉模型。
 * 每次调用按 [configProvider] 取当时配置（App 内设置优先、回落 BuildConfig），
 * 因此换服务商/Key 后无需重编译即可生效。只负责 传输 → 解析 为结构化食物；
 * 营养库解析在 ViewModel 做（这样换库不动这里）。
 */
class AiFoodScanner(
    private val configProvider: suspend () -> AiClientConfig = { AiClientConfig.fromBuildConfig() }
) : FoodScanner {

    override suspend fun recognize(base64Jpeg: String): Result<List<ScannedFood>> {
        val cfg = configProvider()
        if (!cfg.isConfigured) {
            return Result.failure(IllegalStateException("AI 未配置（请先在 设置→AI 服务 填写 Key）"))
        }
        val client = OpenAiVisionClient(cfg.apiKey, cfg.baseUrl, cfg.model)
        val t0 = System.currentTimeMillis()
        val res = client.completeVision(FoodScanPrompts.recognizePrompt(), base64Jpeg)
        val t1 = System.currentTimeMillis()
        return res.mapCatching { raw ->
            val parsed = FoodScanJsonParser.parseDetailed(raw)
            ScanTiming.aiPhases(aiMs = t1 - t0, parseMs = System.currentTimeMillis() - t1, rawLen = raw.length)
            when (parsed) {
                // 空列表是「图里没食物」，属于成功路径
                is ParseResult.Parsed -> parsed.foods
                ParseResult.Malformed -> throw MalformedModelOutputException(raw)
            }
        }
    }
}
