package com.healthdiary.app.data.foodscan

import com.healthdiary.app.data.ai.AiEmptyContentException
import com.healthdiary.app.data.ai.AiHttpException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** 识别失败的具体原因。界面据此给出**正确**的下一步动作，而不是一律「重试」。 */
enum class ScanFailureKind {
    /** 401/403：Key 无效、过期，或与该服务商不匹配 */
    UNAUTHORIZED,

    /** 404：模型名拼错 / 已下架 / 该服务商没有这个模型 */
    MODEL_NOT_FOUND,

    /**
     * 400：服务端拒绝请求。**最常见的是当前模型不支持图片输入**，
     * 也可能图片过大、JSON 结构不被接受。
     */
    BAD_REQUEST,

    /** 429：限流或额度用尽 */
    RATE_LIMIT,

    /**
     * 服务商说账户没钱了。
     *
     * ⚠️ 和 [UNAUTHORIZED] 分开是必须的：这两件事用户要做的事完全相反 ——
     * Key 错了要去改 Key，没钱了要去充值。原先 403 一律归成「Key 无效」，
     * 于是一个余额耗尽的账号会被反复提示「Key 无效」，用户改到怀疑人生也修不好。
     */
    INSUFFICIENT_BALANCE,

    /** 5xx：服务商侧故障 */
    SERVER_ERROR,

    /** 请求根本没到服务端：DNS / 连接失败 / 超时 */
    NETWORK,

    /** HTTP 200 但内容为空：图片被静默丢弃、命中内容审核、或返回结构不兼容 */
    EMPTY_CONTENT,

    UNKNOWN
}

/**
 * 一次识别失败的完整描述。以前这里是个 `Unit`——失败详情只进 logcat，
 * 界面只能显示「识别服务暂时不可用，请稍后再试」，把 401 和 429 混为一谈，
 * 并让用户去做一件永远不会成功的事（重试一个无效的 Key）。
 */
data class ScanFailure(
    val kind: ScanFailureKind,
    /** 服务端返回的 HTTP 状态码；null = 请求没到服务端 */
    val httpCode: Int? = null,
    /** 服务端原文（已截断），用于就地展示给用户/粘贴给客服 */
    val detail: String = "",
    /** 本次使用的模型名，便于用户核对是不是选错了模型 */
    val model: String? = null
) {
    /** 重试有没有意义：Key/模型/请求内容错了，重试多少次都一样 */
    val retryHelpful: Boolean
        get() = kind == ScanFailureKind.RATE_LIMIT ||
            kind == ScanFailureKind.SERVER_ERROR ||
            kind == ScanFailureKind.NETWORK ||
            kind == ScanFailureKind.UNKNOWN

    /** 该不该引导用户去改设置（换 Key / 换模型） */
    val settingsHelpful: Boolean
        get() = kind == ScanFailureKind.UNAUTHORIZED ||
            kind == ScanFailureKind.MODEL_NOT_FOUND ||
            kind == ScanFailureKind.BAD_REQUEST ||
            kind == ScanFailureKind.EMPTY_CONTENT ||
            kind == ScanFailureKind.INSUFFICIENT_BALANCE

    /**
     * **给用户看的一句话**（8～18 字，不带状态码、不带技术词）。
     *
     * 识别页和设置页的「测试连接」共用它 —— 两边各写一份的话，
     * 同一个故障在两处会慢慢变成两种说法，用户以为是两回事。
     */
    val shortLabel: String
        get() = when (kind) {
            ScanFailureKind.UNAUTHORIZED -> "API Key 无效"
            ScanFailureKind.MODEL_NOT_FOUND -> "当前模型暂不可用"
            ScanFailureKind.INSUFFICIENT_BALANCE -> "API 余额不足"
            ScanFailureKind.BAD_REQUEST -> "当前模型不支持图片识别"
            ScanFailureKind.EMPTY_CONTENT -> "当前模型不支持图片识别"
            ScanFailureKind.RATE_LIMIT -> "服务繁忙"
            ScanFailureKind.SERVER_ERROR -> "服务繁忙"
            ScanFailureKind.NETWORK -> "网络连接失败"
            ScanFailureKind.UNKNOWN -> "识别失败"
        }

    /**
     * 一句话说清是哪类故障（带状态码）。
     * 识别页与设置页的「测试连接」共用它，避免同一个故障在两处措辞不一样。
     */
    fun describe(): String {
        val code = httpCode?.let { "（HTTP $it）" }.orEmpty()
        return when (kind) {
            ScanFailureKind.UNAUTHORIZED -> "AI 服务拒绝了这个 Key$code"
            ScanFailureKind.MODEL_NOT_FOUND -> "找不到这个模型$code"
            ScanFailureKind.BAD_REQUEST -> "服务端拒绝了这次请求$code"
            ScanFailureKind.RATE_LIMIT -> "请求太频繁或额度已用尽$code"
            ScanFailureKind.INSUFFICIENT_BALANCE -> "账户余额不足$code"
            ScanFailureKind.SERVER_ERROR -> "AI 服务端暂时故障$code"
            ScanFailureKind.NETWORK -> "没能连上 AI 服务"
            ScanFailureKind.EMPTY_CONTENT -> "AI 服务返回了空内容"
            ScanFailureKind.UNKNOWN -> "调用失败$code"
        }
    }

    companion object {
        /**
         * 403 到底在说什么。
         *
         * 判据顺序是刻意的：**先把「余额」和「模型」排掉，最后才轮到 Key**。
         * 反过来（先匹配 api key 字样）的话，服务商那句
         * 「insufficient balance, please check your api key」又会被读成 Key 问题 ——
         * 而那正是我们要消灭的误判。
         *
         * 全部匹配不上时**仍然回到 UNAUTHORIZED**：403 的本义就是「不给你访问」，
         * 在没有任何线索时，让用户去核对 Key 比让他去查模型更可能修好。
         */
        internal fun forbiddenKind(body: String): ScanFailureKind {
            val b = body.lowercase()
            fun has(vararg words: String) = words.any { b.contains(it) }
            return when {
                has("insufficient", "balance", "quota", "arrears", "余额", "欠费", "额度不足") ->
                    ScanFailureKind.INSUFFICIENT_BALANCE
                has("model", "permission", "not exist", "not found", "no access",
                    "无权", "不存在", "未开通", "没有权限") ->
                    ScanFailureKind.MODEL_NOT_FOUND
                else -> ScanFailureKind.UNAUTHORIZED
            }
        }

        /** 把底层异常归类成用户能据以行动的失败描述 */
        fun classify(e: Throwable, model: String?): ScanFailure = when (e) {
            is AiHttpException -> ScanFailure(
                kind = when (e.code) {
                    // 401 是真的「没通过身份验证」，可以确定
                    401 -> ScanFailureKind.UNAUTHORIZED
                    // ⚠️ 403 **不能**一律当成 Key 无效。国内服务商（硅基流动、智谱等）
                    // 对「这个模型你没开通 / 不存在 / 没权限」「余额耗尽」也返回 403，
                    // 而这三件事和「Key 错了」需要的处置完全不同。必须看响应体。
                    403 -> forbiddenKind(e.body)
                    404 -> ScanFailureKind.MODEL_NOT_FOUND
                    400, 415, 422 -> ScanFailureKind.BAD_REQUEST
                    429 -> ScanFailureKind.RATE_LIMIT
                    in 500..599 -> ScanFailureKind.SERVER_ERROR
                    else -> ScanFailureKind.UNKNOWN
                },
                httpCode = e.code,
                detail = e.body.trim().take(300),
                model = model
            )

            is AiEmptyContentException -> ScanFailure(
                kind = ScanFailureKind.EMPTY_CONTENT,
                detail = "服务商返回 200 但内容是空的",
                model = model
            )

            is SocketTimeoutException -> ScanFailure(
                kind = ScanFailureKind.NETWORK,
                detail = "请求超时（可能是图片较大或网络较慢）",
                model = model
            )

            is UnknownHostException -> ScanFailure(
                kind = ScanFailureKind.NETWORK,
                detail = "域名解析失败（${e.message.orEmpty()}）",
                model = model
            )

            is ConnectException -> ScanFailure(
                kind = ScanFailureKind.NETWORK,
                detail = "无法建立连接（${e.message.orEmpty()}）",
                model = model
            )

            else -> ScanFailure(
                kind = ScanFailureKind.UNKNOWN,
                detail = "${e::class.simpleName}: ${e.message.orEmpty()}".take(300),
                model = model
            )
        }
    }
}
