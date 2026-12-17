package com.healthdiary.app.data

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import org.json.JSONObject
import org.json.JSONArray

/** The published quote is CNY per USD; stored ledger values are never overwritten by a view switch. */
data class ExpenseExchangeRate(val yuanPerDollar: BigDecimal, val date: String, val fetchedAt: Long = 0L,
    val yuanPerEuro: BigDecimal? = null, val yuanPerYen: BigDecimal? = null) {
    init {
        require(yuanPerDollar.signum() > 0)
        require(yuanPerEuro == null || yuanPerEuro.signum() > 0)
        require(yuanPerYen == null || yuanPerYen.signum() > 0)
        LocalDate.parse(date)
    }

    fun yuanValue(currency: ExpenseCurrency): BigDecimal? = when (currency) {
        ExpenseCurrency.CNY -> BigDecimal.ONE
        ExpenseCurrency.USD -> yuanPerDollar
        ExpenseCurrency.EUR -> yuanPerEuro
        ExpenseCurrency.JPY -> yuanPerYen
    }

    fun canConvert(from: ExpenseCurrency, to: ExpenseCurrency): Boolean =
        from == to || (yuanValue(from) != null && yuanValue(to) != null)

    val complete: Boolean get() = yuanPerEuro != null && yuanPerYen != null

    fun convert(amount: Double, from: ExpenseCurrency, to: ExpenseCurrency): Double {
        require(amount.isFinite())
        val value = BigDecimal.valueOf(amount)
        if (from == to) return value.setScale(to.decimals, RoundingMode.HALF_UP).toDouble()
        val fromValue = requireNotNull(yuanValue(from)) { "暂缺${from.label}汇率" }
        val toValue = requireNotNull(yuanValue(to)) { "暂缺${to.label}汇率" }
        return value.multiply(fromValue).divide(toValue, to.decimals, RoundingMode.HALF_UP).toDouble()
    }

    companion object {
        fun parse(json: String, fetchedAt: Long): ExpenseExchangeRate {
            if (json.trimStart().startsWith("[")) {
                val rows = JSONArray(json)
                val values = mutableMapOf<String, BigDecimal>()
                val dates = mutableListOf<String>()
                for (index in 0 until rows.length()) {
                    val row = rows.getJSONObject(index)
                    require(row.getString("base") == "CNY")
                    val quote = row.get("rate").toString().toBigDecimal()
                    require(quote.signum() > 0)
                    LocalDate.parse(row.getString("date"))
                    values[row.getString("quote")] = BigDecimal.ONE.divide(quote, 16, RoundingMode.HALF_UP)
                    dates += row.getString("date")
                }
                return ExpenseExchangeRate(requireNotNull(values["USD"]), dates.min(), fetchedAt,
                    requireNotNull(values["EUR"]), requireNotNull(values["JPY"]))
            }
            val data = JSONObject(json)
            require(data.getString("base") == "USD" && data.getString("quote") == "CNY")
            return ExpenseExchangeRate(data.get("rate").toString().toBigDecimal(), data.getString("date"), fetchedAt)
        }
    }
}

data class ExchangeRateState(val rate: ExpenseExchangeRate? = null, val loading: Boolean = false,
    val error: String? = null)

fun convertExpenseAmount(amount: Double, from: ExpenseCurrency, to: ExpenseCurrency,
    rate: ExpenseExchangeRate?): Double = if (from == to) {
    BigDecimal.valueOf(amount).setScale(to.decimals, RoundingMode.HALF_UP).toDouble()
} else requireNotNull(rate) { "需要获取汇率后才能换算金额" }.convert(amount, from, to)

fun sumExpenseAmounts(amounts: Iterable<Double>): Double =
    amounts.fold(BigDecimal.ZERO) { sum, amount -> sum.add(BigDecimal.valueOf(amount)) }.toDouble()

/** Opening and saving an unchanged converted record must not introduce a rounding loss. */
fun expenseAmountForSave(originalAmount: Double, originalCurrency: ExpenseCurrency,
    displayedAmount: Double, displayedCurrency: ExpenseCurrency, rate: ExpenseExchangeRate?): Double {
    val originalDisplay = convertExpenseAmount(originalAmount, originalCurrency, displayedCurrency, rate)
    return if (BigDecimal.valueOf(originalDisplay).compareTo(BigDecimal.valueOf(displayedAmount)) == 0)
        originalAmount else convertExpenseAmount(displayedAmount, displayedCurrency, originalCurrency, rate)
}
