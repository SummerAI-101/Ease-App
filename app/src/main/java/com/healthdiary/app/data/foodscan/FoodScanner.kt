package com.healthdiary.app.data.foodscan

/**
 * 图片识别服务接口（可插拔）。
 * 目前实现为云端视觉模型 [AiFoodScanner]；以后想换模型/自建后端中转，
 * 只要新增一个实现类并在 AppContainer 替换注入即可，业务逻辑不改。
 * “是否已配置”由 App 设置的 AI 服务配置流驱动（见 settingsStore/AppContainer），不放在此接口。
 */
interface FoodScanner {

    /**
     * 识别一张图片里的食物。
     * @param base64Jpeg 已压缩（长边 ≤1024 JPEG）的 base64 图片
     * @return success + 识别出的食物列表（**可能为空列表** = 图片里没认出食物，不算传输失败）；
     *         failure = [MalformedModelOutputException]（模型有响应但输出格式不对）
     *                  或其他传输层错误（未配置/网络/HTTP 非 2xx）
     */
    suspend fun recognize(base64Jpeg: String): Result<List<ScannedFood>>
}

/**
 * 模型**有**响应，但输出不是约定的 JSON 结构：配了文本模型（DeepSeek/Kimi 无视觉）、
 * 输出被 max_tokens 截断、或返回了一段散文。
 *
 * 单独成类型是为了把它和「模型明确回了图里没食物」以及「服务不可用」分开——
 * 这三种以前共用一句「无法准确识别」，用户根本分不清是配错了模型还是模型能力不行。
 */
class MalformedModelOutputException(val rawHead: String) :
    Exception("AI 输出不是约定的 JSON 结构：${rawHead.take(120)}")
