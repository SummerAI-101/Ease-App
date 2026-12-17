package com.healthdiary.app.data.payments

import java.math.BigDecimal
import java.math.RoundingMode
import java.security.MessageDigest

enum class PaymentSource(val packageName: String, val label: String, val code: String) {
    WECHAT("com.tencent.mm", "微信支付", "wechat"),
    ALIPAY("com.eg.android.AlipayGphone", "支付宝", "alipay"),
    BANK_SMS("", "银行短信", "sms");

    val noteTag: String? get() = if (this == BANK_SMS) null else "【$label】"

    internal fun isUnfilledNote(note: String?): Boolean {
        val tag = noteTag ?: return false
        return note.isNullOrBlank() || note == tag ||
            (note.endsWith("（待补充）") && (note == "$label（待补充）" || note.startsWith("$label · ")))
    }

    companion object {
        fun fromPackage(name: String) = entries.firstOrNull { it.packageName.isNotEmpty() && it.packageName == name }
        fun fromUid(uid: String) = entries.firstOrNull { uid.startsWith("auto-pay:${it.code}:") }
    }
}

internal fun paymentEditorNote(uid: String, note: String?): String {
    val source = PaymentSource.fromUid(uid)
    return if (source?.isUnfilledNote(note) == true) source.noteTag.orEmpty() else note.orEmpty()
}

data class ParsedPayment(
    val source: PaymentSource,
    val cents: Long,
    val merchant: String?,
    val orderId: String?,
    val isIncome: Boolean = false,
    val isRefund: Boolean = false
) {
    // Keep the v313 payment fingerprint so upgrading cannot duplicate an old receipt.
    val signature: String get() {
        val kind = if (isIncome) "income" else "false"
        return paymentHash("${source.code}|$kind|$cents|${merchant.orEmpty()}|${orderId.orEmpty()}|")
    }
    val initialNote: String get() = source.noteTag
        ?: (source.label + merchant?.let { " · $it" }.orEmpty() + "（待补充）")
}

internal fun paymentHash(value: String): String = MessageDigest.getInstance("SHA-256")
    .digest(value.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

/** Parse explicit successful CNY debits and credits locally. Never infer what was purchased. */
object PaymentNotificationParser {
    private const val NUMBER = "(?:\\d{1,3}(?:,\\d{3})+|\\d{1,8})(?:\\.\\d{1,2})?(?![\\d.A-Za-z]|,\\d|[万億亿千])"
    private val actual = Regex("(?:实付(?:款|金额)?|实际(?:支付|付款)(?:金额)?|支付金额|付款金额|消费金额|扣款金额)\\s*[:：]?\\s*(?:人民币|RMB|CNY)?\\s*[¥￥]?\\s*($NUMBER)", RegexOption.IGNORE_CASE)
    private val incomeActual = Regex("(?:收款金额|入账金额|到账金额|转入金额|收入金额|实收金额)\\s*[:：]?\\s*(?:人民币|RMB|CNY)?\\s*[¥￥]?\\s*($NUMBER)", RegexOption.IGNORE_CASE)
    private val debit = Regex("(?:支付成功|付款成功|成功付款|扣款成功|成功扣款|已付款|已支付|消费|支出|付款)\\s*[:：]?\\s*[¥￥]?\\s*($NUMBER)\\s*(?:元|人民币|[，,。；;\\n]|$)")
    private val credit = Regex("(?:收款成功|成功收款|收款到账|二维码收款|收钱码收款|微信支付收款|已收款|收到转账|收款|入账|到账|转入|收入)\\s*[:：]?\\s*[+＋]?\\s*[¥￥]?\\s*($NUMBER)\\s*(?:元|人民币|[，,。；;\\n]|$)")
    private val currency = Regex("[¥￥]\\s*($NUMBER)|(?<![\\d.A-Za-z,])($NUMBER)\\s*元")
    private val success = Regex("支付成功|付款成功|成功付款|成功支付|扣款成功|成功扣款|已付款|已支付|已消费|已支出|向.{1,60}付款")
    private val incomeSuccess = Regex("收款成功|成功收款|收款到账|已收款|收到转账|二维码收款|收钱码收款|微信支付收款|转入成功|入账成功|已入账|已到账")
    private val rejected = Regex("未支付|未付款|未扣款|支付失败|付款失败|扣款失败|支付未成功|付款未成功|支付中|待支付|待付款|等待付款|取消支付|交易关闭|退款失败|退款申请|退款中|退款处理中|验证码|余额不足|还款提醒|待还款")
    private val refundNotice = Regex("退款|退回|退还")
    private val foreign = Regex("美元|美金|港币|港元|日元|欧元|英镑|USD|HKD|JPY|EUR|GBP|\\$", RegexOption.IGNORE_CASE)
    private val merchantPattern = Regex("(?:商户全称|商户名称|收款方名称|商家名称|商家|付款给|付款方名称|付款方|来自)\\s*[:：]\\s*([^\\n，,。；;]{1,60})")
    private val orderPattern = Regex("(?:交易单号|订单号|订单编号|商户单号)\\s*[:：]\\s*([A-Za-z0-9_-]{8,64})")
    // Alipay's actual transaction alerts do not say “支付成功”. Bind the amount to
    // the completed debit/credit sentence, so reward points and account balances cannot win.
    private val alipayNotice = Regex("(?:^|\\n)[你您](?:在([^\\n]{1,60}?)有一笔|有一笔)\\s*($NUMBER)\\s*元的(?:支出|免密[/／]自动扣款支付|免密支付|自动扣款支付)(?=[，,。；;\\n]|$)")
    private val alipayIncomeNotice = Regex("(?:^|\\n)[你您](?:收到([^\\n]{1,60}?)一笔|有一笔)\\s*($NUMBER)\\s*元的(?:收入|收款|转入|转账)(?=[，,。；;\\n]|$)")

    internal fun parseReceipt(packageName: String, title: String, texts: List<String>): ParsedPayment? {
        val source = PaymentSource.fromPackage(packageName) ?: return null
        val all = (listOf(title) + texts).distinct().joinToString("\n")
        if (!refundNotice.containsMatchIn(all)) return parse(packageName, title, texts)
        if (all.length > 4096 || rejected.containsMatchIn(all) || foreign.containsMatchIn(all) ||
            Regex("部分|预计|待到账|未到账|退款未|尚未|未退款|未成功|正在|审核|申请|处理中|失败|撤销").containsMatchIn(all)) return null
        if (source == PaymentSource.WECHAT && !Regex("^(微信支付|退款通知|微信支付退款通知)$").matches(title.trim())) return null
        if (source == PaymentSource.ALIPAY && !Regex("^(支付宝|交易提醒|退款通知|退款成功|退款到账通知)$").matches(title.trim())) return null
        if (!Regex("退款成功|退款已到账|退款到账成功|已全额退款|已成功退款|已退款|已原路退回").containsMatchIn(all)) return null
        val order = orderPattern.findAll(all).map { it.groupValues[1] }.distinct().singleOrNull() ?: return null
        val amount = Regex("""(?:退款金额|退款成功|退款已到账|已全额退款|已成功退款|已退款|已原路退回|退款)\s*[:：]?\s*(?:(?:人民币|[¥￥])\s*($NUMBER)|($NUMBER)\s*元)""")
            .findAll(all).map { it.groupValues[1].ifEmpty { it.groupValues[2] }.replace(",", "").toBigDecimal().movePointRight(2).longValueExact() }
            .distinct().singleOrNull() ?: return null
        return ParsedPayment(source, amount, null, order, isRefund = true).takeIf { amount > 0 }
    }

    fun parse(packageName: String, title: String, texts: List<String>): ParsedPayment? {
        val source = PaymentSource.fromPackage(packageName) ?: return null
        val body = texts.distinct().joinToString("\n").take(4096).replace('＄', '$')
        val header = title.trim().take(120)
        val all = "$header\n$body"
        val notices = if (source == PaymentSource.ALIPAY && header == "交易提醒") alipayNotice.findAll(body).toList() else emptyList()
        val incomeNotices = if (source == PaymentSource.ALIPAY && header == "交易提醒") alipayIncomeNotice.findAll(body).toList() else emptyList()
        // Refund messages can quote an original payment amount. Ignore the whole message.
        if (refundNotice.containsMatchIn(all) || rejected.containsMatchIn(all) || foreign.containsMatchIn(all)) return null

        val isDebitMatch = success.containsMatchIn(all) || notices.isNotEmpty()
        val isIncomeMatch = !isDebitMatch && (incomeSuccess.containsMatchIn(all) || incomeNotices.isNotEmpty())
        if (!isDebitMatch && !isIncomeMatch) return null
        if (isDebitMatch && Regex("到账|红包|收到").containsMatchIn(all)) return null

        // Ordinary WeChat conversations must not be treated as payment/receipt notices.
        if (source == PaymentSource.WECHAT &&
            !Regex("微信支付|微信收款助手|收款通知|二维码收款|支付凭证|交易提醒").containsMatchIn(header) &&
            !(header in setOf("微信", "WeChat") && Regex("^(?:微信支付|微信收款助手)\\s*[:：\\n]").containsMatchIn(body))) return null

        if (isIncomeMatch) {
            val primaryValues = incomeActual.findAll(all).map { it.groupValues[1] }.toList()
            if (primaryValues.isEmpty() && Regex("收款金额|入账金额|到账金额|转入金额").containsMatchIn(all)) return null
            val labeled = primaryValues.ifEmpty { credit.findAll(all).map { it.groupValues[1] }.toList() } + incomeNotices.map { it.groupValues[2] }
            if (labeled.isEmpty() && Regex("余额|优惠|积分|尾号|订单金额|账单金额").containsMatchIn(all)) return null
            val raw = labeled.ifEmpty { currency.findAll(all).map { it.groupValues[1].ifBlank { it.groupValues[2] } }.toList() }
            val values = raw.map { toCents(it) }
            if (values.any { it == null }) return null
            val cents = values.distinct().singleOrNull() ?: return null
            val merchant = (merchantPattern.find(body)?.groupValues?.get(1) ?: incomeNotices.firstOrNull()?.groupValues?.get(1))
                ?.trim()?.takeIf { it.isNotBlank() }
            val order = orderPattern.find(body)?.groupValues?.get(1)
            return ParsedPayment(source, cents, merchant, order, isIncome = true)
        }

        val primaryValues = actual.findAll(all).map { it.groupValues[1] }.toList()
        if (primaryValues.isEmpty() && Regex("实付|实际支付|实际付款|支付金额|付款金额").containsMatchIn(all)) return null
        val labeled = primaryValues.ifEmpty { debit.findAll(all).map { it.groupValues[1] }.toList() } + notices.map { it.groupValues[2] }
        if (labeled.isEmpty() && Regex("余额|优惠|积分|尾号|订单金额|账单金额").containsMatchIn(all)) return null
        val raw = labeled.ifEmpty { currency.findAll(all).map { it.groupValues[1].ifBlank { it.groupValues[2] } }.toList() }
        val values = raw.map { toCents(it) }
        if (values.any { it == null }) return null
        val cents = values.distinct().singleOrNull() ?: return null
        val merchant = (merchantPattern.find(body)?.groupValues?.get(1) ?: notices.firstOrNull()?.groupValues?.get(1))
            ?.trim()?.takeIf { it.isNotBlank() }
        val order = orderPattern.find(body)?.groupValues?.get(1)
        return ParsedPayment(source, cents, merchant, order, isIncome = false)
    }

    private fun toCents(raw: String): Long? = runCatching {
        BigDecimal(raw.replace(",", "")).setScale(2, RoundingMode.UNNECESSARY)
            .movePointRight(2).longValueExact().takeIf { it in 1..9_999_999_999L }
    }.getOrNull()
}

data class PaymentNotificationEvent(
    val key: String, val packageName: String, val title: String, val texts: List<String>,
    val postedAt: Long, val eventTime: Long = 0L, val fromSuccessPage: Boolean = false,
    val bankSms: ParsedPayment? = null
)

internal fun parseAlipaySuccessPage(texts: List<String>): ParsedPayment? {
    val rows = texts.map { it.trim() }.filter { it.isNotEmpty() }
    val header = rows.indexOfFirst { it == "支付成功" || it == "付款成功" }
    val method = rows.indexOfFirst { it == "付款方式" || it.startsWith("付款方式：") }
    if (header < 0 || method <= header) return null
    val receipt = rows.subList(header + 1, method)
    val money = Regex("[¥￥]\\s*(\\d{1,8}(?:\\.\\d{1,2})?)")
    val amounts = receipt.mapNotNull { money.matchEntire(it)?.groupValues?.get(1) }
    val primary = amounts.firstOrNull() ?: return null
    if (amounts.any { it.toBigDecimal().compareTo(primary.toBigDecimal()) != 0 }) return null
    val merchant = receipt.lastOrNull {
        it.any { char -> char in '\u4e00'..'\u9fff' } && it.length <= 60 &&
            !Regex("能量|优惠|红包|福利|积分|支付成功").containsMatchIn(it)
    }
    return PaymentNotificationParser.parse(PaymentSource.ALIPAY.packageName, "支付成功",
        listOfNotNull("实际支付金额：¥$primary", merchant?.let { "商户名称：$it" }))
}
