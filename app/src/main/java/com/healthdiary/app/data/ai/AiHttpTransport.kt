package com.healthdiary.app.data.ai

import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Response
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal data class AiHttpPayload(val code: Int, val body: String) {
    val isSuccessful: Boolean get() = code in 200..299
}

/** Cancellation also stops uploads and response reads, including after HTTP headers arrive. */
internal suspend fun Call.awaitAiPayload(): AiHttpPayload = suspendCancellableCoroutine { continuation ->
    continuation.invokeOnCancellation { cancel() }
    enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) {
            if (continuation.isActive) continuation.resumeWithException(e)
        }

        override fun onResponse(call: Call, response: Response) {
            try {
                val payload = response.use { AiHttpPayload(it.code, it.body?.string().orEmpty()) }
                if (continuation.isActive) continuation.resume(payload)
            } catch (e: Exception) {
                if (continuation.isActive) continuation.resumeWithException(e)
            }
        }
    })
}
