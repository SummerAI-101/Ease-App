package com.healthdiary.app.ui.chat

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

private const val TAG = "EaseVoice"

/**
 * 语音输入的**状态机**。
 *
 * 这些状态是**互斥**的：同一时刻只可能处在其中一个，所以用枚举而不是几个互相独立的布尔量——
 * 后者迟早会出现「既在录音又在识别」这种说不清的组合。
 */
internal enum class VoicePhase {
    IDLE, RECORDING, CANCEL_PENDING, TRANSCRIBE_PENDING, RECOGNIZING, READY, ERROR
}

/** 失败原因。每一种对应一句不同的话，不是笼统的「识别失败」。 */
internal enum class VoiceError {
    NO_SERVICE, PERMISSION, NO_MATCH, TIMEOUT, NETWORK, BUSY, TOO_SHORT, CANCELLED, UNKNOWN
}

/**
 * AI 助手的**语音输入**（用系统 [SpeechRecognizer]，不是跳出去的那个 Intent）。
 *
 * ## 2026-10-14 这一版修掉了什么
 *
 * 上一版对外只有一个 `toggle()`（「没在听就开始、正在听就结束」），而它要读的那份状态
 * 存在 Composable 里。真机上按住按钮**界面会响应**（变蓝、出音量条），但**识别一次都没启动**。
 *
 * 根因是**闭包过期**：手势挂在 `Modifier.pointerInput(Unit)` 上，key 是 `Unit` 就
 * **永远不会重启**，于是它一直握着**第一次组合时**那份回调闭包，里面读到的状态
 * 永远是那一刻的值。UI 上状态在变、手势看到的却一直是旧值 → 走错分支：
 * 该 start 的走了 stop，而那一刻 recognizer 还是 null，stop 就是个空操作——
 * **不报错、不回调、什么都不发生**，正是用户看到的「按了没反应」。
 *
 * 现在两处一起改：
 * 1. 对外只暴露 [`begin`] / [`finish`] / [`abort`] 三个**语义明确**的动作，
 *    不再有「toggle」这种要读状态的接口；
 * 2. 控制器自己持有一份**权威的 `recording` 标志**，不看 Composable 里那份可能过期的。
 */
internal class VoiceInputController(
    private val context: Context,
    private val onPartial: (String) -> Unit,
    private val onFinal: (String) -> Unit,
    private val onError: (VoiceError) -> Unit,
    private val onLevel: (Float) -> Unit = {},
    private val onPhase: (VoicePhase) -> Unit = {}
) {
    private var recognizer: SpeechRecognizer? = null

    /**
     * **权威的「是否已 startListening」标志**。
     * 不看 UI 那份状态——那份随时可能因为重组而过期，正是上一版的病根。
     */
    private var recording = false

    /** 上一次开始录音的时刻。用来判断「松得太快 = 按太短了」 */
    private var startedAt = 0L

    val available: Boolean = runCatching {
        SpeechRecognizer.isRecognitionAvailable(context)
    }.getOrDefault(false)

    private fun ensure(): SpeechRecognizer? {
        if (!available) return null
        recognizer?.let { return it }
        return runCatching { SpeechRecognizer.createSpeechRecognizer(context) }
            .getOrNull()
            ?.also {
                it.setRecognitionListener(listener)
                recognizer = it
                Log.w(TAG, "SpeechRecognizer 已创建")
            }
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            Log.w(TAG, "onReadyForSpeech")
            onPhase(VoicePhase.RECORDING)
        }

        override fun onBeginningOfSpeech() {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}

        override fun onRmsChanged(rmsdB: Float) {
            onLevel(((rmsdB + 2f) / 12f).coerceIn(0f, 1f))
        }

        override fun onPartialResults(partialResults: Bundle?) {
            partialResults?.let { textOf(it) }?.takeIf { it.isNotEmpty() }?.let(onPartial)
        }

        override fun onResults(results: Bundle?) {
            Log.w(TAG, "onResults")
            recording = false
            val text = results?.let { textOf(it) }.orEmpty()
            if (text.isEmpty()) {
                val tooShort = SystemClock.elapsedRealtime() - startedAt < 800L
                onPhase(VoicePhase.ERROR)
                onError(if (tooShort) VoiceError.TOO_SHORT else VoiceError.NO_MATCH)
            } else {
                onPhase(VoicePhase.READY)
                onFinal(text)
            }
        }

        override fun onError(error: Int) {
            recording = false
            val mapped = mapError(error)
            Log.w(TAG, "onError raw=" + error + " mapped=" + mapped)
            // ⚠️ `ERROR_CLIENT`(5) 在**松手太快**时必然出现：`stopListening` 赶在
            // `onReadyForSpeech` 前面到了。这不是故障，是「按太短了」——
            // 报成「语音识别失败」会把用户引到完全错误的方向去。
            val tooShort = error == SpeechRecognizer.ERROR_CLIENT &&
                SystemClock.elapsedRealtime() - startedAt < 800L
            onPhase(VoicePhase.ERROR)
            onError(if (tooShort) VoiceError.TOO_SHORT else mapped)
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    private fun textOf(bundle: Bundle): String? =
        bundle.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            ?.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() }

    private fun mapError(code: Int): VoiceError = when (code) {
        SpeechRecognizer.ERROR_NO_MATCH -> VoiceError.NO_MATCH
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> VoiceError.TIMEOUT
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> VoiceError.NETWORK
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> VoiceError.BUSY
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> VoiceError.PERMISSION
        SpeechRecognizer.ERROR_CLIENT -> VoiceError.TOO_SHORT
        else -> VoiceError.UNKNOWN
    }

    /** 按下：开始一次识别。**重复调用是安全的**（已经在录就不重复 start） */
    fun begin() {
        if (recording) {
            Log.w(TAG, "begin() 被忽略：已经在录")
            return
        }
        val r = ensure() ?: run {
            Log.w(TAG, "begin() 失败：没有可用的识别服务")
            onPhase(VoicePhase.ERROR)
            onError(VoiceError.NO_SERVICE)
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            // 静音判定调到 2.5s：默认太短，一句话中间换口气就被截断
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
        }
        startedAt = SystemClock.elapsedRealtime()
        recording = true
        onPhase(VoicePhase.RECORDING)
        runCatching { r.startListening(intent) }
            .onSuccess { Log.w(TAG, "startListening 已调用") }
            .onFailure {
                Log.e(TAG, "startListening 抛异常", it)
                recording = false
                onPhase(VoicePhase.ERROR)
                onError(VoiceError.NO_SERVICE)
            }
    }

    /** 松手：结束并取结果（`stopListening` → `onResults`） */
    fun finish() {
        if (!recording) {
            Log.w(TAG, "finish() 被忽略：当前没在录")
            return
        }
        onPhase(VoicePhase.RECOGNIZING)
        runCatching { recognizer?.stopListening() }
    }

    /** 放弃：断连、不要结果、也不报错（左滑取消 / 切页面走这条） */
    fun abort() {
        recording = false
        onPhase(VoicePhase.IDLE)
        runCatching { recognizer?.cancel() }
    }

    fun release() {
        recording = false
        runCatching { recognizer?.destroy() }
        recognizer = null
    }
}

/** 手指相对按钮落在哪个区 */
internal enum class VoiceGestureZone { NEUTRAL, CANCEL, TRANSCRIBE }

@Composable
internal fun rememberVoiceInput(
    onPartial: (String) -> Unit,
    onFinal: (String) -> Unit,
    onError: (VoiceError) -> Unit
): VoiceInputHandle {
    val context = LocalContext.current
    // ⚠️ 全部走 `rememberUpdatedState`：手势挂在不会重启的 `pointerInput` 上，
    // 直接捕获 lambda 会把第一次组合那份冻住（上一版就是这么坏的）
    val latestPartial by rememberUpdatedState(onPartial)
    val latestFinal by rememberUpdatedState(onFinal)
    val latestError by rememberUpdatedState(onError)

    var phase by remember { mutableStateOf(VoicePhase.IDLE) }
    var level by remember { mutableFloatStateOf(0f) }
    var partial by remember { mutableStateOf("") }

    val controller = remember(context) {
        VoiceInputController(
            context = context.applicationContext,
            onPartial = { latestPartial(it) },
            onFinal = { latestFinal(it) },
            onError = { latestError(it) },
            onLevel = { level = it },
            onPhase = { phase = it }
        )
    }

    val askPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        Log.w(TAG, "权限回调 granted=" + granted)
        if (granted) controller.begin() else latestError(VoiceError.PERMISSION)
    }

    DisposableEffect(controller) { onDispose { controller.release() } }

    return VoiceInputHandle(
        available = controller.available,
        phase = phase,
        level = level,
        partial = partial,
        onBegin = {
            partial = ""
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
            // ⚠️ 这里**当场查权限**，不用外面那份算好的值：那份也是会过期的
            if (!controller.available) latestError(VoiceError.NO_SERVICE)
            else if (granted) controller.begin()
            else askPermission.launch(Manifest.permission.RECORD_AUDIO)
        },
        onFinish = { controller.finish() },
        onAbort = { partial = ""; controller.abort() },
        onConsume = { partial = "" },
        onZone = { zone ->
            phase = when {
                phase != VoicePhase.RECORDING && phase != VoicePhase.CANCEL_PENDING &&
                    phase != VoicePhase.TRANSCRIBE_PENDING -> phase
                zone == VoiceGestureZone.CANCEL -> VoicePhase.CANCEL_PENDING
                zone == VoiceGestureZone.TRANSCRIBE -> VoicePhase.TRANSCRIBE_PENDING
                else -> VoicePhase.RECORDING
            }
        }
    )
}

/** 交给输入栏用的只读句柄 + 三个语义明确的动作 */
internal class VoiceInputHandle(
    val available: Boolean,
    val phase: VoicePhase,
    val level: Float,
    val partial: String,
    /** 按下：开始录 */
    val onBegin: () -> Unit,
    /** 松手：结束并识别 */
    val onFinish: () -> Unit,
    /** 放弃这次（左滑取消 / 切页面） */
    val onAbort: () -> Unit,
    /** 把中间结果清掉（识别已结束、文字已经交给输入框） */
    val onConsume: () -> Unit,
    /** 手指落在哪个区 */
    val onZone: (VoiceGestureZone) -> Unit
) {
    val recording: Boolean
        get() = phase == VoicePhase.RECORDING || phase == VoicePhase.CANCEL_PENDING ||
            phase == VoicePhase.TRANSCRIBE_PENDING
}

/**
 * 每种失败对应的一句话。
 *
 * ⚠️ **设备没有识别服务时不走这里**：那不是失败，是这台设备没装，
 * 要出的是「去哪儿装 / 还能怎么办」的说明弹窗（见 `ChatScreen`）。
 */
internal fun voiceErrorMessage(error: VoiceError): String? = when (error) {
    VoiceError.NO_SERVICE -> null
    VoiceError.PERMISSION -> "没有麦克风权限 · 语音输入用不了"
    VoiceError.TOO_SHORT -> "按住再说一会儿"
    VoiceError.NO_MATCH -> "没听清 · 再说一次试试"
    VoiceError.TIMEOUT -> "没有听到声音 · 再试一次"
    VoiceError.NETWORK -> "语音识别要联网 · 检查网络后再试"
    VoiceError.BUSY -> "识别服务正忙 · 稍后再试"
    VoiceError.UNKNOWN -> "语音识别没成功 · 再说一次试试"
    VoiceError.CANCELLED -> null
}
