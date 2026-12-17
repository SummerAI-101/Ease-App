package com.healthdiary.app.data.payments

import java.math.BigDecimal

internal object BankSmsParser {
    private val bank = Regex("【([^】\\n]{2,24}(?:银行|农商行|信用社))】|^([^\\s]{2,24}(?:银行|农商行|信用社))$")
    private val debit = Regex("(?:消费(?:支出|金额)?|(?:快捷|自动|成功)?扣款(?:成功|金额)?|支出(?:金额)?|支付成功)\\s*[:：]?\\s*(人民币|CNY|RMB|[¥￥])?\\s*([0-9]{1,3}(?:,[0-9]{3})+(?:\\.[0-9]{1,2})?|[0-9]{1,8}(?:\\.[0-9]{1,2})?)(?![\\d.A-Za-z万亿千]|,\\d)\\s*(元)?")
    private val credit = Regex("(?:收入(?:金额)?|转入(?:金额)?|入账(?:金额)?|到账(?:金额)?|收款(?:金额)?|代发(?:工资|薪酬)?|工资(?:入账|到账)?)\\s*[:：]?\\s*(人民币|CNY|RMB|[¥￥])?\\s*([0-9]{1,3}(?:,[0-9]{3})+(?:\\.[0-9]{1,2})?|[0-9]{1,8}(?:\\.[0-9]{1,2})?)(?![\\d.A-Za-z万亿千]|,\\d)\\s*(元)?")
    private val rejected = Regex("验证码|校验码|动态码|交易失败|扣款失败|支付失败|待支付|未扣款|预计扣款|将扣款|即将扣款|预授权|冲正|退款|退回|撤销|返还|美元|港币|欧元|日元|USD|HKD|\\$", RegexOption.IGNORE_CASE)
    private val account = Regex("尾号|账户|信用卡|储蓄卡|借记卡|卡号|您[的于]|你[的于]")

    fun parse(title: String, body: String): ParsedPayment? {
        if (body.length !in 1..600 || rejected.containsMatchIn(body) || !account.containsMatchIn(body)) return null
        val bankName = bank.find(body)?.groupValues?.get(1)?.takeIf(String::isNotBlank)
            ?: bank.find(title.trim())?.groupValues?.drop(1)?.firstOrNull(String::isNotBlank) ?: return null
        val debits = debit.findAll(body).filter { it.groupValues[1].isNotBlank() || it.groupValues[3].isNotBlank() }
            .mapNotNull { match ->
                runCatching { BigDecimal(match.groupValues[2].replace(",", "")).movePointRight(2).longValueExact() }
                    .getOrNull()?.takeIf { it in 1..9_999_999_999L }
            }.distinct().toList()
        val credits = credit.findAll(body).filter { it.groupValues[1].isNotBlank() || it.groupValues[3].isNotBlank() }
            .mapNotNull { match ->
                runCatching { BigDecimal(match.groupValues[2].replace(",", "")).movePointRight(2).longValueExact() }
                    .getOrNull()?.takeIf { it in 1..9_999_999_999L }
            }.distinct().toList()
        if (debits.isNotEmpty() && credits.isNotEmpty()) return null
        if (debits.isNotEmpty()) {
            return ParsedPayment(PaymentSource.BANK_SMS, debits.singleOrNull() ?: return null, bankName, null, isIncome = false)
        }
        return ParsedPayment(PaymentSource.BANK_SMS, credits.singleOrNull() ?: return null, bankName, null, isIncome = true)
    }
}
