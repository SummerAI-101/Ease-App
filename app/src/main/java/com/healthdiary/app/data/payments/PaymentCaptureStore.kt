package com.healthdiary.app.data.payments

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PaymentCaptureConfig(
    val enabled: Boolean = false, val owner: String = "", val enabledAt: Long = 0,
    val wechat: Boolean = true, val alipay: Boolean = true, val alipayPage: Boolean = false,
    val bankSms: Boolean = false
) {
    fun accepts(source: PaymentSource) = when (source) {
        PaymentSource.WECHAT -> wechat
        PaymentSource.ALIPAY -> alipay
        PaymentSource.BANK_SMS -> bankSms
    }
}

/** Device permission/configuration is intentionally separate from portable account settings. */
class PaymentCaptureStore(context: Context) {
    private val preferences = context.getSharedPreferences("payment_capture_v1", Context.MODE_PRIVATE)
    private val mutable = MutableStateFlow(PaymentCaptureConfig(
        preferences.getBoolean("enabled", false), preferences.getString("owner", "").orEmpty(),
        preferences.getLong("since", 0), preferences.getBoolean("wechat", true), preferences.getBoolean("alipay", true),
        preferences.getBoolean("alipay_page", false), preferences.getBoolean("bank_sms", false)))
    val state = mutable.asStateFlow()
    private val failure = MutableStateFlow(preferences.getString("failure_owner", null)?.let { owner ->
        preferences.getString("failure_text", "").orEmpty().takeUnless { it.contains("退款") }?.let { owner to it }
    })
    val lastFailure = failure.asStateFlow()
    private val pageStatus = MutableStateFlow(preferences.getString("page_status", null))
    val lastPageStatus = pageStatus.asStateFlow()

    fun reportPageStatus(status: String) {
        pageStatus.value = status
        preferences.edit().putString("page_status", status).apply()
    }
    @Synchronized fun update(change: (PaymentCaptureConfig) -> PaymentCaptureConfig) = save(change(mutable.value))
    @Synchronized fun reportFailure(owner: String, payment: ParsedPayment) {
        val amount = java.math.BigDecimal.valueOf(payment.cents, 2).toPlainString()
        val text = "${payment.source.label}付款 ¥$amount 未能自动处理，请核对账单后手动补记。"
        failure.value = owner to text
        preferences.edit().putString("failure_owner", owner).putString("failure_text", text).apply()
    }
    @Synchronized fun clearFailure() {
        failure.value = null
        preferences.edit().remove("failure_owner").remove("failure_text").apply()
    }
    @Synchronized fun save(value: PaymentCaptureConfig) {
        check(preferences.edit().putBoolean("enabled", value.enabled).putString("owner", value.owner)
            .putLong("since", value.enabledAt).putBoolean("wechat", value.wechat).putBoolean("alipay", value.alipay)
            .putBoolean("alipay_page", value.alipayPage).putBoolean("bank_sms", value.bankSms).commit())
        mutable.value = value
    }
}
