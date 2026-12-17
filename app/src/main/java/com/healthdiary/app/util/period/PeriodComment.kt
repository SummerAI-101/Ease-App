package com.healthdiary.app.util.period

/**
 * 「经期第几天」以及一句本地生成的关心文案。
 *
 * ## 为什么默认是**本地**生成的
 *
 * 这一句文案完全由当天已有的几个代号拼出来（第几天 + 流量 + 痛经 + 症状），
 * 不需要模型参与就能写得具体。默认走本地有两个好处：
 * ① 零延迟、离线可用、AI 挂了也不会留白；
 * ② **一个字节都不出本机**——这也是「经期数据只存本机」这句话能成立的前提。
 *
 * 只有用户在设置里主动打开「AI 反馈参考经期状态」时，才会额外调一次模型
 * 把这句话换得更自然（见 `AiPrompts.periodCommentPrompt`）。开关默认是关的。
 */
object PeriodComment {

    /**
     * 经期第几天（1 起）。[dayIndex] 由所在段的开始日算起。
     *
     * 超过第 [MAX_TRACKED_DAY] 天就不再往上数了——一段连续记录拖到 20 天，
     * 多半是「忘了取消标记」而不是真的经期 20 天，写「经期第 20 天」是在放大脏数据。
     */
    const val MAX_TRACKED_DAY = 10

    /**
     * 本地关心文案。
     *
     * @param dayIndex 处于该段经期的第几天（1 起）
     * @param flowLabel 经量文案（「轻度」/「中度」/「重度」/「—」）
     * @param crampLabel 痛经程度文案，未填传 null
     * @param symptomNames 当天勾选的症状名
     */
    fun local(
        dayIndex: Int,
        flowLabel: String,
        crampLabel: String?,
        symptomNames: List<String>
    ): String {
        val day = dayIndex.coerceAtLeast(1)
        val head = if (day <= MAX_TRACKED_DAY) "经期第 $day 天" else "经期"

        val parts = buildList {
            if (flowLabel != "—") add("流量$flowLabel")
            // ⚠️ 必须写 `${crampLabel}`：Kotlin 标识符允许中文，
            // 写成 `"$crampLabel痛感"` 会被当成一个叫 `crampLabel痛感` 的变量、编译不过
            if (!crampLabel.isNullOrBlank()) add("${crampLabel}痛感")
            if (symptomNames.isNotEmpty()) add(symptomNames.take(2).joinToString("、"))
        }

        val body = if (parts.isEmpty()) "今天还没有填细节" else parts.joinToString("，")

        // 建议按严重程度递进，但不做医学判断，也不吓人
        val advice = when {
            crampLabel == "严重" -> "如果疼得厉害或持续加重 · 建议去医院看看"
            crampLabel == "明显" -> "建议多休息 · 热敷一下会舒服些"
            flowLabel == "重度" -> "注意补铁和补水 · 别硬撑"
            symptomNames.isNotEmpty() -> "多休息 · 别跟自己较劲"
            else -> "记下来就好 · 照顾好自己"
        }

        // 三段之间都要有逗号：少了 `head` 与 `body` 之间那个，
        // 会拼出「经期第 1 天今天还没有填细节」这种黏在一起的句子
        return "$head，$body，$advice。"
    }
}
