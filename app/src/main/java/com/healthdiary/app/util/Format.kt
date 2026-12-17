package com.healthdiary.app.util

import java.util.Locale
import kotlin.math.roundToInt

/** 数字显示格式化 */
object Format {
    fun num(v: Float, digits: Int = 0): String = String.format(Locale.CHINA, "%.${digits}f", v)

    fun kcal(v: Float): String = num(v, 0)

    /**
     * 带千分位的整数热量，如 1860 -> "1,860"。
     *
     * 和 [kcal] 的区别只在小数点左边的分隔符。给**卡面上那句「当日摄入 1,860 kcal」**
     * 用的：那是印在纸上的一句话，四位数字不加分隔符会被读成「一千八百六十」都得数一遍。
     */
    fun kcalGrouped(v: Float): String = String.format(Locale.CHINA, "%,d", v.roundToInt())

    fun grams(v: Float): String = num(v, 0)

    fun weight(v: Float): String = num(v, 1)

    /** 金额：千分位 + 两位小数，如 1280.5 -> "1,280.50" */
    fun money(v: Double): String = String.format(Locale.CHINA, "%,.2f", v)

    /**
     * 带符号金额：正数 `+¥200.00`、负数 `−¥58.00`、零 `¥0.00`。
     * 负数用排版减号 U+2212 而非 ASCII 连字符，与数字对齐更好。
     * 结余/净额这类「有方向的钱」统一走这里，保证各处符号与小数位一致。
     */
    fun signedMoney(v: Double): String {
        val sign = when {
            v > 0.0 -> "+"
            v < 0.0 -> "−"
            else -> ""
        }
        return "$sign¥${money(kotlin.math.abs(v))}"
    }

    /** 时长：小时+分钟，如 450 -> "7小时30分钟"；不足 1 小时仅显示分钟（30 -> "30分钟"），整点（180 -> "3小时"） */
    fun hm(minutes: Int): String {
        if (minutes < 60) return "${minutes}分钟"
        val h = minutes / 60
        val m = minutes % 60
        return if (m > 0) "${h}小时${m}分钟" else "${h}小时"
    }
}
