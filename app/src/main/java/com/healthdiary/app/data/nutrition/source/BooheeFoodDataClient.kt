package com.healthdiary.app.data.nutrition.source

import com.healthdiary.app.data.ai.awaitAiPayload
import com.healthdiary.app.data.nutrition.NutritionEntry
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

internal const val SOURCE_BOOHEE = "薄荷健康"
private val booheeZone = ZoneId.of("Asia/Shanghai")

internal fun NutritionSourceState.booheeDailyLimitReached(at: Long): Boolean =
    lastStatus == SourceStatus.DAILY_LIMIT && lastCheckedAt > 0 &&
        Instant.ofEpochMilli(lastCheckedAt).atZone(booheeZone).toLocalDate() ==
        Instant.ofEpochMilli(at).atZone(booheeZone).toLocalDate()

data class BooheeNutrient(val name: String, val value: Double, val unit: String)

internal class BooheeApiException(val status: SourceStatus) : IOException(status.label)

/** Thin client for https://ai.boohee.com/docs/ (food search and detail). */
class BooheeFoodDataClient(private val apiKey: String) : FoodDataClient {
    override suspend fun search(name: String, limit: Int): List<NutritionEntry> {
        val keyword = name.trim()
        if (keyword.isEmpty() || keyword.length > 30 || limit <= 0) return emptyList()
        val parameter = if (keyword.length == 13 && keyword.all { it in '0'..'9' }) "barcode" else "keyword"
        val data = request("search", parameter to keyword, "per_page" to limit.coerceAtMost(50).toString(),
            "with_units" to "true")
        return parseFoods(data)
    }

    suspend fun detail(code: String): List<BooheeNutrient> =
        parseNutrients(request("detail", "code" to code, "with_ingredients" to "true"))

    private suspend fun request(endpoint: String, vararg params: Pair<String, String>): JSONObject {
        val url = baseUrl.newBuilder().addPathSegment(endpoint).apply {
            params.forEach { (key, value) -> addQueryParameter(key, value) }
        }.build()
        val response = try {
            http.newCall(Request.Builder().url(url).header("X-Api-Key", apiKey)
                .header("Accept", "application/json").build()).awaitAiPayload()
        } catch (_: IOException) {
            throw BooheeApiException(SourceStatus.NETWORK)
        } catch (_: IllegalArgumentException) {
            throw BooheeApiException(SourceStatus.BAD_KEY)
        }
        val root = runCatching { JSONObject(response.body) }.getOrNull()
        val status = responseStatus(response.code, root)
        if (status != SourceStatus.OK) throw BooheeApiException(status)
        return root?.optJSONObject("data") ?: JSONObject()
    }

    companion object {
        private val baseUrl = "https://api.boohee.com/open-apis/v1/food/".toHttpUrl()
        private val http = OkHttpClient.Builder().callTimeout(3, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false).followRedirects(false).build()
        private val quota = Regex("配额|额度|调用次数|请求次数|今日.*上限|每日.*上限|quota|daily.*limit", RegexOption.IGNORE_CASE)
        private val rate = Regex("频繁|频率|限流|qps|rate limit|too many requests", RegexOption.IGNORE_CASE)
        private val auth = Regex("认证凭证|API[ -]?KEY|未授权|无权访问|鉴权|unauthorized|invalid token", RegexOption.IGNORE_CASE)

        internal fun responseStatus(httpCode: Int, root: JSONObject?): SourceStatus {
            val code = root?.optInt("code", -1) ?: -1
            if (httpCode in 200..299 && code == 0) return SourceStatus.OK
            val message = root?.optString("message").orEmpty()
            return when {
                quota.containsMatchIn(message) -> SourceStatus.DAILY_LIMIT
                rate.containsMatchIn(message) -> SourceStatus.RATE_LIMITED
                httpCode == 429 || code == 429 -> SourceStatus.DAILY_LIMIT
                httpCode in listOf(401, 403) || code == 1049 || auth.containsMatchIn(message) -> SourceStatus.BAD_KEY
                else -> SourceStatus.SERVER_ERROR
            }
        }

        internal fun parseFoods(data: JSONObject): List<NutritionEntry> {
            val foods = data.optJSONArray("foods") ?: return emptyList()
            return (0 until foods.length()).mapNotNull { index ->
                val food = foods.optJSONObject(index) ?: return@mapNotNull null
                val name = food.text("name").ifBlank { return@mapNotNull null }
                val kcal = food.optDouble("calories").takeIf { it in 0.0..900.0 } ?: return@mapNotNull null
                val macros = listOf("protein", "carbohydrate", "fat").map { food.optDouble(it) }
                if (macros.any { it !in 0.0..100.0 }) return@mapNotNull null
                val unit = food.optJSONArray("units")?.optJSONObject(0)
                val grams = unit?.optDouble("eat_weight")?.takeIf { it.isFinite() && it > 0 }
                NutritionEntry(name, emptyList(), if (food.optBoolean("is_liquid")) "饮品" else "其他",
                    kcal.toFloat(), macros[0].toFloat(), macros[1].toFloat(), macros[2].toFloat(), SOURCE_BOOHEE,
                    servingGrams = grams?.toFloat() ?: 0f,
                    servingLabel = unit?.text("unit_name").orEmpty(),
                    booheeCode = food.text("code").ifBlank { null })
            }
        }

        internal fun parseNutrients(data: JSONObject): List<BooheeNutrient> {
            val rows = data.optJSONArray("ingredients") ?: return emptyList()
            return (0 until rows.length()).mapNotNull { index ->
                val row = rows.optJSONObject(index) ?: return@mapNotNull null
                val name = row.text("name").ifBlank { return@mapNotNull null }
                val unit = row.text("unit").ifBlank { row.text("unit_name") }.ifBlank { return@mapNotNull null }
                val value = row.optDouble("value").takeIf { it.isFinite() && it >= 0 } ?: return@mapNotNull null
                BooheeNutrient(name, value, unit)
            }.distinctBy { it.name }
        }

        private fun JSONObject.text(key: String): String = if (isNull(key)) "" else optString(key).trim()
    }
}
