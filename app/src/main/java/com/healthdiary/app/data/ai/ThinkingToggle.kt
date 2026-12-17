package com.healthdiary.app.data.ai

import org.json.JSONObject

/**
 * 智谱「深度思考」开关。
 *
 * 为什么要关：实测 `GLM-4.6V-Flash` **默认就会思考**——一次识别的 64 个输出 token 里
 * **63 个是推理**（`reasoning_tokens`）。而识别只要「看图 → 出菜名和克数」，
 * 完全不需要推理链。关掉它只影响生成速度与 token 开销，不影响识别质量。
 *
 * ⚠️ 两个必须设防的地方：
 * 1. **只对智谱端点发这个字段**——其它服务商（硅基流动/OpenAI/…）不认它，发了直接 400。
 * 2. **强制思考的模型不能发 `disabled`**——`GLM-5.3` / `GLM-5.3-FLASH` / `GLM-4.7` /
 *    `GLM-4.5V` 会报错 1210（"always engages in thinking and cannot be disabled"），
 *    请求整个失败。所以这里用**黑名单**：名字命中这些就不发，拿不准时也不发（保守优先）。
 */
internal object ThinkingToggle {

    /** 强制思考、不接受 disabled 的模型（小写子串匹配） */
    private val FORCED_THINKING = listOf("glm-5.3", "glm-5.3-flash", "glm-4.7", "glm-4.5v", "glm-4.1v-thinking")

    /** 智谱端点的特征串 */
    private const val ZHIPU_HOST = "bigmodel.cn"

    /**
     * @return 要放进请求体的 `thinking` 值；null = 这次不要带这个字段
     */
    fun bodyFor(baseUrl: String, model: String): JSONObject? {
        if (!baseUrl.contains(ZHIPU_HOST)) return null
        val m = model.lowercase()
        if (FORCED_THINKING.any { m.contains(it) }) return null
        return JSONObject().put("type", "disabled")
    }

    /**
     * 这个失败像不像「模型不接受 thinking 字段」？
     * 命中就由调用方去掉该字段重发一次——**黑名单不可能穷举所有未来的模型**，
     * 宁可爱伤一次请求，也不要让识别直接不可用。
     */
    fun looksRejected(e: Throwable?): Boolean {
        val http = e as? AiHttpException ?: return false
        if (http.code != 400) return false
        val b = http.body.lowercase()
        return b.contains("thinking") || b.contains("1210") || b.contains("cannot be disabled")
    }
}
