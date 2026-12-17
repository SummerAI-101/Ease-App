package com.healthdiary.app.ui.expenses

import java.math.BigDecimal
import java.math.RoundingMode
import com.healthdiary.app.data.ExpenseCurrency

/** Values are integer fen, so fractional yuan never accumulate binary rounding errors. */
internal enum class CashDenomination(val fen: Long, val label: String, val coin: Boolean = false,
    val currency: ExpenseCurrency = ExpenseCurrency.CNY) {
    YUAN_100(10000, "100元"), YUAN_50(5000, "50元"), YUAN_20(2000, "20元"),
    YUAN_10(1000, "10元"), YUAN_5(500, "5元"), YUAN_1(100, "1元"),
    COIN_1(100, "1元", true), JIAO_5(50, "5角", true), JIAO_1(10, "1角", true),
    FEN_5(5, "5分", true), FEN_2(2, "2分", true), FEN_1(1, "1分", true),
    USD_100(10000, "100美元", currency = ExpenseCurrency.USD),
    USD_50(5000, "50美元", currency = ExpenseCurrency.USD),
    USD_20(2000, "20美元", currency = ExpenseCurrency.USD),
    USD_10(1000, "10美元", currency = ExpenseCurrency.USD),
    USD_5(500, "5美元", currency = ExpenseCurrency.USD),
    USD_2(200, "2美元", currency = ExpenseCurrency.USD),
    USD_1(100, "1美元", currency = ExpenseCurrency.USD),
    USD_COIN_1(100, "1美元", true, ExpenseCurrency.USD),
    CENT_50(50, "50美分", true, ExpenseCurrency.USD),
    CENT_25(25, "25美分", true, ExpenseCurrency.USD),
    CENT_10(10, "10美分", true, ExpenseCurrency.USD),
    CENT_5(5, "5美分", true, ExpenseCurrency.USD),
    CENT_1(1, "1美分", true, ExpenseCurrency.USD),
    EUR_500(50000, "500欧元", currency = ExpenseCurrency.EUR),
    EUR_200(20000, "200欧元", currency = ExpenseCurrency.EUR),
    EUR_100(10000, "100欧元", currency = ExpenseCurrency.EUR),
    EUR_50(5000, "50欧元", currency = ExpenseCurrency.EUR),
    EUR_20(2000, "20欧元", currency = ExpenseCurrency.EUR),
    EUR_10(1000, "10欧元", currency = ExpenseCurrency.EUR),
    EUR_5(500, "5欧元", currency = ExpenseCurrency.EUR),
    EUR_COIN_2(200, "2欧元", true, ExpenseCurrency.EUR),
    EUR_COIN_1(100, "1欧元", true, ExpenseCurrency.EUR),
    EUR_COIN_50CENT(50, "50欧分", true, ExpenseCurrency.EUR),
    EUR_COIN_20CENT(20, "20欧分", true, ExpenseCurrency.EUR),
    EUR_COIN_10CENT(10, "10欧分", true, ExpenseCurrency.EUR),
    EUR_COIN_5CENT(5, "5欧分", true, ExpenseCurrency.EUR),
    EUR_COIN_2CENT(2, "2欧分", true, ExpenseCurrency.EUR),
    EUR_COIN_1CENT(1, "1欧分", true, ExpenseCurrency.EUR),
    JPY_10000(1000000, "10000日元", currency = ExpenseCurrency.JPY),
    JPY_5000(500000, "5000日元", currency = ExpenseCurrency.JPY),
    JPY_2000(200000, "2000日元", currency = ExpenseCurrency.JPY),
    JPY_1000(100000, "1000日元", currency = ExpenseCurrency.JPY),
    JPY_COIN_500(50000, "500日元", true, ExpenseCurrency.JPY),
    JPY_COIN_100(10000, "100日元", true, ExpenseCurrency.JPY),
    JPY_COIN_50(5000, "50日元", true, ExpenseCurrency.JPY),
    JPY_COIN_10(1000, "10日元", true, ExpenseCurrency.JPY),
    JPY_COIN_5(500, "5日元", true, ExpenseCurrency.JPY),
    JPY_COIN_1(100, "1日元", true, ExpenseCurrency.JPY)
}

internal data class CashGroup(val denomination: CashDenomination, val count: Long)

internal fun cashBreakdown(amount: String, currency: ExpenseCurrency = ExpenseCurrency.CNY): List<CashGroup> {
    var remainder = try {
        BigDecimal(amount.trim().ifEmpty { "0" }).setScale(currency.decimals, RoundingMode.HALF_UP)
            .movePointRight(2).longValueExact().coerceAtLeast(0)
    } catch (_: NumberFormatException) { return emptyList() }
      catch (_: ArithmeticException) { return emptyList() }
    val smallChange = remainder < 500
    return buildList {
        CashDenomination.entries.forEach { denomination ->
            if (denomination.currency != currency) return@forEach
            if (denomination == CashDenomination.YUAN_1 && smallChange) return@forEach
            if (denomination == CashDenomination.COIN_1 && !smallChange) return@forEach
            if (denomination == CashDenomination.USD_1 && smallChange) return@forEach
            if (denomination == CashDenomination.USD_COIN_1 && !smallChange) return@forEach
            val count = remainder / denomination.fen
            if (count > 0) add(CashGroup(denomination, count))
            remainder %= denomination.fen
        }
    }
}

/** A fixed display budget protects the UI even for very large monthly totals. */
internal fun visibleCash(groups: List<CashGroup>): List<Pair<CashDenomination, Int>> =
    groups.flatMap { group -> (0 until minOf(group.count, 3).toInt()).map { group.denomination to it } }

internal const val MAX_FAN_COPIES_PER_NOTE = 12
internal const val MAX_EXPANDED_NOTE_COPIES = 12

/**
 * 按实际张数动态规划扇面展示的纸币副本（小面额在左、最大面额在右前）：
 * - 小到较大金额按真实张数逐张递增（1 → 3 → 5 → 8 → 12 张），花多花少一眼直观；
 * - 超大金额在饱满上限处自然封顶（常规单面额最多 12 张、总量最多 15 张；紧凑弹窗单面额最多 9 张、总量最多 11 张），
 *   保持纯粹干净的手牌扇面，具体总张数由下方迷你图例行清晰展示。
 */
internal fun planNoteFanCopies(notes: List<CashGroup>, tight: Boolean): List<Pair<CashDenomination, Int>> {
    if (notes.isEmpty()) return emptyList()
    val budget = if (tight) 11 else 15
    val maxPerDenom = if (tight) 9 else MAX_FAN_COPIES_PER_NOTE
    if (notes.size == 1) {
        val g = notes.first()
        val shown = minOf(g.count, maxPerDenom.toLong()).toInt().coerceAtLeast(1)
        return List(shown) { g.denomination to it }
    }
    val alloc = IntArray(notes.size) { 1 }
    var used = notes.size
    for (i in notes.indices) {
        val cap = if (i == 0) maxPerDenom else if (tight) 3 else 4
        val want = minOf(notes[i].count, cap.toLong()).toInt()
        while (alloc[i] < want && used < budget) {
            alloc[i]++
            used++
        }
    }
    return buildList {
        for (i in notes.lastIndex downTo 0) {
            val g = notes[i]
            repeat(alloc[i]) { c -> add(g.denomination to c) }
        }
    }
}

internal fun expenseAmountInput(current: String, key: String, decimals: Int = 2): String = when (key) {
    "delete" -> current.dropLast(1)
    "." -> if (decimals == 0 || '.' in current) current else current.ifEmpty { "0" } + "."
    else -> if (key.length != 1 || key[0] !in '0'..'9') current else {
        val candidate = if (current == "0") key else current + key
        if (candidate.substringBefore('.').length > 9 ||
            ('.' in candidate && candidate.substringAfter('.').length > decimals)) current else candidate
    }
}
