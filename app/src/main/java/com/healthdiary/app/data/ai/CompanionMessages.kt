package com.healthdiary.app.data.ai

import java.time.LocalDate
import java.time.LocalTime

object CompanionMessages {
    private val nameRequest = Regex("(?:以后|今后)?(?:请)?(?:你(?:以后|可以)?)?(?:就)?(?:叫我|喊我|称呼我|我叫|我的昵称是)([\\p{L}\\p{N}· _-]{1,20}?)(?:就好|就行|吧)?[。！!～~]*")
    fun nameCommand(text: String): String? {
        val message = text.trim()
        if (Regex("^我叫(?:了|外卖|了一|的|人来|车去)").containsMatchIn(message)) return null
        return nameRequest.matchEntire(message)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotBlank() }
    }

    /**
     * 主动关心的一条消息。
     *
     * [at] 和 [recordedMeals] 由定时通知传入：传了就用「时段 + 今天已记了哪几餐」挑消息，
     * 保证下午不劝人早点休息、已经记过的餐次不再问「吃没吃」。
     * 不传时退回旧的随机问候池（单测和旧调用点用）。
     */
    fun care(
        name: String,
        day: LocalDate,
        slot: Int,
        at: LocalTime? = null,
        recordedMeals: Set<String> = emptySet(),
        exercised: Boolean = false,
        intake: Float = 0f,
        target: Float = 0f
    ): String {
        val foodKind = CareMealContext.kind(intake, target, recordedMeals, at?.hour ?: 0)
        val kind = foodKind ?: if (exercised) "exercise" else "daily"
        val detail = if (kind == "exercise") "运动" else ""
        val wording = CareMessageComposer.compose(kind, detail, "$day-$slot", emptyList(), at?.hour)
        return XiaoyiText.reply(name.trim().takeIf { it.isNotEmpty() }?.let { "$it $wording" } ?: wording)
    }
}
