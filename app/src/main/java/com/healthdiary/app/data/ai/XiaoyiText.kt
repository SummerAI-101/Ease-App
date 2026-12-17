package com.healthdiary.app.data.ai

/** Apply to Xiaoyi's visible words only, never user messages, record JSON or calculated values. */
object XiaoyiText {
    fun withoutEmoji(text: String): String {
        val points = text.codePoints().toArray()
        return buildString {
            for (i in points.indices) {
                val cp = points[i]
                val keycap = (cp in 48..57 || cp == 35 || cp == 42) &&
                    (points.getOrNull(i + 1) == 0x20E3 ||
                        (points.getOrNull(i + 1) == 0xFE0F && points.getOrNull(i + 2) == 0x20E3))
                val emoji = cp in 0x1F000..0x1FAFF || cp in 0x2600..0x27BF ||
                    cp in 0x23E9..0x23F3 || cp in 0x23F8..0x23FA || cp == 0x231A || cp == 0x231B ||
                    cp == 0x25AA || cp == 0x25AB || cp == 0x25B6 || cp == 0x25C0 || cp in 0x25FB..0x25FE ||
                    cp == 0x2B50 || cp == 0x2B55 || cp == 0x2B1B || cp == 0x2B1C ||
                    cp in 0x2194..0x2199 || cp == 0x21A9 || cp == 0x21AA || cp in 0x2934..0x2935 ||
                    cp == 0x3030 || cp == 0x303D || cp == 0x3297 || cp == 0x3299 ||
                    cp == 0x200D || cp == 0x20E3 || cp in 0xFE0E..0xFE0F || cp in 0xE0020..0xE007F
                if (!keycap && !emoji) appendCodePoint(cp)
            }
        }.trim()
    }

    private val leadingTimeTag = Regex("""^(?:\[(?:当前真实时间[^\]]*|\d{4}-\d{2}-\d{2}\s+\d{2}:\d{2}[^\]]*|\d{2}:\d{2}(?:\s*·\s*小易主动关心)?|小易主动关心)\]\s*)+""")

    fun reply(text: String) = withoutEmoji(text).replace(leadingTimeTag, "").trim().ifBlank { "我在，接着说。" }
}
