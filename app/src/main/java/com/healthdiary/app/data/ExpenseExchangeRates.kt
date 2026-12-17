package com.healthdiary.app.data

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/** Fetches only a public currency pair; no amounts or records leave the device. */
class ExpenseExchangeRates(context: Context) {
    private val cache = context.getSharedPreferences("expense_exchange_rate", Context.MODE_PRIVATE)
    private val mutex = Mutex()
    private val client = OkHttpClient.Builder().callTimeout(15, TimeUnit.SECONDS).build()
    private val current = MutableStateFlow(ExchangeRateState(rate = runCatching {
        ExpenseExchangeRate.parse(cache.getString("quote", null) ?: error("No cached quote"),
            cache.getLong("fetched_at", 0L))
    }.getOrNull()))
    val state = current.asStateFlow()

    suspend fun refresh(force: Boolean = false) = mutex.withLock {
        val last = current.value.rate?.fetchedAt ?: 0L
        if (!force && current.value.rate?.complete == true &&
            System.currentTimeMillis() - last in 0L..21_600_000L) return@withLock
        current.value = current.value.copy(loading = true, error = null)
        try {
            val raw = withContext(Dispatchers.IO) {
                client.newCall(Request.Builder().url(ENDPOINT).build()).execute().use { response ->
                    check(response.isSuccessful) { "汇率服务暂时不可用" }
                    response.body?.string() ?: error("汇率响应为空")
                }
            }
            val rate = ExpenseExchangeRate.parse(raw, System.currentTimeMillis())
            cache.edit().putString("quote", raw).putLong("fetched_at", rate.fetchedAt).apply()
            current.value = ExchangeRateState(rate)
        } catch (cancelled: CancellationException) {
            current.value = current.value.copy(loading = false)
            throw cancelled
        } catch (_: Exception) {
            current.value = current.value.copy(loading = false, error = "汇率更新失败，请检查网络后重试")
        }
    }

    companion object {
        const val ENDPOINT = "https://api.frankfurter.dev/v2/rates?base=CNY&quotes=USD,EUR,JPY"
    }
}
