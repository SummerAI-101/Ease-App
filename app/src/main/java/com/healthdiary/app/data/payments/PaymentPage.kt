package com.healthdiary.app.data.payments

import java.math.BigDecimal
import java.time.LocalDateTime
import java.time.ZoneId
import java.text.Normalizer

internal data class PaymentPage(
    val cents: Long,
    val source: String,
    val platform: String?,
    val description: String?,
    val merchant: String?,
    val paidAt: Long?,
    val isSuccessPage: Boolean = false,
    val isIncome: Boolean = false,
    val categoryHint: String? = null,
    val candidateCents: List<Long> = emptyList(),
    val manualHint: String? = null
) {
    val detailNote: String get() = (description ?: merchant).orEmpty().trim()
    val note: String get() = withPlatform(description?.let(::shortPaymentProductName) ?: detailNote)

    fun withPlatform(detail: String): String {
        val name = platform ?: return detail
        val suffix = "【$name】"
        if (detail.endsWith(suffix)) return detail
        val body = detail.removePrefix("$name · ").takeUnless { it == name || it == "${name}平台商户" }.orEmpty()
        return body + suffix
    }
}

internal data class ScoredPageText(
    val value: String,
    val heightPx: Int = 0,
    val topPx: Int = 0,
    val leftPx: Int = 0,
    val screenHeight: Int = 0
)

private val productNames = Regex("电动牙刷|牙刷头|牙刷|牙膏|磁吸支架|置物架|海绵擦|手机壳|手机散热器|散热器|体脂秤|智能秤|小土豆|充电线|充电器|数据线|洗衣液|抽纸|电脑包|笔记本包")
private val productDetails = Regex("\\s*[,，;；|]\\s*(?:单价|规格|数量|型号|颜色|尺码)\\s*[:：]?.*$")
private val productBanner = Regex("^(?:\\s*[【\\[][^】\\]]+[】\\]]\\s*)+")

internal fun cleanPaymentProductTitle(title: String): String {
    val product = title.replace(productDetails, "").trim()
    return product.replace(productBanner, "").trim().ifBlank { product }
}

internal fun shortPaymentProductName(title: String): String {
    val product = cleanPaymentProductTitle(title)
    val names = productNames.findAll(product).map { it.value }.distinct().toList()
    if (names.size == 1) return names.single()
    return if (product.length <= 24) product else product.take(24).trimEnd() + "…"
}

internal object PaymentPageParser {
    const val DOUYIN = "com.ss.android.ugc.aweme"
    const val JD = "com.jingdong.app.mall"
    private val shoppingApps = mapOf(
        DOUYIN to "抖音",
        "com.xunmeng.pinduoduo" to "拼多多",
        "com.taobao.taobao" to "淘宝",
        "com.tmall.wireless" to "天猫",
        JD to "京东",
        "com.sankuai.meituan" to "美团",
        "com.sankuai.meituan.takeoutnew" to "美团",
        "me.ele" to "饿了么",
        "com.dianping.v1" to "大众点评",
        "com.taobao.idlefish" to "闲鱼",
        "com.shizhuang.duapp" to "得物",
        "com.xingin.xhs" to "小红书",
        "com.wudaokou.hippo" to "盒马"
    )
    private val knownAppNames = shoppingApps + mapOf(
        PaymentSource.WECHAT.packageName to "微信支付",
        PaymentSource.ALIPAY.packageName to "支付宝",
        "com.sdu.didi.psnger" to "滴滴",
        "com.MobileTicket" to "12306",
        "com.unionpay" to "云闪付",
        "com.ctrip.android.view" to "携程",
        "com.Qunar" to "去哪儿",
        "com.taobao.trip" to "飞猪",
        "com.lucky.luckyclient" to "瑞幸咖啡",
        "com.starbucks.cn" to "星巴克",
        "com.yek.android.kfc.activitys" to "肯德基",
        "com.mcdonalds.gma.cn" to "麦当劳"
    )

    private val money = "(?:\\d{1,3}(?:,\\d{3})+|\\d{1,8})(?:\\.\\d{1,2})?"
    private val moneyWithDecimals = "(?:\\d{1,3}(?:,\\d{3})+|\\d{1,8})\\.\\d{1,2}"
    private val positive = Regex("[¥￥]?\\s*($money)\\s*元?")
    private val debit = Regex("[−–—-]\\s*(?:CNY|RMB|人民币)?\\s*[¥￥]?\\s*($money)\\s*元?", RegexOption.IGNORE_CASE)
    private val credit = Regex("[+＋]\\s*(?:CNY|RMB|人民币)?\\s*[¥￥]?\\s*($money)\\s*元?", RegexOption.IGNORE_CASE)
    private val unsignedBillAmount = Regex("(?:(?:CNY|RMB|人民币)\\s*[¥￥]?\\s*($money)|[¥￥]\\s*($money)\\s*元?|($money)\\s*元|($moneyWithDecimals))", RegexOption.IGNORE_CASE)
    private val billDebitPart = Regex("[−–—-]?(?:CNY|RMB|人民币)?[¥￥]?[\\d.,\\s]*元?", RegexOption.IGNORE_CASE)
    private val billCreditPart = Regex("[+＋]?(?:CNY|RMB|人民币)?[¥￥]?[\\d.,\\s]*元?", RegexOption.IGNORE_CASE)
    private val billUnsignedPart = Regex("(?:CNY|RMB|人民币)?[¥￥]?[\\d.,\\s]*元?", RegexOption.IGNORE_CASE)
    private val amountPunctuation = Regex("\\s*([.,])\\s*")
    // The Chinese OCR can read the 成 in 支付成功 as 戌.
    private val douyinBillSuccess = Regex("(?:支付|付款|交易)\\s*[成戌]\\s*功")
    private val walletDebitSuccess = Regex("^(?:(?:当前|交易|支付|付款|订单)状态\\s*:?\\s*)?(?:(?:交易|支付|付款|扣款)\\s*[成戌]\\s*功|交易完成|支付完成|付款完成|已支付|已付款|已扣款|对方已收钱|已被接收|对方已收款)(?:\\s*[>›〉])?$")
    private val walletBillHeader = Regex("账单详情|账单明细|交易详情|交易明细|收款详情|付款详情|支付详情|入账详情|转账详情|红包详情|零钱明细")
    private val incomeStatus = Regex("你已收款[,，]\\s*资金已存入零钱|(?:(?:支付|付款|收款|扣款|交易|订单|当前)状态\\s*:?\\s*)?(?:(?:收款|入账|转入|到账)\\s*[成戌]\\s*功|已(?:收款|收钱|存入零钱|入账|转入|到账|领取)|收到转账)")
    private val neutralSuccessStatus = Regex("(?:(?:交易|订单|当前)状态\\s*:?\\s*)?(?:交易\\s*[成戌]\\s*功|交易完成)")
    private val debitOnlyMarker = Regex("(?:(?:支付|付款|扣款|当前)状态\\s*:?\\s*)?(?:(?:支付|付款|扣款)\\s*[成戌]\\s*功|已(?:支付|付款|扣款))|^(?:付款方式|支付方式|扣款方式|支付时间|付款时间|扣款时间|实付金额|实付款|实际支付|实际付款|实际扣款)")

    private val statusRejected = Regex("(?:当前状态|交易状态|订单状态)?\\s*:?\\s*(?:退款成功|已退款|退款中|已全额退款|部分退款|已取消|待付款|待支付|交易关闭|交易失败|已关闭|支付失败|付款失败|交易处理中)")
    private val platformNames = listOf("拼多多", "抖音", "淘宝", "天猫", "京东", "美团", "饿了么", "大众点评", "闲鱼", "得物", "小红书", "盒马", "滴滴", "12306", "云闪付")
    private val orderActions = setOf("申请退款", "申请售后", "退款/售后", "再次购买", "再买一单", "联系商家", "交易快照", "订单备注", "订单详情", "订单编号", "订单信息", "商品快照", "再次拼单", "查看物流", "再来一单", "联系骑手", "评价得积分")
    private val paidStatuses = setOf("打包中", "待发货", "已发货", "待收货", "已签收", "已完成", "订单已完成", "订单完成", "付款成功", "交易成功", "交易完成", "配送中", "派件中", "已送达", "已核销", "已使用", "已取餐", "待取餐", "制作中", "已出餐", "已出票", "行程已结束")
    private const val PAID_LABEL = "(?:实付(?:款|金额)?|实际(?:支付|付款)(?:金额)?|实收(?:款|金额)?)"
    private val paidLabel = Regex("^($PAID_LABEL)(?=$|[\\s:¥\\d])\\s*:?\\s*(.*)$")
    private val paidInline = Regex("(?:^|[\\s,;])$PAID_LABEL\\s*:?\\s*([¥]?\\s*$money(?:\\s*元)?)(?=$|[\\s;]|,(?!\\d))")
    private val orderMarkers = orderActions + paidStatuses
    private val jdPaid = Regex("实\\s*付(?:\\s*[款欵]|\\s*金额)?(?!\\s*价)")
    private val jdTotal = Regex("合\\s*[计計汁]")
    private val jdTotalValue = Regex("^\\s*:?\\s*[¥Y￥]?\\s*($money)(?=$|[^\\d.,])")
    private val jdSeparatedCents = Regex("^\\s*:?\\s*[¥Y￥]?\\s*(\\d{1,8})\\s+(\\d{2})(?=$|[^\\d.,])")
    private val jdItemAmount = Regex("到\\s*手\\s*¥\\s*($money)(?=$|[^\\d.,])")
    private val jdOrderDetail = Regex("订\\s*单\\s*(?:编\\s*号|号|信\\s*息)|交\\s*易\\s*快\\s*照")
    private val jdRecommendation = Regex("搭\\s*配\\s*推\\s*荐|猜你喜欢|为你推荐")
    private val orderSection = Regex("^(?:商品总价|订单运费|运费|实付|实际付款|订单信息|订单编号|订单号|搭配推荐)")
    private val productPrice = Regex("(?:到手\\s*)?¥\\s*$money")
    private val receiptHeader = Regex("^(?:[Xx×✕<＜‹〈《く←]\\s*)?(?:账单详情|账单明细|交易详情|交易明细|流水详情|动账详情|收支明细|付款详情|支付详情|收款详情|入账详情|转账详情|红包详情|零钱明细|支付凭证|付款凭证|收款凭证|消费详情|扣款详情|订单详情|订单明细|电子回单|回单详情)(?=$|\\s|全部账单)")
    private val receiptSuccess = Regex("(?:(?:支付|付款|扣款|交易|订单|当前)状态\\s*:?\\s*)?(?:(?:支付|付款|交易|扣款)\\s*[成戌]\\s*功|已(?:支付|付款|扣款|完成|送达|核销|出票)|交易完成|支付完成|付款完成|订单(?:已)?完成|行程已结束|对方已收钱|已被接收)")
    private val otherReceiptStatus = Regex("(?:(?:支付|付款|交易|订单|当前)状态\\s*:?\\s*)?(?:未支付|未付款|支付中|支付失败|扣款失败|退款成功|退款中|已退款|部分退款|待支付|待付款|交易关闭)(?=$|\\s|[:(（])")
    private val foreignCurrency = Regex("美元|美金|港币|港元|日元|欧元|英镑|\\b(?:USD|HKD|JPY|EUR|GBP)\\b|\\$", RegexOption.IGNORE_CASE)
    private val labeledMoney = Regex("(?:[−–—+＋-]\\s*)?(?:人民币|RMB|CNY)?\\s*[¥￥]?\\s*($money)\\s*(?:元)?", RegexOption.IGNORE_CASE)
    private val paidAmountLabels = arrayOf("实付金额", "实付款", "实付", "实际支付金额", "实际付款金额", "实际扣款金额", "实际支付", "实际付款", "实际扣款", "实付总额")
    private val paymentAmountLabels = arrayOf("支付金额", "付款金额", "扣款金额", "消费金额", "交易金额", "支出金额", "记账金额")
    private val incomeAmountLabels = arrayOf("收款金额", "入账金额", "转入金额", "到账金额", "收入金额", "实收金额", "实收款", "实收")
    private val paymentTimeLabels = arrayOf("支付时间", "付款时间", "支付完成时间", "付款时间点", "交易时间", "扣款时间", "消费时间", "记账时间")
    private val receiptTimes = arrayOf("收款时间", "到账时间", "入账时间", "收钱时间", "转入时间", "领取时间")
    private val debitTimes = paymentTimeLabels + "转账时间"
    private val allTimeLabels = receiptTimes + arrayOf("交易时间", "转账时间") + paymentTimeLabels + "创建时间"
    private val merchantLabels = arrayOf("收款方全称", "收款方名称", "收款方", "商户全称", "商户名称", "商家名称", "商户", "商家", "交易对方", "对方户名", "收款商户")
    private val payerLabels = arrayOf("付款方全称", "付款方名称", "付款方", "对方账户", "对方名称", "对方户名", "对方", "转账人", "来自")
    private val descriptionLabels = arrayOf("商品说明", "商品名称", "商品信息", "订单商品", "交易商品", "商品", "交易说明", "转账说明", "收款说明", "摘要", "备注")
    private val categoryHintLabels = arrayOf("账单分类", "交易类型", "消费类型")
    private val receiptDetailLabels = allTimeLabels + merchantLabels + payerLabels + descriptionLabels + categoryHintLabels + arrayOf(
        "当前状态", "交易状态", "订单状态", "订单金额",
        "支付方式", "付款方式", "收款方式", "入账方式", "优惠", "余额", "抖音支付优惠", "退款", "手续费", "支付奖励",
        "商户单号", "交易单号", "收单机构", "清算机构", "账单管理"
    )
    private val headlineMoney = Regex("(?:[+＋]?\\s*[¥￥]\\s*($money)|[+＋]?\\s*($money)\\s*元)")
    private val paymentStatus = Regex("(?:支付|付款|扣款)\\s*[成戌]\\s*功|已(?:支付|付款|扣款)")
    private val ocrLeadingMinus = Regex("^一\\s*([¥￥]?\\s*(?:$moneyWithDecimals|[¥￥]\\s*$money|$money\\s*元)\\s*元?)$")
    private val ocrDecimalDot = Regex("(?<=\\d)[·。•](?=\\d{1,2}(?!\\d))")
    private val ocrCurrencyComma = Regex("(?<=[−–—\\-+＋¥￥]\\s?\\d{1,5}),(?=\\d{2}(?!\\d))")
    private val stickerCategoryHint = Regex("已解锁[\"“]([^\"”]{1,8})[\"”]贴纸")

    private fun normalizeRow(raw: String): String {
        val base = Normalizer.normalize(raw, Normalizer.Form.NFKC)
            .replace(Regex("[\\u200B-\\u200F\\u202A-\\u202E\\u2060\\uFEFF]"), "")
            .replace(Regex("[\\p{Zs}\\t]+"), " ")
            .replace(Regex("(?<=\\d) +(?=[.:])|(?<=[.:]) +(?=\\d)"), "")
            .replace(ocrDecimalDot, ".")
            .replace(ocrCurrencyComma, ".")
            .trim()
        val fixedMinus = ocrLeadingMinus.matchEntire(base)?.groupValues?.get(1)?.let { "-$it" } ?: base
        return fixedMinus
    }

    fun parse(pkg: String, texts: List<String>): PaymentPage? {
        val rows = texts.flatMap { it.lineSequence().toList() }.map(::normalizeRow).filter(String::isNotEmpty)
        if (rows.any { statusRejected.matches(it) }) return null
        val paymentTime = rows.transactionTime(income = false)
        val categoryHint = extractCategoryHint(rows)
        val platform = shoppingApps[pkg]
        val source = when (platform) {
            "抖音" -> "douyin"
            null -> PaymentSource.fromPackage(pkg)?.code ?: "page"
            else -> "shopping"
        }
        if (pkg == DOUYIN) {
            val bill = rows.indexOfFirst { it.contains("账单详情") }
            if (bill >= 0) return (douyinBill(rows.drop(bill + 1)) ?: genericReceipt(rows, source, platform))
                ?.withHint(categoryHint)
        }
        if (platform != null) shoppingOrder(rows, paymentTime, platform)?.let { return it.withHint(categoryHint) }
        if (source in setOf(PaymentSource.WECHAT.code, PaymentSource.ALIPAY.code)) {
            walletReceipt(rows, source, paymentTime)?.let {
                val timed = if (it.isIncome) it.copy(paidAt = rows.transactionTime(income = true)) else it
                return timed.withHint(categoryHint)
            }
        }
        return genericReceipt(rows, source, platform)?.withHint(categoryHint)
    }

    private fun PaymentPage.withHint(hint: String?): PaymentPage =
        if (categoryHint == null && hint != null) copy(categoryHint = hint) else this

    private fun extractCategoryHint(rows: List<String>): String? {
        rows.firstNotNullOfOrNull { stickerCategoryHint.find(it)?.groupValues?.get(1) }?.let { return it }
        return rows.valuesFor(*categoryHintLabels)
            .map { it.trimEnd(' ', '>', '›', '〉') }
            .firstOrNull { it.length in 2..12 && it !in setOf("请选择", "添加", "未分类", "其他") }
    }

    private fun walletReceipt(rows: List<String>, source: String, paymentTime: Long?): PaymentPage? {
        val headerIdx = rows.indexOfFirst { walletBillHeader.containsMatchIn(it) }
        // WeChat also shows “账单详情” as a footer link on the receipt itself.
        if (headerIdx > 0 && rows.take(headerIdx).any { incomeStatus.matches(it) }) {
            walletSuccessPage(rows.take(headerIdx), source, paymentTime)?.let { return it }
        }
        if (headerIdx >= 0) {
            val body = rows.drop(headerIdx + 1)
            val debitSuccess = body.indexOfFirst { walletDebitSuccess.matches(it) }
            val incomeIdx = body.indexOfFirst { incomeStatus.matches(it) }
            val hasDebitMarker = body.any { debitOnlyMarker.containsMatchIn(it) }
            val beforeDetails = body.takeWhile { row -> receiptDetailLabels.none(row::startsWith) }

            // 优先识别明确收款状态（如：已收款、收款成功、已存入零钱、已入账）
            if (incomeIdx >= 1 && !hasDebitMarker) {
                val incomeHeader = body.take(incomeIdx)
                val credits = signedCreditAmounts(incomeHeader)
                val unsignedIncome = if (credits.isEmpty()) unsignedAmounts(incomeHeader) else emptyList()
                val explicit = if (credits.isEmpty() && unsignedIncome.isEmpty()) {
                    body.receiptAmounts(incomeAmountLabels).ifEmpty { body.receiptAmounts(arrayOf("订单金额", "交易金额")) }
                        .mapNotNull { labeledMoney.matchEntire(it)?.groupValues?.get(1)?.let(::cents) }.distinct()
                } else emptyList()
                val primaryHit = credits.singleOrNull() ?: unsignedIncome.singleOrNull()
                val amountIndex = primaryHit?.first
                val amount = primaryHit?.second ?: explicit.singleOrNull()
                if (amount != null) {
                    val counterparty = body.valuesFor(*payerLabels).firstOrNull(::isDescription)
                        ?: amountIndex?.let { idx ->
                            body.getOrNull(idx - 1)?.takeIf(::isDescription)
                                ?: body.drop(idx + 1).take((incomeIdx - idx - 1).coerceAtLeast(0))
                                    .firstOrNull { it != "当前状态" && isDescription(it) }
                        }
                        ?: incomeHeader.firstOrNull { !walletBillHeader.containsMatchIn(it) && isDescription(it) }
                    val description = body.valuesFor(*descriptionLabels).firstOrNull(::isDescription)
                    return PaymentPage(amount, source, null, description, counterparty, paymentTime, isIncome = true)
                }
            }

            if (debitSuccess >= 1) {
                val debitHeader = body.take(debitSuccess)
                val signedDebits = signedAmounts(debitHeader)
                val signedCredits = signedCreditAmounts(debitHeader)
                // OCR 在粗体大号金额上偶尔会丢失短负号（如 -2.30 识成 2.30）；
                // 仅当存在明确付款标记且没有 + 号金额时，允许用状态上方唯一的无符号金额兜底。
                val fallbackUnsigned = if (signedDebits.isEmpty() && signedCredits.isEmpty() && hasDebitMarker) {
                    unsignedAmounts(debitHeader)
                } else emptyList()
                val singleDebit = signedDebits.singleOrNull() ?: fallbackUnsigned.singleOrNull()
                if (singleDebit != null) {
                    val (amountIndex, amount) = singleDebit
                    val headerMerchant = if (source == PaymentSource.WECHAT.code) {
                        body.drop(amountIndex + 1).take((debitSuccess - amountIndex - 1).coerceAtLeast(0))
                            .firstOrNull { it != "当前状态" && isDescription(it) }
                            ?: body.getOrNull(amountIndex - 1)?.takeIf(::isDescription)
                    } else {
                        body.getOrNull(amountIndex - 1)?.takeIf(::isDescription)
                    }
                    val labeledMerchant = body.valuesFor(*merchantLabels).firstOrNull(::isDescription)
                    val merchant = when {
                        headerMerchant != null && labeledMerchant != null && labeledMerchant.contains(headerMerchant) -> headerMerchant
                        else -> labeledMerchant ?: headerMerchant
                    }
                    val description = body.valuesFor(*descriptionLabels).firstOrNull(::isDescription)
                    val platform = platformNames.firstOrNull { name ->
                        listOfNotNull(merchant, description, headerMerchant, body.getOrNull(amountIndex - 1))
                            .any { it.startsWith(name) }
                    }
                    return PaymentPage(amount, source, platform, description, merchant, paymentTime)
                }
                // 中性状态「交易成功」且无付款标记、金额为 + 开头（如支付宝收款/余额宝收益）
                if (!hasDebitMarker && neutralSuccessStatus.matches(body[debitSuccess])) {
                    val singleCredit = signedCredits.singleOrNull()
                    if (singleCredit != null) {
                        val (amountIndex, amount) = singleCredit
                        val counterparty = body.valuesFor(*payerLabels).firstOrNull(::isDescription)
                            ?: body.getOrNull(amountIndex - 1)?.takeIf(::isDescription)
                            ?: body.drop(amountIndex + 1).take((debitSuccess - amountIndex - 1).coerceAtLeast(0))
                                .firstOrNull { it != "当前状态" && isDescription(it) }
                        val description = body.valuesFor(*descriptionLabels).firstOrNull(::isDescription)
                        return PaymentPage(amount, source, null, description, counterparty, paymentTime, isIncome = true)
                    }
                }
            }

            // 账单详情页下滑或状态行缺失时，若顶部仍有明确带符号金额与时间/方式标记，照样识别
            if (incomeIdx < 0 && hasDebitMarker && body.none { otherReceiptStatus.containsMatchIn(it) }) {
                val signedDebits = signedAmounts(beforeDetails)
                val singleDebit = signedDebits.singleOrNull()
                if (singleDebit != null) {
                    val (amountIndex, amount) = singleDebit
                    val headerMerchant = beforeDetails.getOrNull(amountIndex - 1)?.takeIf(::isDescription)
                    val labeledMerchant = body.valuesFor(*merchantLabels).firstOrNull(::isDescription)
                    val merchant = when {
                        headerMerchant != null && labeledMerchant != null && labeledMerchant.contains(headerMerchant) -> headerMerchant
                        else -> labeledMerchant ?: headerMerchant
                    }
                    val description = body.valuesFor(*descriptionLabels).firstOrNull(::isDescription)
                    val platform = platformNames.firstOrNull { name ->
                        listOfNotNull(merchant, description, headerMerchant).any { it.startsWith(name) }
                    }
                    return PaymentPage(amount, source, platform, description, merchant, paymentTime)
                }
            }
            return null
        }
        if (source == PaymentSource.ALIPAY.code) {
            parseAlipaySuccessPage(rows)?.let { payment ->
                return PaymentPage(payment.cents, source, null, null, payment.merchant, paymentTime, isSuccessPage = true)
            }
        }
        return walletSuccessPage(rows, source, paymentTime)
    }

    private fun walletSuccessPage(rows: List<String>, source: String, paymentTime: Long?): PaymentPage? {
        if (rows.any { otherReceiptStatus.containsMatchIn(it) || foreignCurrency.containsMatchIn(it) }) return null
        val incomeIdx = rows.indexOfFirst { incomeStatus.matches(it) }
        val debitIdx = rows.indexOfFirst { walletDebitSuccess.matches(it) }
        val isIncome = incomeIdx >= 0 && debitIdx < 0 && rows.none { debitOnlyMarker.containsMatchIn(it) }
        val statusIdx = if (isIncome) incomeIdx else debitIdx
        if (statusIdx < 0) return null
        val endIdx = rows.indexOfFirst {
            it == "付款方式" || it.startsWith("付款方式:") || it == "支付方式" || it.startsWith("支付方式:") ||
                it == "完成" || it == "返回商家" || it.startsWith("优惠") || it.startsWith("立减")
        }.takeIf { it > statusIdx } ?: minOf(rows.size, statusIdx + 6)
        val window = rows.subList((statusIdx - 3).coerceAtLeast(0), endIdx)
            .filterNot { Regex("优惠|立减|红包|返现|积分|能量|福利|余额").containsMatchIn(it) }
        val amounts = (signedAmounts(window).takeIf { !isIncome }
            ?: signedCreditAmounts(window).takeIf { isIncome }
            ?: emptyList()).map { it.second }.ifEmpty {
            window.mapNotNull { row ->
                headlineMoney.matchEntire(row)?.let { m -> cents(m.groupValues[1].ifBlank { m.groupValues[2] }) }
            }
        }.distinct()
        val amount = amounts.singleOrNull() ?: return null
        val merchant = rows.valuesFor(*(if (isIncome) payerLabels else merchantLabels)).firstOrNull(::isDescription)
            ?: window.firstOrNull {
                !walletDebitSuccess.matches(it) && !incomeStatus.matches(it) &&
                    !headlineMoney.matches(it) && isDescription(it) &&
                    !Regex("能量|优惠|红包|福利|积分|完成|查看账单|支付成功|付款成功|收款成功|已存入零钱").containsMatchIn(it)
            }
        return PaymentPage(amount, source, null, null, merchant, paymentTime, isSuccessPage = true, isIncome = isIncome)
    }

    private fun genericReceipt(rows: List<String>, source: String, knownPlatform: String?): PaymentPage? {
        val header = rows.indexOfFirst { receiptHeader.containsMatchIn(it) }
        val receipt = if (header >= 0) rows.drop(header + 1) else rows
        if (receipt.any { otherReceiptStatus.containsMatchIn(it) || foreignCurrency.containsMatchIn(it) }) return null
        val hasDebitMarker = receipt.any { debitOnlyMarker.containsMatchIn(it) }
        val incomeIdx = receipt.indexOfFirst { incomeStatus.matches(it) }
        val beforeDetails = receipt.takeWhile { row -> receiptDetailLabels.none(row::startsWith) }

        // 1) 通用收款/收入账单识别（如微信/小程序/银行等「账单详情 +5.00 已收款 收款时间」）
        if (!hasDebitMarker) {
            val neutralIdx = receipt.indexOfFirst { neutralSuccessStatus.matches(it) }
            val credits = if (header >= 0) signedCreditAmounts(beforeDetails) else emptyList()
            val isExplicitIncome = incomeIdx >= 0
            val isNeutralCredit = neutralIdx >= 0 && credits.isNotEmpty()
            if (isExplicitIncome || isNeutralCredit) {
                val paidAt = receipt.transactionTime(income = true)
                val explicitAmounts = receipt.receiptAmounts(incomeAmountLabels)
                    .mapNotNull { labeledMoney.matchEntire(it)?.groupValues?.get(1)?.let(::cents) }
                val fallbackOrderAmounts = if (header >= 0 && isExplicitIncome && explicitAmounts.isEmpty() && credits.isEmpty()) {
                    receipt.receiptAmounts(arrayOf("订单金额", "交易金额"))
                        .mapNotNull { labeledMoney.matchEntire(it)?.groupValues?.get(1)?.let(::cents) }
                } else emptyList()
                val unsignedHead = if (header >= 0 && isExplicitIncome && explicitAmounts.isEmpty() && credits.isEmpty() && fallbackOrderAmounts.isEmpty()) {
                    unsignedAmounts(beforeDetails).map { it.second }
                } else emptyList()
                val headlineAmounts = if (explicitAmounts.isEmpty() && credits.isEmpty() && fallbackOrderAmounts.isEmpty() &&
                    unsignedHead.isEmpty() && isExplicitIncome && incomeIdx in beforeDetails.indices) {
                    listOfNotNull(beforeDetails.getOrNull(incomeIdx - 1), beforeDetails.getOrNull(incomeIdx + 1)).mapNotNull {
                        headlineMoney.matchEntire(it)?.let { match -> cents(match.groupValues[1].ifBlank { match.groupValues[2] }) }
                    }
                } else emptyList()
                val creditIndex = credits.singleOrNull()?.first
                val amount = explicitAmounts.distinct().singleOrNull()
                    ?: credits.map { it.second }.distinct().singleOrNull()
                    ?: fallbackOrderAmounts.distinct().singleOrNull()
                    ?: unsignedHead.distinct().singleOrNull()
                    ?: headlineAmounts.distinct().singleOrNull()
                val counterparty = receipt.valuesFor(*payerLabels).firstOrNull(::isDescription)
                    ?: creditIndex?.let { idx -> beforeDetails.getOrNull(idx - 1)?.takeIf(::isDescription) }
                    ?: if (header >= 0) beforeDetails.firstOrNull(::isDescription) else null
                val description = receipt.valuesFor(*descriptionLabels).firstOrNull(::isDescription)
                val incomeMethod = receipt.valuesFor("收款方式", "入账方式", "转入方式").firstOrNull(::isDescription)
                if (amount != null && (header >= 0 || listOf(paidAt, counterparty ?: description, incomeMethod).count { it != null } >= 2)) {
                    val platform = knownPlatform ?: platformNames.firstOrNull { name ->
                        listOfNotNull(counterparty, description, incomeMethod).any { it.startsWith(name) }
                    }
                    return PaymentPage(amount, source, platform, description, counterparty, paidAt, isIncome = true)
                }
            }
        }

        // 2) 通用支出账单识别
        if (incomeIdx >= 0) return null
        val status = receipt.indexOfFirst { receiptSuccess.matches(it) }
        if (status < 0) return null
        val paidAt = receipt.transactionTime(income = false)
        val labeledMerchant = receipt.valuesFor(*merchantLabels).firstOrNull(::isDescription)
        val headerMerchant = if (header >= 0) beforeDetails.firstOrNull {
            !receiptSuccess.matches(it) && !signedAmounts(listOf(it)).any() &&
                !unsignedBillAmount.matches(it) && isDescription(it)
        } else null
        val merchant = when {
            headerMerchant != null && labeledMerchant != null && labeledMerchant.contains(headerMerchant) -> headerMerchant
            else -> labeledMerchant ?: headerMerchant
        }
        val description = receipt.valuesFor(*descriptionLabels).firstOrNull(::isDescription)
        val method = receipt.valuesFor("支付方式", "付款方式", "扣款方式").firstOrNull(::isDescription)
        if (header < 0 && listOf(paidAt, merchant ?: description, method).count { it != null } < 2) return null

        // Explicit actual paid amounts take priority over original totals and individual payment splits.
        val explicit = receipt.receiptAmounts(paidAmountLabels).ifEmpty { receipt.receiptAmounts(paymentAmountLabels) }
        val amounts = if (explicit.isNotEmpty()) {
            explicit.mapNotNull { labeledMoney.matchEntire(it)?.groupValues?.get(1)?.let(::cents) }
        } else {
            val signed = if (header >= 0) signedAmounts(beforeDetails).map { it.second } else emptyList()
            val signedCredit = if (header >= 0) signedCreditAmounts(beforeDetails) else emptyList()
            signed.ifEmpty {
                if (header >= 0 && hasDebitMarker && signedCredit.isEmpty()) {
                    val aboveStatus = if (status in beforeDetails.indices) beforeDetails.take(status) else beforeDetails
                    unsignedAmounts(aboveStatus).map { it.second }
                } else emptyList()
            }.ifEmpty {
                if (!paymentStatus.containsMatchIn(receipt[status]) || status !in beforeDetails.indices) emptyList()
                else listOfNotNull(beforeDetails.getOrNull(status - 1), beforeDetails.getOrNull(status + 1)).mapNotNull {
                    headlineMoney.matchEntire(it)?.let { match -> cents(match.groupValues[1].ifBlank { match.groupValues[2] }) }
                }
            }
        }
        val amount = amounts.distinct().singleOrNull() ?: return null
        val platform = knownPlatform ?: platformNames.firstOrNull { name ->
            listOfNotNull(merchant, description, method, headerMerchant).any { it.startsWith(name) }
        }
        return PaymentPage(amount, source, platform, description, merchant, paidAt)
    }

    private fun List<String>.receiptAmounts(labels: Array<String>): List<String> = mapIndexedNotNull { index, row ->
        val label = labels.firstOrNull { row == it || row.startsWith("$it:") || row.startsWith("$it ") ||
            row.startsWith("$it¥") } ?: return@mapIndexedNotNull null
        val inline = row.drop(label.length).trimStart(' ', ':')
        val parts = (listOf(inline) + drop(index + 1).take(4)).filter(String::isNotBlank)
            .takeWhile { billDebitPart.matches(it) || billCreditPart.matches(it) }
        // Keep unit and decimal fragments from adjacent nodes, and stop at the next field.
        val value = parts.joinToString(" ").replace(amountPunctuation, "$1")
        if (inline.isNotEmpty() && parts.isEmpty()) inline else value
    }

    private fun douyinBill(rows: List<String>): PaymentPage? {
        val incomeIdx = rows.indexOfFirst { incomeStatus.matches(it) }
        if (incomeIdx >= 1 && rows.none { debitOnlyMarker.containsMatchIn(it) }) {
            val header = rows.take(incomeIdx)
            val credit = signedCreditAmounts(header).singleOrNull()
            if (credit != null) {
                val (amountIndex, amount) = credit
                val description = rows.valuesFor(*descriptionLabels).firstOrNull(::isDescription)
                    ?: header.take(amountIndex).lastOrNull { it != "全部账单" && isDescription(it) }
                val paidAt = rows.transactionTime(income = true)
                return PaymentPage(amount, "douyin", "抖音", description, null, paidAt, isIncome = true)
            }
        }
        val success = rows.indexOfFirst { douyinBillSuccess.matches(it) }
        if (success < 1) return null
        // Only the signed amount above the status is the debit. The wallet balance and discount
        // are outside this part of the bill, and an unsigned amount can be income.
        val header = rows.take(success)
        val amounts = signedAmounts(header)
        val (amountIndex, amount) = amounts.singleOrNull() ?: return null
        val description = rows.valuesFor("商品说明", "商品名称").firstOrNull(::isDescription)
            ?: header.take(amountIndex).lastOrNull {
                it != "全部账单" && isDescription(it)
            }
        val paidAt = rows.transactionTime(income = false)
        return PaymentPage(amount, "douyin", "抖音", description, null, paidAt)
    }

    private fun signedAmounts(rows: List<String>): List<Pair<Int, Long>> = rows.mapIndexedNotNull { index, row ->
        if (row.firstOrNull() !in listOf('-', '−', '–', '—')) return@mapIndexedNotNull null
        val amountText = rows.drop(index).take(4).takeWhile(billDebitPart::matches)
            .joinToString(" ").replace(amountPunctuation, "$1").removeSuffix("元").trim()
        debit.matchEntire(amountText)?.groupValues?.get(1)?.let(::cents)?.let { index to it }
    }.distinctBy { it.second }

    private fun signedCreditAmounts(rows: List<String>): List<Pair<Int, Long>> = rows.mapIndexedNotNull { index, row ->
        if (row.firstOrNull() !in listOf('+', '＋')) return@mapIndexedNotNull null
        val amountText = rows.drop(index).take(4).takeWhile(billCreditPart::matches)
            .joinToString(" ").replace(amountPunctuation, "$1").removeSuffix("元").trim()
        credit.matchEntire(amountText)?.groupValues?.get(1)?.let(::cents)?.let { index to it }
    }.distinctBy { it.second }

    private fun unsignedAmounts(rows: List<String>): List<Pair<Int, Long>> = rows.mapIndexedNotNull { index, row ->
        if (row.firstOrNull() in listOf('-', '−', '–', '—', '+', '＋')) return@mapIndexedNotNull null
        val joined = rows.drop(index).take(4).takeWhile {
            it.isNotEmpty() && billUnsignedPart.matches(it) && it.firstOrNull() !in listOf('-', '−', '–', '—', '+', '＋')
        }.joinToString(" ").replace(amountPunctuation, "$1").trim()
        val m = unsignedBillAmount.matchEntire(joined) ?: return@mapIndexedNotNull null
        val raw = m.groupValues.drop(1).firstOrNull(String::isNotBlank) ?: return@mapIndexedNotNull null
        cents(raw)?.let { index to it }
    }.distinctBy { it.second }

    /**
     * 通用兜底识别：当用户主动触发快捷记账，但页面不属于已知模板（或 OCR 丢失符号/关键行）时，
     * 综合字号高度、位置、货币符号、正负号与上下文语义，对页面上所有金额候选打分并提取主金额、
     * 备选金额、收支方向、时间与商户/商品说明，确保任意页面尽可能一次识别成功。
     */
    fun parseUniversal(pkg: String, rawItems: List<ScoredPageText>): PaymentPage? {
        val items = rawItems.flatMap { item ->
            item.value.lineSequence().map { normalizeRow(it) }.filter(String::isNotEmpty)
                .map { item.copy(value = it) }.toList()
        }
        if (items.isEmpty()) return null
        val rows = items.map { it.value }
        val platform = shoppingApps[pkg] ?: knownAppNames[pkg]?.takeUnless {
            pkg == PaymentSource.WECHAT.packageName || pkg == PaymentSource.ALIPAY.packageName
        }
        val source = when (shoppingApps[pkg]) {
            "抖音" -> "douyin"
            null -> PaymentSource.fromPackage(pkg)?.code ?: "page"
            else -> "shopping"
        }
        val categoryHint = extractCategoryHint(rows)

        // 先尝试按规范化行拼接相邻拆分数字（例如 ["¥", "2", ".", "30"] 或 ["-", "2.30"]）
        data class RowEntry(val index: Int, val text: String, val heightPx: Int, val topPx: Int)
        val merged = mutableListOf<RowEntry>()
        var idx = 0
        while (idx < items.size) {
            val cur = items[idx]
            val curText = cur.value
            val isPrefixToken = curText in setOf("-", "−", "–", "—", "+", "＋", "¥", "￥", "RMB", "CNY", "人民币")
            val isSplitNumberHead = Regex("^[−–—\\-+＋]?[¥￥]?\\d{1,7}\\.?$").matches(curText)
            if (isPrefixToken || isSplitNumberHead) {
                val buf = StringBuilder(curText)
                var maxH = cur.heightPx
                var next = idx + 1
                var consumed = 0
                while (next < items.size && consumed < 3) {
                    val part = items[next].value
                    val canAppend = when {
                        part in setOf("¥", "￥") && buf.toString() in setOf("-", "−", "–", "—", "+", "＋", "RMB", "CNY", "人民币") -> true
                        part == "." && buf.isNotEmpty() && buf.last().isDigit() && '.' !in buf -> true
                        part == "元" && buf.any(Char::isDigit) -> true
                        Regex("^\\.\\d{1,2}元?$").matches(part) && buf.any(Char::isDigit) && '.' !in buf -> true
                        Regex("^\\d{1,2}元?$").matches(part) && buf.endsWith(".") -> true
                        Regex("^\\d{1,7}(?:\\.\\d{1,2})?元?$").matches(part) && isPrefixToken && !buf.any(Char::isDigit) -> true
                        else -> false
                    }
                    if (!canAppend) break
                    buf.append(part)
                    if (items[next].heightPx > maxH) maxH = items[next].heightPx
                    next++
                    consumed++
                }
                if (consumed > 0) {
                    merged.add(RowEntry(merged.size, normalizeRow(buf.toString()), maxH, cur.topPx))
                    idx = next
                    continue
                }
            }
            merged.add(RowEntry(merged.size, curText, cur.heightPx, cur.topPx))
            idx++
        }

        val positiveHeights = merged.map { it.heightPx }.filter { it > 0 }.sorted()
        val medianHeight = if (positiveHeights.isNotEmpty()) positiveHeights[positiveHeights.size / 2] else 0
        val recommendStart = merged.indexOfFirst {
            Regex("搭配推荐|猜你喜欢|为你推荐|更多推荐|热销推荐|大家都在买").containsMatchIn(it.text)
        }.let { if (it < 0) Int.MAX_VALUE else it }

        val strongPaidLabel = Regex("实\\s*付(?:\\s*款|\\s*金额|\\s*总额)?|实际(?:支付|付款|扣款)(?:金额)?|应\\s*付(?:款|金额)?|实\\s*收(?:款|金额)?")
        val generalAmountLabel = Regex("支付金额|付款金额|消费金额|交易金额|扣款金额|支出金额|记账金额|收款金额|入账金额|到账金额|转入金额|收入金额|订单金额|合\\s*计|总\\s*计|总\\s*额|总\\s*价|小\\s*计|共\\s*付|车\\s*费|票\\s*价|金\\s*额")
        val noiseLabel = Regex("优惠|共减|已减|立减|满减|抵扣|红包|代金券|优惠券|满\\d+减|返现|补贴|可用余额|账户余额|钱包余额|余额|总资产|可用额度|额度|原价|划线价|市场价|单价|运费|配送费|打包费|包装费|积分|金豆|金币|起送|已省|立省|预计|补贴|尾号|卡号|单号|订单号|编号|手机|电话|客服")
        val unitSuffix = Regex("^\\s*(?:%|折|分|积分|金豆|金币|件|个|份|支|瓶|盒|包|袋|次|天|小时|分钟|秒|年|月|日|岁|kg|g|mg|ml|l|km|m|cm|mm|kcal|大卡|千卡|人|星|条|张|笔|倍|寸|GB|MB|TB)", RegexOption.IGNORE_CASE)
        val statusCue = Regex("(?:支付|付款|交易|扣款|收款|入账|到账|转账)\\s*[成戌]\\s*功|交易完成|支付完成|付款完成|订单(?:已)?完成|已完成|已支付|已付款|已送达|已收款|已收钱|已存入零钱|已入账|已到账|已核销|已出票|行程已结束|待发货|已发货|待收货|已签收|打包中|配送中|派件中")
        val tokenRegex = Regex("([−–—\\-+＋])?\\s*(CNY|RMB|人民币)?\\s*([¥￥])?\\s*($money)(?:\\s*(元))?", RegexOption.IGNORE_CASE)

        data class ScoredCandidate(
            val cents: Long,
            val score: Int,
            val rowIndex: Int,
            val isExplicitCredit: Boolean,
            val isExplicitDebit: Boolean
        )

        val candidates = mutableListOf<ScoredCandidate>()
        for (entry in merged) {
            val text = entry.text
            val prevText = merged.getOrNull(entry.index - 1)?.text.orEmpty()
            val prev2Text = merged.getOrNull(entry.index - 2)?.text.orEmpty()
            val nextText = merged.getOrNull(entry.index + 1)?.text.orEmpty()

            // 跳过纯时间/日期/单号/银行卡尾号行
            if (Regex("^\\d{4}[-/年]\\d{1,2}[-/月]\\d{1,2}").containsMatchIn(text) &&
                !text.contains('¥') && !text.contains('￥') && !text.contains('元')) continue
            if (Regex("^(?:商户单号|交易单号|订单编号|订单号|流水号|参考号)").containsMatchIn(text)) continue

            for (match in tokenRegex.findAll(text)) {
                val start = match.range.first
                val end = match.range.last + 1
                val beforeChar = text.getOrNull(start - 1)
                val afterChar = text.getOrNull(end)
                // 避免拆切长数字串、时间戳（18:00:15）、版本号（1.2.3）或括号内尾号 (8778)
                if (beforeChar != null && (beforeChar.isDigit() || beforeChar == ':' || beforeChar == '.' || beforeChar == '(' || beforeChar == '（')) continue
                if (afterChar != null && (afterChar.isDigit() || afterChar == ':' || afterChar == '.' || afterChar == ')' || afterChar == '）')) continue
                val tail = text.substring(end)
                if (unitSuffix.containsMatchIn(tail)) continue

                val sign = match.groupValues[1]
                val currWord = match.groupValues[2]
                val currSym = match.groupValues[3]
                val numStr = match.groupValues[4]
                val yuan = match.groupValues[5]

                // 排除明显像年份的四位无符号整数
                val hasCurrency = currWord.isNotEmpty() || currSym.isNotEmpty() || yuan.isNotEmpty()
                val hasSign = sign.isNotEmpty()
                val hasDecimal = '.' in numStr
                if (!hasCurrency && !hasSign && !hasDecimal && numStr.length == 4 && numStr.startsWith("20")) continue

                val valueCents = cents(numStr) ?: continue
                var score = 0
                val localPrefix = text.substring((start - 12).coerceAtLeast(0), start)
                val nearbyLabel = "$prevText $localPrefix"

                val hasStrongPaid = strongPaidLabel.containsMatchIn(localPrefix) ||
                    (start <= 2 && strongPaidLabel.containsMatchIn(prevText))
                val hasGeneralLabel = generalAmountLabel.containsMatchIn(localPrefix) ||
                    (start <= 2 && generalAmountLabel.containsMatchIn(prevText))
                val hasNoiseInline = noiseLabel.containsMatchIn(localPrefix)
                val hasNoisePrev = start <= 2 && noiseLabel.containsMatchIn(prevText) && !hasStrongPaid && !hasGeneralLabel

                if (hasStrongPaid) score += 110
                else if (hasGeneralLabel) score += 80

                val isDebitSign = sign in setOf("-", "−", "–", "—")
                val isCreditSign = sign in setOf("+", "＋")
                if (hasSign && !hasNoiseInline) score += 70
                if (hasCurrency) score += 45
                if (hasDecimal) score += 20
                if (!hasCurrency && !hasSign && !hasDecimal && !hasStrongPaid && !hasGeneralLabel) score -= 60

                // 视觉字号加权：账单/支付页的主金额通常远大于普通说明文字
                if (medianHeight > 0 && entry.heightPx > 0) {
                    val ratio = entry.heightPx.toFloat() / medianHeight.toFloat()
                    when {
                        ratio >= 2.4f -> score += 85
                        ratio >= 1.9f -> score += 65
                        ratio >= 1.45f -> score += 35
                    }
                }

                // 状态词邻近加权
                if (statusCue.containsMatchIn(prevText) || statusCue.containsMatchIn(nextText) ||
                    statusCue.containsMatchIn(prev2Text) || statusCue.containsMatchIn(text)) {
                    score += 25
                }

                // 排除/降权优惠、余额、原价、运费、积分等干扰项
                if (hasNoiseInline) score -= 105
                else if (hasNoisePrev) score -= 75
                if (Regex("满\\s*$numStr").containsMatchIn(text)) score -= 110
                if (entry.index >= recommendStart) score -= 55
                // 整行就是干净金额（如 "-2.30" / "¥18.80" / "2.30"）额外加分
                if (match.range.first == 0 && match.range.last == text.lastIndex) score += 18

                candidates.add(ScoredCandidate(valueCents, score, entry.index, isCreditSign && !hasNoiseInline, isDebitSign && !hasNoiseInline))
            }
        }

        val bestByAmount = candidates
            .groupBy { it.cents }
            .mapValues { (_, list) -> list.maxBy { it.score } }
            .values
            .sortedByDescending { it.score }

        val winner = bestByAmount.firstOrNull()?.takeIf { it.score >= 20 } ?: return null
        val otherCandidates = bestByAmount.drop(1).filter { it.score >= 25 }.take(3).map { it.cents }

        val hasDebitCue = rows.any { debitOnlyMarker.containsMatchIn(it) } ||
            rows.any { Regex("实付|实付款|付款方式|支付方式|已支付|已付款|支付成功|付款成功|支出").containsMatchIn(it) }
        val hasIncomeCue = rows.any { incomeStatus.containsMatchIn(it) } ||
            rows.any { Regex("收款金额|入账金额|到账金额|转入金额|收入金额|收款时间|入账时间|到账时间|收款方式|已存入零钱|收到转账|发薪|代发工资").containsMatchIn(it) }
        val isIncome = when {
            winner.isExplicitCredit && !hasDebitCue -> true
            winner.isExplicitDebit -> false
            hasIncomeCue && !hasDebitCue -> true
            else -> false
        }

        val paidAt = rows.transactionTime(isIncome, allowUnlabeled = true)

        val labeledDescription = rows.valuesFor(*descriptionLabels).firstOrNull(::isDescription)
        val labeledMerchant = rows.valuesFor(*(if (isIncome) payerLabels else merchantLabels)).firstOrNull(::isDescription)
        val nearbyTitle = run {
            val around = listOfNotNull(
                merged.getOrNull(winner.rowIndex - 1)?.text,
                merged.getOrNull(winner.rowIndex - 2)?.text,
                merged.getOrNull(winner.rowIndex + 1)?.text
            )
            around.firstOrNull { row ->
                isDescription(row) &&
                    !statusCue.matches(row) &&
                    !walletBillHeader.containsMatchIn(row) &&
                    !strongPaidLabel.matches(row) &&
                    !generalAmountLabel.matches(row) &&
                    !noiseLabel.containsMatchIn(row) &&
                    !Regex("^[−–—\\-+＋¥￥\\d.,\\s元]+$").matches(row)
            }
        }
        val merchant = when {
            nearbyTitle != null && labeledMerchant != null && labeledMerchant.contains(nearbyTitle) -> nearbyTitle
            else -> labeledMerchant ?: nearbyTitle
        }
        val detectedPlatform = platform ?: platformNames.firstOrNull { name ->
            listOfNotNull(merchant, labeledDescription, nearbyTitle).any { it.startsWith(name) }
        }
        return PaymentPage(
            cents = winner.cents,
            source = source,
            platform = detectedPlatform,
            description = labeledDescription,
            merchant = merchant,
            paidAt = paidAt,
            isIncome = isIncome,
            categoryHint = categoryHint,
            candidateCents = otherCandidates
        )
    }

    // OCR may split a label, date and time across separate nodes. Never pair an
    // unrelated timestamp with a label by skipping arbitrary intervening text.
    private val stampPattern = Regex(
        """(?<!\d)(\d{4})\s*[-年/.]\s*(\d{1,2})\s*[-月/.]\s*(\d{1,2})(?:\s*日\s*|\s+)(\d{1,2})\s*:\s*(\d{2})(?:\s*:\s*(\d{2}))?(?!\d|\s*:)"""
    )
    private val timeLabelPattern = Regex(
        allTimeLabels.distinct().joinToString("|") { it.toList().joinToString("""\s*""") }
    )
    private val spacing = Regex("""\s+""")

    private fun MatchResult.millis(): Long? = runCatching {
        val (y, m, d, h, min, sec) = destructured
        LocalDateTime.of(y.toInt(), m.toInt(), d.toInt(), h.toInt(), min.toInt(), sec.toIntOrNull() ?: 0)
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }.getOrNull()

    private fun List<String>.transactionTime(income: Boolean, allowUnlabeled: Boolean = false): Long? {
        val text = joinToString(" ")
        val labels = timeLabelPattern.findAll(text).toList()
        val stamps = stampPattern.findAll(text).toList()
        if (labels.isEmpty()) {
            return if (allowUnlabeled) stamps.mapNotNull { it.millis() }.distinct().singleOrNull() else null
        }
        // Some accessibility trees emit the two columns in order, labels first.
        val columns = labels.size == stamps.size && labels.size > 1 &&
            labels.last().range.last < stamps.first().range.first &&
            timeLabelPattern.replace(stampPattern.replace(text.substring(labels.first().range.first,
                stamps.last().range.last + 1), ""), "").all { it.isWhitespace() || it == ':' }
        val values = labels.mapIndexedNotNull { index, label ->
            val stamp = if (columns) stamps[index] else {
                var start = label.range.last + 1
                while (start < text.length && (text[start].isWhitespace() || text[start] == ':')) start++
                stampPattern.matchAt(text, start) ?: return@mapIndexedNotNull null
            }
            val time = stamp.millis() ?: return@mapIndexedNotNull null
            label.value.replace(spacing, "") to time
        }
        // A recipient's credit can occur minutes or days after the sender's transfer.
        // Keep conflicting values for the same field ambiguous.
        for (label in if (income) allTimeLabels else debitTimes) {
            val times = values.filter { it.first == label }.map { it.second }.distinct()
            if (times.isNotEmpty()) return times.singleOrNull()
        }
        return null
    }

    internal fun incomeTime(texts: List<String>): Long? =
        texts.map(::normalizeRow).transactionTime(income = true)

    private fun shoppingOrder(allRows: List<String>, paidAt: Long?, platform: String): PaymentPage? {
        val isJd = platform == "京东"
        val recommendationIndex = if (isJd) allRows.indexOfFirst { jdRecommendation.containsMatchIn(it) } else -1
        val rows = if (recommendationIndex < 0) allRows else allRows.take(recommendationIndex) +
            allRows[recommendationIndex].substring(0, jdRecommendation.find(allRows[recommendationIndex])!!.range.first)
        val jdMarker = if (isJd) rows.indexOfFirst { jdPaid.containsMatchIn(it) } else -1
        val knownJdDetails = isJd && rows.any { jdOrderDetail.containsMatchIn(it) }
        val jdPaidRow = if (jdMarker >= 0) jdMarker else if (knownJdDetails && rows.any { it.contains("共减") }) {
            rows.indexOfFirst { jdTotal.containsMatchIn(it) }
        } else -1
        val jdOrderTotal = if (jdPaidRow >= 0 && knownJdDetails) {
            val itemAmount = rows.take(jdPaidRow).joinToString(" ").let { text ->
                jdItemAmount.findAll(text).mapNotNull { cents(it.groupValues[1]) }.distinct().singleOrNull()
            }
            val section = rows.subList((jdPaidRow - 5).coerceAtLeast(0), (jdPaidRow + 8).coerceAtMost(rows.size))
                .joinToString(" ")
            readJdTotal(section, itemAmount)
        } else null
        if (rows.none { row -> row.split(' ', ',', ';').any { it in orderMarkers } } &&
            !(jdPaidRow >= 0 && knownJdDetails)) return null
        val marker = rows.indexOfFirst { paidLabel.matches(it) || paidInline.containsMatchIn(it) }
            .takeIf { it >= 0 } ?: jdPaidRow
        if (marker < 0) return null
        val amounts = if (jdOrderTotal != null) listOf(jdOrderTotal) else rows.flatMapIndexed { index, row ->
            val value = paidLabel.matchEntire(row)?.groupValues?.get(2)
            var end = index
            val separate = when (value) {
                "" -> rows.getOrNull(++end)?.let { next ->
                    if (next == "¥") next + rows.getOrNull(++end).orEmpty() else next
                }
                "¥" -> value + rows.getOrNull(++end).orEmpty()
                else -> value
            }
            val decimals = rows.getOrNull(end + 1)?.let { next ->
                val fraction = if (next == ".") "." + rows.getOrNull(end + 2).orEmpty() else next
                Regex("^\\.\\d{1,2}(?=$|\\s|[（(])").find(fraction)?.value
            }
            fun complete(number: String): String = if ('.' !in number && decimals != null) number + decimals else number
            val jdLabel = if (isJd) jdPaid.find(row) else null
            if (jdLabel != null) {
                val details = listOf(row.substring(jdLabel.range.last + 1)) + rows.drop(index + 1).take(7)
                    .takeWhile { !orderSection.containsMatchIn(it) && !it.startsWith("支付方式") }
                val total = readJdTotal(details.joinToString(" "))
                if (total != null) return@flatMapIndexed listOf(BigDecimal.valueOf(total, 2).toPlainString())
                if (details.any { it.contains("共减") || it.contains("合计") }) return@flatMapIndexed emptyList()
            }
            listOfNotNull(separate?.let { positive.matchEntire(it)?.groupValues?.get(1) }?.let(::complete)) +
                paidInline.findAll(row).mapNotNull { positive.matchEntire(it.groupValues[1])?.groupValues?.get(1)?.let(::complete) }
        }.mapNotNull(::cents).distinct()
        val amount = amounts.singleOrNull() ?: return null
        val product = rows.valuesFor("商品名称", "商品信息").firstOrNull(::isDescription) ?: run {
            val beforeAmount = rows.take(marker)
            val action = beforeAmount.indexOfFirst { it in setOf("分享商品", "申请退款", "申请售后", "退款/售后", "定制详情", "卖了换钱") ||
                it.startsWith("实付价") || orderSection.containsMatchIn(it) }
                .takeIf { it >= 0 } ?: marker
            val productRow = (action - 1 downTo (action - 14).coerceAtLeast(0)).firstOrNull { index ->
                productPrice.containsMatchIn(rows[index]) && nameAtPrice(rows, index) != null
            }
            productRow?.let { index ->
                val sku = rows.drop(index + 1).take(action - index - 1).firstOrNull { it.contains('/') && isDescription(it) }
                if (platform == "抖音" && sku != null) sku.substringBefore('/').trim() else nameAtPrice(rows, index)
            }
        }
        return PaymentPage(amount, if (platform == "抖音") "douyin" else "shopping", platform, product, null, paidAt)
    }

    private fun readJdTotal(text: String, itemAmount: Long? = null): Long? {
        val normalized = text.replace(Regex("(?<=\\d)\\s*[.·。]\\s*(?=\\d)"), ".")
        return jdTotal.findAll(normalized).mapNotNull { label ->
            val tail = normalized.substring(label.range.last + 1)
            val separated = jdSeparatedCents.find(tail)
            if (separated != null) {
                val combined = cents("${separated.groupValues[1]}.${separated.groupValues[2]}")
                if (combined == itemAmount) return@mapNotNull combined
                return@mapNotNull null
            }
            jdTotalValue.find(tail)?.groupValues?.get(1)?.let(::cents)
        }.distinct().singleOrNull()
    }

    private fun nameAtPrice(rows: List<String>, index: Int): String? {
        val prefix = rows[index].substringBefore('¥').removeSuffix("到手").trim().trimEnd('›', '〉', '⌄', '∨')
        return (prefix.takeIf(::isProductTitle) ?: rows.getOrNull(index - 1)?.takeIf(::isProductTitle))
    }

    private fun isProductTitle(value: String) = isDescription(value) &&
        !Regex("^(?:到手|实付|数量|规格|运费|商品总价|支持|共减|已优惠|合计|收货|物流|订单|退款)").containsMatchIn(value) &&
        !value.endsWith("旗舰店")

    private fun List<String>.valuesFor(vararg labels: String): List<String> = flatMapIndexed { index, row ->
        labels.mapNotNull { label ->
            when {
                row == label -> getOrNull(index + 1)
                row.startsWith("$label：") || row.startsWith("$label:") -> row.drop(label.length + 1).trim()
                row.startsWith("$label ") -> row.drop(label.length).trim()
                else -> null
            }
        }
    }

    private fun isDescription(value: String) = value.length in 2..160 && value.any(Char::isLetter) &&
        !Regex("^(商户单号|交易单号|订单号|订单编号|订单备注|无备注|付款方式|支付时间|收款时间|入账时间|到账时间|当前状态|交易状态|订单金额|展开更多|在线帮助|常见问题|全部账单|更多|联系商家)").containsMatchIn(value)

    private fun cents(number: String) = runCatching {
        BigDecimal(number.replace(",", "")).movePointRight(2).longValueExact().takeIf { it in 1..9_999_999_999L }
    }.getOrNull()
}
