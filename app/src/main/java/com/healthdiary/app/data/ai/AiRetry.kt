package com.healthdiary.app.data.ai

import java.io.IOException
import kotlinx.coroutines.delay

/**
 * 给 AI 调用加退避重试——**只重试「服务端繁忙/抖动」**。
 *
 * 为什么需要：免费模型的并发极低，高峰期经常回 429（智谱 1305「当前访问量过大」是典型），
 * 以及偶发 5xx / 超时。这些**隔一两秒再发就有很大概率成功**，
 * 一次就放弃等于把「服务端忙」当成「功能坏了」报给用户。
 *
 * 为什么不无脑重试：401/403（Key 错）、404（模型错）、400（模型不吃图片）是配置问题，
 * 重试永远不会成功。白等一轮还会让用户以为「再试试就好」，掩盖真正该去改的东西。
 */
object AiRetry {

    /**
     * 退避间隔；长度 = 最多重试几次。1.5s → 4s → 10s（最坏共等约 15s）。
     *
     * 加这第三次是针对免费档的 1305（模型访问量过大）：实测连续三次 429 很常见，
     * 排队窗口比一两秒长。等待期间界面会显示倒计时，不会让人以为卡死。
     */
    val DEFAULT_DELAYS_MS = longArrayOf(1_500L, 4_000L, 10_000L)

    /**
     * 这个失败值不值得重试。
     * `AiEmptyContentException` 不算——它通常是模型不吃图片或命中审核，重试结果一样。
     */
    fun isRetryable(e: Throwable?): Boolean = when (e) {
        is AiHttpException -> e.code == 429 || e.code in 500..599
        is IOException -> true   // 超时 / 连接失败 / DNS 失败
        else -> false
    }

    /**
     * 执行 [block] 并在可重试失败时按 [delaysMs] 退避重试。
     *
     * @param onRetry 每次重试**之前**回调（第几次、等多久），供界面显示「正在重试」提示——
     *                重试是静默发生的，不说明会让人以为卡住了。
     */
    suspend fun <T> withRetry(
        delaysMs: LongArray = DEFAULT_DELAYS_MS,
        onRetry: (attempt: Int, waitMs: Long) -> Unit = { _, _ -> },
        block: suspend () -> Result<T>
    ): Result<T> {
        var result = block()
        var attempt = 0
        while (result.isFailure && attempt < delaysMs.size && isRetryable(result.exceptionOrNull())) {
            onRetry(attempt + 1, delaysMs[attempt])
            delay(delaysMs[attempt])
            attempt++
            result = block()
        }
        return result
    }
}
