package com.healthdiary.app.data.vision

import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * 火山引擎 Signature V4 签名（与 AWS SigV4 同构）。
 *
 * 算法要点：
 *   CanonicalRequest = Method \n URI \n Query \n CanonicalHeaders \n SignedHeaders \n SHA256(body)
 *   StringToSign     = "HMAC-SHA256" \n X-Date \n CredentialScope \n SHA256(CanonicalRequest)
 *   SigningKey       = HMAC(HMAC(HMAC(HMAC(SK, date), region), service), "request")
 *   Signature        = HMAC(SigningKey, StringToSign)
 *
 * 其中 CredentialScope = <yyyyMMdd>/<region>/<service>/request，date 取 X-Date 的 UTC 日期。
 */
object VolcSigner {

    private const val ALGORITHM = "HMAC-SHA256"
    private const val TERMINATOR = "request"

    /** X-Date 格式：ISO8601 basic，UTC */
    private val AMZ_DATE: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC)

    /** 凭证范围里的日期：yyyyMMdd */
    private val SHORT_DATE: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyyMMdd").withZone(ZoneOffset.UTC)

    data class Signed(
        val xDate: String,
        val authorization: String,
        val xContentSha256: String
    )

    /**
     * 生成签名头。
     *
     * @param accessKey 火山引擎 AccessKey ID
     * @param secretKey 火山引擎 Secret Access Key
     * @param region    区域，视觉服务为 cn-north-1
     * @param service   服务名，视觉服务为 cv
     * @param host      形如 visual.volcengineapi.com
     * @param path      形如 /
     * @param query     查询串（不含 ?），形如 Action=CVProcess&Version=2022-08-31
     * @param payload   请求体原文（用于计算 SHA256）
     * @param contentType 请求体 MIME 类型
     */
    fun sign(
        accessKey: String,
        secretKey: String,
        region: String,
        service: String,
        host: String,
        path: String,
        query: String,
        payload: String,
        contentType: String,
        now: Instant = Instant.now()
    ): Signed {
        val xDate = AMZ_DATE.format(now)
        val shortDate = SHORT_DATE.format(now)
        val payloadHash = hex(sha256(payload.toByteArray(Charsets.UTF_8)))

        // 必须按 header 名字典序排列；这里用固定顺序写好即可（content-type < host < x-content-sha256 < x-date）
        val canonicalHeaders = buildString {
            append("content-type:").append(contentType.trim()).append('\n')
            append("host:").append(host).append('\n')
            append("x-content-sha256:").append(payloadHash).append('\n')
            append("x-date:").append(xDate).append('\n')
        }
        val signedHeaders = "content-type;host;x-content-sha256;x-date"

        val canonicalRequest = buildString {
            append("POST").append('\n')
            append(path).append('\n')
            append(query).append('\n')
            append(canonicalHeaders).append('\n')
            append(signedHeaders).append('\n')
            append(payloadHash)
        }

        val credentialScope = "$shortDate/$region/$service/$TERMINATOR"
        val stringToSign = buildString {
            append(ALGORITHM).append('\n')
            append(xDate).append('\n')
            append(credentialScope).append('\n')
            append(hex(sha256(canonicalRequest.toByteArray(Charsets.UTF_8))))
        }

        val signingKey = hmac(
            hmac(hmac(hmac(secretKey.toByteArray(Charsets.UTF_8), shortDate), region), service),
            TERMINATOR
        )
        val signature = hex(hmac(signingKey, stringToSign))

        val authorization = "$ALGORITHM Credential=$accessKey/$credentialScope, " +
            "SignedHeaders=$signedHeaders, Signature=$signature"

        return Signed(xDate = xDate, authorization = authorization, xContentSha256 = payloadHash)
    }

    private fun sha256(data: ByteArray): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(data)

    /** HMAC-SHA256；key 为字符串时按 UTF-8 取字节 */
    private fun hmac(key: String, message: String): ByteArray =
        hmac(key.toByteArray(Charsets.UTF_8), message)

    private fun hmac(key: ByteArray, message: String): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        return mac.doFinal(message.toByteArray(Charsets.UTF_8))
    }

    private fun hex(bytes: ByteArray): String =
        bytes.joinToString("") { "%02x".format(it) }
}
