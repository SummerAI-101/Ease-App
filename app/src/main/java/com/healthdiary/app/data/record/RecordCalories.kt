package com.healthdiary.app.data.record

import kotlin.math.abs

/** 只允许用户原话中的热量成为手填值，模型自行估算的数字不能覆盖本地估算。 */
object RecordCalories {
    private const val NUMBER = "(?:\\d+(?:\\.\\d+)?|[零〇一二两三四五六七八九十百千]+(?:点[零〇一二三四五六七八九]+)?)"
    private val after = Regex("($NUMBER)\\s*(?:kcal|千卡|大卡|卡路里|卡)", RegexOption.IGNORE_CASE)
    private val before = Regex("(?:卡路里|热量|消耗)\\s*(?:是|为|了|[:：])?\\s*($NUMBER)")

    private fun number(raw: String): Float? {
        raw.toFloatOrNull()?.let { return it }
        val digits = "零一二三四五六七八九"
        val parts = raw.replace('两', '二').replace('〇', '零').split('点')
        var sum = 0; var current = 0
        for (ch in parts[0]) {
            val digit = digits.indexOf(ch)
            if (digit >= 0) current = current * 10 + digit
            else {
                val unit = when (ch) { '十' -> 10; '百' -> 100; '千' -> 1000; else -> return null }
                sum += (if (current == 0) 1 else current) * unit; current = 0
            }
        }
        val fraction = parts.getOrNull(1)?.map { digits.indexOf(it) }?.joinToString("").orEmpty()
        return "${sum + current}${if (fraction.isNotEmpty()) ".$fraction" else ""}".toFloatOrNull()
    }

    fun apply(question: String, drafts: List<RecordDraft>): List<RecordDraft> {
        val spoken = (after.findAll(question) + before.findAll(question))
            .mapNotNull { number(it.groupValues[1]) }.filter { it.isFinite() && it >= 0f }.distinct().toList()
        val targets = drafts.count { it.kind == RecordKind.FOOD || it.kind == RecordKind.EXERCISE || it.kind == RecordKind.STEPS }
        return drafts.map { d ->
            if (d.kind != RecordKind.FOOD && d.kind != RecordKind.EXERCISE && d.kind != RecordKind.STEPS) return@map d.copy(userKcal = null)
            val explicit = d.userKcal?.takeIf { n -> spoken.any { abs(it - n) < 0.01f } }
                ?: spoken.singleOrNull()?.takeIf { targets == 1 }
            val total = if (explicit != null && targets == 1 && d.kind == RecordKind.FOOD &&
                Regex("每\\s*100\\s*(?:克|g)", RegexOption.IGNORE_CASE).containsMatchIn(question)) {
                explicit.takeIf { d.grams > 0f }?.let { it * d.grams / 100f }
            } else explicit
            d.copy(userKcal = total, kcal = if (d.kind == RecordKind.FOOD) total ?: d.kcal else d.kcal).withWarnings()
        }
    }
}
