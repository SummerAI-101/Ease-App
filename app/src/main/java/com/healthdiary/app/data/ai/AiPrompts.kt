package com.healthdiary.app.data.ai

object AiPrompts {
    private const val OUTPUT_ONLY = "直接输出最终结果，不要输出思考过程、分析过程、解释或任何开场白，" +
        "不要写「好的」「以下是」「根据你的数据」这类引导语，" +
        "不要重复我的数据，不要自问自答。第一行就必须是一句完整的反馈。"
    private const val STYLE_RULE = "文风：克制、干净，像一个读过点书的朋友随口说的话。" +
        "不要用感叹号堆砌，不要喊口号，不要写「加油」「冲鸭」这类网感词；" +
        "可以偶尔化用一句成语或古诗的意思，但不要硬塞、不要文绉绉。"

    /**
     * 周期记录页那张「AI 点评」卡的提示词。
     *
     * ⚠️ **调用它就意味着把经期数据发给了模型**。所以它只在用户在设置里
     * 主动打开「AI 反馈参考经期状态」（`SettingsStore.periodInAi`，默认关）时才被调用；
     * 关着的时候页面走 `PeriodComment.local` 那套纯本地文案，一个字节都不外发。
     *
     * 聚合与判断一律在 Kotlin 侧算好再喂进去（同 `AnalysisPrompts` 的文件头铁律），
     * 不让模型自己去推算「第几天」这种事实。
     */
    fun periodCommentPrompt(
        dayIndex: Int,
        flowLabel: String,
        crampLabel: String?,
        symptomNames: List<String>,
        moodLabel: String?
    ): String = buildString {
        appendLine("你是一个温和、不说教的健康记录助手。根据下面这一天的经期记录，写一句 25 字以内的关心话。")
        appendLine(OUTPUT_ONLY)
        appendLine(STYLE_RULE)
        appendLine("**不要**做任何医学诊断，不要推荐药物，不要用「你应该」这种口气。")
        appendLine("如果痛经程度是「严重」，可以建议去医院看看，但语气要平，不要吓人。")
        appendLine()
        appendLine("经期第 $dayIndex 天")
        appendLine("经量：$flowLabel")
        appendLine("痛经：${crampLabel ?: "未填写"}")
        appendLine("症状：${symptomNames.joinToString("、").ifBlank { "未填写" }}")
        appendLine("心情：${moodLabel ?: "未填写"}")
        append("只输出那一句话本身，不要引号、不要前缀。")
    }
}
