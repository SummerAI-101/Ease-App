package com.healthdiary.app.data

/** Currency of an original record, or the target unit used to convert the ledger for display. */
enum class ExpenseCurrency(val symbol: String, val label: String, val unit: String, val decimals: Int = 2) {
    CNY("¥", "人民币", "元"),
    USD("$", "美元", "美元"),
    EUR("€", "欧元", "欧元"),
    JPY("JP¥", "日元", "日元", 0);

    fun format(amount: Double): String = String.format(java.util.Locale.CHINA, "%,.${decimals}f", amount)

    fun budgetKey(month: String): String = month

    companion object {
        fun fromCode(code: String?): ExpenseCurrency = entries.firstOrNull { it.name == code } ?: CNY
    }
}
