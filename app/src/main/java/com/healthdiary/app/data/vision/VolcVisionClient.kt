package com.healthdiary.app.data.vision

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.healthdiary.app.data.ai.AiClientConfig
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

/**
 * 火山引擎视觉智能「智能分割」客户端 —— 抠图走云端。
 *
 * 接口：POST https://visual.volcengineapi.com?Action=CVProcess&Version=2022-08-31
 *   Service=cv，Region=cn-north-1，鉴权为火山 Signature V4。
 *   请求体 JSON：{ req_key, binary_data_base64: [ "<base64>" ] }
 *   返回体 JSON：{ code, message, data: { binary_data_base64: [ "<base64>" ] } }
 *
 * req_key 决定分割模式，**可配置**，便于按实际效果切换：
 *   - entity_seg    通用图像分割（默认）
 *   - saliency_seg  主体分割（只保留最显著的物体）
 *
 * 隐私：调用此接口会把所选照片上传到火山引擎处理。App 内相关文案已同步说明。
 */
object VolcVisionClient {

    private const val HOST = "visual.volcengineapi.com"
    private const val PATH = "/"
    private const val SERVICE = "cv"
    private const val REGION = "cn-north-1"
    private const val ACTION = "CVProcess"
    private const val VERSION = "2022-08-31"

    /** 上传前把长边压到这个尺寸：保证 base64 体积远低于接口 4.7MB 上限 */
    private const val MAX_EDGE = 1280
    private const val JPEG_QUALITY = 88

    /** 默认分割模式 */
    const val DEFAULT_REQ_KEY = "entity_seg"

    /** 可选的 req_key（设置页展示用） */
    val REQ_KEYS = listOf(
        "entity_seg" to "通用图像分割（推荐）",
        "saliency_seg" to "主体分割（只保留最显著物体）"
    )

    private val jsonType = "application/json".toMediaType()

    private val http: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)   // 视觉推理较慢，读超时放宽
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    /** 一次抠图调用的配置（AK/SK 与模式） */
    data class Config(
        val accessKey: String,
        val secretKey: String,
        val reqKey: String = DEFAULT_REQ_KEY
    ) {
        val isConfigured: Boolean get() = accessKey.isNotBlank() && secretKey.isNotBlank()
    }

    /**
     * 云端抠图。成功返回带透明通道的位图（接口直接给四通道 PNG），失败返回 Result.failure。
     * 注意：返回的是**完整透明底图**，与本地模型输出等价，可直接进后续渲染。
     */
    suspend fun segment(config: Config, src: Bitmap): Result<Bitmap> = withContext(Dispatchers.IO) {
        runCatching {
            require(config.isConfigured) { "未配置火山引擎 AccessKey / SecretKey" }

            val jpeg = compress(src)
            val b64 = Base64.encodeToString(jpeg, Base64.NO_WRAP)

            val payload = JSONObject().apply {
                put("req_key", config.reqKey.ifBlank { DEFAULT_REQ_KEY })
                put("binary_data_base64", JSONArray().put(b64))
            }.toString()

            val query = "Action=$ACTION&Version=$VERSION"
            val sign = VolcSigner.sign(
                accessKey = config.accessKey,
                secretKey = config.secretKey,
                region = REGION,
                service = SERVICE,
                host = HOST,
                path = PATH,
                query = query,
                payload = payload,
                contentType = "application/json"
            )

            val request = Request.Builder()
                .url("https://$HOST$PATH?$query")
                .header("Content-Type", "application/json")
                .header("X-Date", sign.xDate)
                .header("X-Content-Sha256", sign.xContentSha256)
                .header("Authorization", sign.authorization)
                .post(payload.toRequestBody(jsonType))
                .build()

            http.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("HTTP ${resp.code}：${body.take(200)}")
                }
                val json = JSONObject(body)
                val code = json.optInt("code", -1)
                if (code != 10000) {
                    error("接口返回 code=$code ${json.optString("message").take(120)}")
                }
                val data = json.optJSONObject("data") ?: error("返回缺少 data 字段")
                val arr = data.optJSONArray("binary_data_base64") ?: error("返回缺少 binary_data_base64")
                if (arr.length() == 0) error("返回结果为空")
                val bytes = Base64.decode(arr.getString(0), Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    ?: error("返回图片解码失败")
            }
        }
    }

    private fun compress(src: Bitmap): ByteArray {
        val w = src.width
        val h = src.height
        val scale = if (maxOf(w, h) > MAX_EDGE) MAX_EDGE.toFloat() / maxOf(w, h) else 1f
        val bmp = if (scale < 1f) {
            Bitmap.createScaledBitmap(src, (w * scale).toInt().coerceAtLeast(1),
                (h * scale).toInt().coerceAtLeast(1), true)
        } else src
        return ByteArrayOutputStream().use { out ->
            bmp.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            if (bmp !== src) bmp.recycle()
            out.toByteArray()
        }
    }

    /** 用一次极小的请求验证 AK/SK 与签名是否正确（失败时返回可读原因） */
    suspend fun testConnection(config: Config, probe: Bitmap): Result<String> = withContext(Dispatchers.IO) {
        segment(config, probe).fold(
            onSuccess = { Result.success("连接成功 · 已返回分割结果") },
            onFailure = { Result.failure(it) }
        )
    }
}
