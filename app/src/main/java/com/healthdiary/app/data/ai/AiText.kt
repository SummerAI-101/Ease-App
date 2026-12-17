package com.healthdiary.app.data.ai

/**
 * 清理模型的「思考过程」。
 *
 * 为什么必须清：带思考模式的模型（GLM-4.1V-Thinking、deepseek-reasoner、Kimi K3 等）会把推理
 * 和答案一起放进 `content`。而反馈解析是**按行切、只取前 N 行**——
 * 一旦推理排在前面且超过 N 行，真正的答案会被整个截掉，首页广播里全是「让我分析一下…」。
 */
object AiText {

    private const val TAGS = "think|thinking|analysis|reasoning|scratchpad|reflection|思考|分析|推理"

    /** 成对标签：连内容一起删 */
    private val PAIRED = Regex(
        "<($TAGS)>[\\s\\S]*?</\\1>",
        RegexOption.IGNORE_CASE
    )

    /**
     * 只有开标签、没有闭标签：通常是输出被 max_tokens 截断，
     * 或者模型忘了闭合。从开标签起全部丢掉——后面必然是半截推理，留着只会污染广播。
     */
    private val OPEN_UNCLOSED = Regex(
        "<($TAGS)>[\\s\\S]*$",
        RegexOption.IGNORE_CASE
    )

    fun stripThinking(raw: String): String {
        var s = PAIRED.replace(raw, "")
        s = OPEN_UNCLOSED.replace(s, "")
        // 有些模型用方括号或全角括号包思考段
        s = Regex("【(思考|分析|推理)】[\\s\\S]*?【/\\1】").replace(s, "")
        return s.trim()
    }

    /**
     * 开场白特征词。只在**行首、且该行很短**时才判定为开场白（见 [looksLikePreamble]）。
     */
    private val PREAMBLE_HEAD = Regex(
        "^(好的|好[，,]|收到|明白|了解|没问题|以下是|下面[是就]|以下为|这是|根据你的?数据|" +
            "根据您|根据以上|为你|为您|已为你|已根据)"
    )

    /** 一行是不是「引导语」（「好的，以下是根据你的数据生成的反馈：」这种） */
    private fun looksLikePreamble(line: String): Boolean {
        // 太长的一律不当开场白：正常反馈句子可以很长，误杀比漏杀贵得多
        if (line.length > 30) return false
        if (line.endsWith("：") || line.endsWith(":") || line.endsWith("如下")) return true
        return PREAMBLE_HEAD.containsMatchIn(line)
    }

    /**
     * 削掉开头的开场白/引导语。
     *
     * 为什么**光靠提示词不行**：`AiPrompts.OUTPUT_ONLY` 已经明写「不要输出任何开场白」，
     * 中文模型该说还是说（「好的，以下是根据你的数据生成的 12 句反馈：」），
     * 而解析端是**按行切、切完就用**——这句会直接变成轮播里的第 1 句，用户就看到了。
     * 跟 V58.1 同一条教训：求模型别做某事是碰运气，得在代码里拦。
     *
     * **只削开头连续几行**，中间一句话不动——万一某句正常内容恰好以「好」开头，不能被误杀。
     */
    fun stripPreamble(raw: String): String {
        val lines = raw.split('\n').toMutableList()
        while (lines.isNotEmpty()) {
            val first = lines.first().trim()
            if (first.isEmpty() || looksLikePreamble(first)) lines.removeAt(0) else break
        }
        return lines.joinToString("\n")
    }

    /** 解析 AI 返回前的标准清洗：先剥思考过程，再削开场白 */
    fun clean(raw: String): String = stripPreamble(stripThinking(raw))
}
