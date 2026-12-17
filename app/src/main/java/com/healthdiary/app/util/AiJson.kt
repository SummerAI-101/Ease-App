package com.healthdiary.app.util

/**
 * AI 返回文本里抠 JSON 的公共工具。
 * 模型常会裹 markdown 围栏或加前后解释，所以取「首个 { 到末个 }」——
 * 这也是为什么 max_tokens 给小了会整盘失败：截断后拿不到闭合的 }。
 */
object AiJson {

    /** 抽出首个 `{` 到末个 `}` 的子串；找不到返回 null。 */
    fun extractObject(raw: String): String? {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return raw.substring(start, end + 1)
    }
}
