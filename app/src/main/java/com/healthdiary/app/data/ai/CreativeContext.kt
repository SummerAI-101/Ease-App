package com.healthdiary.app.data.ai

import com.healthdiary.app.data.entity.ChatMessageEntity

/** Fictional events must never turn into personal records or long-term memories. */
object CreativeContext {
    private val enter = Regex("角色扮演|陪我演|我们演|演一场|对戏|接戏|剧本排练|演戏|(?:写|续写|创作).{0,8}(?:小说|剧本|故事|场景)|小说(?:里|中)|剧本(?:里|中)|扮演.{0,12}(?:角色|人物|医生|店员|侦探)")
    private val leave = Regex("退出(?:剧情|角色|扮演|演戏)|停止(?:扮演|演戏|对戏)|不演了|结束(?:剧情|扮演|演戏|对戏)|回到现实|现实中.{0,6}(?:帮我记|记一下|记录)|这是我实际.{0,6}(?:吃|喝|花|跑|睡)")

    fun active(question: String, history: List<ChatMessageEntity> = emptyList()): Boolean {
        fun mode(text: String): Boolean? = when {
            leave.containsMatchIn(text) -> false
            enter.containsMatchIn(text) -> true
            else -> null
        }
        mode(question)?.let { return it }
        return history.asReversed().filter { it.isUser }.firstNotNullOfOrNull { mode(it.text) } ?: false
    }

    const val PROMPT = "【本轮处于创作/对戏上下文】按虚构设定接续；故事中的时间不替换为现实时间，角色经历不当成用户事实。records=[]，memory=\"\"。用户明确退出剧情后再恢复现实记录。"
}
