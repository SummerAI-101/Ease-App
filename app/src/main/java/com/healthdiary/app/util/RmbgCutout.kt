package com.healthdiary.app.util

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import java.io.File
import java.nio.FloatBuffer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Single local foreground model. The matte is applied to original photo pixels. */
object RmbgCutout {
    private const val FALLBACK_NAME = "u2netp.onnx"
    private fun modelFile(context: Context) = File(File(context.filesDir,"models"),FALLBACK_NAME)
    private fun isValid(file: File) = file.isFile && file.length() == 4_574_861L
    fun modelReady(context: Context) = isValid(modelFile(context))
    private val modelCopyMutex = Mutex()
    private val staleNames = listOf("cutout_model.onnx","rmbg1_4_mobile.onnx",
        "isnet_general_use.onnx","isnet-general-use.onnx","isnet-food-int8.onnx",
        "subject_encoder.onnx", "subject_decoder.onnx", "subject_encoder.onnx.pending", "subject_decoder.onnx.pending")

    /** Only known retired caches are removed; user-imported models remain untouched. */
    suspend fun ensureModel(context: Context): Boolean = modelCopyMutex.withLock {
        withContext(Dispatchers.IO) {
            val target=modelFile(context)
            for(name in staleNames) for(suffix in listOf("",".tmp"))
                runCatching { File(target.parentFile,name+suffix).takeIf { it.isFile }?.delete() }
            if(isValid(target)) return@withContext true
            val pending=File(target.parentFile,"$FALLBACK_NAME.tmp")
            try {
                target.parentFile?.mkdirs()
                context.assets.open(FALLBACK_NAME).use { input -> pending.outputStream().use { input.copyTo(it) } }
                if(pending.length()!=4_574_861L) return@withContext false
                pending.renameTo(target) && isValid(target)
            } finally { pending.delete() }
        }
    }
    suspend fun warmUp(context: Context) = warmUpPreview(context)

    private class SessionCache {
        private var session: OrtSession? = null
        private var options: OrtSession.SessionOptions? = null
        private var key: String? = null

        @Synchronized fun get(file: File): OrtSession? {
            val next = "${file.absolutePath}:${file.length()}:${file.lastModified()}"
            session?.let { if (key == next) return it }
            clear()
            return try {
                val settings = OrtSession.SessionOptions().apply {
                    setIntraOpNumThreads(Runtime.getRuntime().availableProcessors().coerceIn(1, 4))
                    setInterOpNumThreads(1)
                    setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
                    addConfigEntry("session.intra_op.allow_spinning", "0")
                }
                options = settings
                OrtEnvironment.getEnvironment().createSession(file.absolutePath, settings).also {
                    session = it; key = next
                }
            } catch (_: Exception) { clear(); null }
        }

        @Synchronized fun clear() {
            runCatching { session?.close() }; runCatching { options?.close() }
            session = null; options = null; key = null
        }
    }
    private val previewSession = SessionCache()
    private val previewLock = Any()
    private fun sessionFor(file: File) = previewSession.get(file)
    suspend fun warmUpPreview(context: Context): Boolean = withContext(Dispatchers.IO) {
        try { ensureModel(context) && synchronized(previewLock) { sessionFor(modelFile(context))!=null } }
        catch(cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
        catch(_: Exception) { false }
        catch(_: LinkageError) { false }
        catch(_: OutOfMemoryError) { false }
    }
    suspend fun runPreview(context: Context, src: Bitmap): Bitmap? = runModel(context, src, recoverMeal = true)

    suspend fun runSubject(context: Context, src: Bitmap): Bitmap? = runModel(context, src, recoverMeal = false)

    /** Isolate one food region without joining it to neighboring dishes or table gaps. */
    suspend fun runMealRegion(context: Context, src: Bitmap): Bitmap? =
        runModel(context, src, recoverMeal = false, isolateRegion = true)

    private suspend fun runModel(context: Context, src: Bitmap, recoverMeal: Boolean, isolateRegion: Boolean = false): Bitmap? = withContext(Dispatchers.Default) {
        if(!ensureModel(context)) return@withContext null
        synchronized(previewLock) { inferFile(modelFile(context), src, recoverMeal, isolateRegion) }
    }
    private fun inferFile(file: File, src: Bitmap, recoverMeal: Boolean, isolateRegion: Boolean): Bitmap? {
        if (!isValid(file)) return null
        if (src.width <= 0 || src.height <= 0) return null
        return try {
            val session = sessionFor(file) ?: return null
            val inputName = session.inputNames.firstOrNull() ?: return null
            val expected = 320
            val size = detectInputSize(session, inputName, expected)
            if (size != expected) return null
            val env = OrtEnvironment.getEnvironment()
            val scaled = Bitmap.createScaledBitmap(src, size, size, true)
            val pixels = IntArray(size * size)
            scaled.getPixels(pixels, 0, size, 0, 0, size, size)
            if (scaled !== src) scaled.recycle()
            val outName = session.outputNames.firstOrNull { it.equals("d0", ignoreCase = true) }
                ?: session.outputNames.firstOrNull() ?: return null
            // Multi-angle Test-Time Augmentation (TTA):
            // 1) Aspect-preserving full view (no portrait/landscape squashing distortion)
            // 2) Horizontally mirrored aspect-preserving view (eliminates left/right angle bias)
            // 3) Aspect-preserving edge-padded view (prevents close-up bowls/plates dropping off frame borders)
            val aspectNorm = runAspectMask(env, session, inputName, outName, src, size, padRatio = 0.02f, mirrorX = false)
                ?: runNormalizedMask(env, session, inputName, outName, pixels, size) ?: return null
            val hflipNorm = runAspectMask(env, session, inputName, outName, src, size, padRatio = 0.02f, mirrorX = true)
            val paddedNorm = if (isolateRegion) null
                else runAspectMask(env, session, inputName, outName, src, size, padRatio = 0.14f, mirrorX = false)
            val fused = ColorTrimapRefiner.fuseMultiViewMasks(aspectNorm, hflipNorm, paddedNorm, size)
            val normalized = ColorTrimapRefiner.refine(fused, pixels, size, size)
            // 略微放宽低端阈起（0.25 -> 0.18），避免白瓷碗/浅色碗沿被提前压零，
            // 再交由 ContainerMaskRecovery 与 MealSilhouette 做背景排斥与完整容器保留。
            val matte = IntArray(normalized.size) {
                (((normalized[it] - .18f) / .38f).coerceIn(0f, 1f) * 255).toInt()
            }
            if (!recoverMeal) {
                if (matte.count { it >= 128 } < 4 || matte.none { it <= 24 }) return null
                val selected = if (isolateRegion) {
                    val primary = SubjectPromptPlan.mainComponent(matte, size, size)
                    val base = IntArray(matte.size) { if (primary[it]) matte[it] else 0 }
                    val withContainer = ContainerMaskRecovery.recover(
                        alpha = base,
                        rawProb = normalized,
                        pixels = pixels,
                        width = size,
                        height = size,
                        isolatedRegion = true
                    )
                    SubjectMaskRefinement.refine(withContainer, size, size)
                } else matte
                return applyOriginalAlpha(src, selected, size, size)
            }
            val touchesFrame = (0 until size).any { edge ->
                matte[edge] >= 128 || matte[(size - 1) * size + edge] >= 128 ||
                    matte[edge * size] >= 128 || matte[edge * size + size - 1] >= 128
            }
            if (touchesFrame) {
                val confidence = IntArray(normalized.size) { (normalized[it] * 255).toInt() }
                WrappedFoodRecovery.recover(matte, confidence, pixels, BooleanArray(matte.size) { true }, size, size)
            }
            if (matte.count { it >= 128 } < 4) return null
            val withContainer = ContainerMaskRecovery.recover(
                alpha = matte,
                rawProb = normalized,
                pixels = pixels,
                width = size,
                height = size,
                isolatedRegion = false
            )
            val finished = MealSilhouette.finish(withContainer, pixels, size, size, src.height > src.width * 1.15f)
            applyOriginalAlpha(src, finished, size, size)
        } catch (_: OutOfMemoryError) {
            // Bitmap allocation and native inference may still exhaust memory on small devices.
            // OutOfMemoryError 是 Error 而非 Exception，不单独接住会直接闪退；
            // 这里吞掉并返回 null，由调用方回退到别的途径。
            previewSession.clear()
            null
        } catch (_: LinkageError) {
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun runNormalizedMask(
        env: OrtEnvironment,
        session: OrtSession,
        inputName: String,
        outName: String,
        pixels: IntArray,
        size: Int
    ): FloatArray? {
        val n = size * size
        val input = FloatArray(3 * n)
        for (i in 0 until n) {
            val c = pixels[i]
            val r = Color.red(c) / 255f
            val g = Color.green(c) / 255f
            val b = Color.blue(c) / 255f
            input[i] = (r - 0.485f) / 0.229f
            input[n + i] = (g - 0.456f) / 0.224f
            input[2 * n + i] = (b - 0.406f) / 0.225f
        }
        return OnnxTensor.createTensor(
            env,
            FloatBuffer.wrap(input),
            longArrayOf(1, 3, size.toLong(), size.toLong())
        ).use { tensor ->
            session.run(mapOf(inputName to tensor), setOf(outName)).use { result ->
                val output = result.get(outName).orElse(null) as? OnnxTensor ?: return null
                val buffer = output.floatBuffer
                val mask = FloatArray(buffer.remaining()).also { buffer.get(it) }
                U2NetMask.normalize(mask)
            }
        }
    }

    /**
     * Build a compact [size]×[size] image preserving the source photo's true aspect ratio
     * inside a replicated-edge border (optionally horizontally mirrored for multi-angle TTA),
     * run U²-NetP, un-mirror if needed, and map the inner region back to [size]×[size].
     */
    private fun runAspectMask(
        env: OrtEnvironment,
        session: OrtSession,
        inputName: String,
        outName: String,
        src: Bitmap,
        size: Int,
        padRatio: Float,
        mirrorX: Boolean
    ): FloatArray? {
        val innerMax = (size * (1f - 2f * padRatio)).toInt().coerceIn(64, size - 4)
        val scale = innerMax.toFloat() / maxOf(src.width, src.height).coerceAtLeast(1)
        val rw = (src.width * scale).toInt().coerceIn(32, innerMax)
        val rh = (src.height * scale).toInt().coerceIn(32, innerMax)
        val px0 = (size - rw) / 2
        val py0 = (size - rh) / 2

        val small = Bitmap.createScaledBitmap(src, rw, rh, true)
        val innerPx = IntArray(rw * rh)
        try {
            small.getPixels(innerPx, 0, rw, 0, 0, rw, rh)
        } finally {
            if (small !== src) small.recycle()
        }

        val padded = IntArray(size * size)
        for (y in 0 until size) {
            val sy = (y - py0).coerceIn(0, rh - 1)
            val srcRow = sy * rw
            val dstRow = y * size
            for (x in 0 until size) {
                val clampedX = (x - px0).coerceIn(0, rw - 1)
                val sx = if (mirrorX) (rw - 1 - clampedX) else clampedX
                padded[dstRow + x] = innerPx[srcRow + sx]
            }
        }

        val rawOut = runNormalizedMask(env, session, inputName, outName, padded, size) ?: return null
        val paddedMask = if (mirrorX) {
            FloatArray(size * size).also { unflipped ->
                for (y in 0 until size) {
                    val row = y * size
                    for (x in 0 until size) unflipped[row + x] = rawOut[row + (size - 1 - x)]
                }
            }
        } else {
            rawOut
        }

        val restored = FloatArray(size * size)
        val scaleX = if (size > 1) (rw - 1).toFloat() / (size - 1).toFloat() else 0f
        val scaleY = if (size > 1) (rh - 1).toFloat() / (size - 1).toFloat() else 0f
        for (y in 0 until size) {
            val pyf = py0 + y * scaleY
            val y0 = pyf.toInt().coerceIn(0, size - 1)
            val y1 = (y0 + 1).coerceAtMost(size - 1)
            val fy = pyf - y0
            val dstRow = y * size
            for (x in 0 until size) {
                val pxf = px0 + x * scaleX
                val x0 = pxf.toInt().coerceIn(0, size - 1)
                val x1 = (x0 + 1).coerceAtMost(size - 1)
                val fx = pxf - x0
                val top = paddedMask[y0 * size + x0] * (1f - fx) + paddedMask[y0 * size + x1] * fx
                val bot = paddedMask[y1 * size + x0] * (1f - fx) + paddedMask[y1 * size + x1] * fx
                restored[dstRow + x] = top * (1f - fy) + bot * fy
            }
        }
        return restored
    }

    internal fun applyOriginalAlpha(src: Bitmap, alpha: IntArray, width: Int, height: Int): Bitmap {
        val (guidedAlpha, gw, gh) = GuidedAlphaFilter.refineAgainstPhoto(src, alpha, width, height)
        val mask = Bitmap.createBitmap(
            IntArray(guidedAlpha.size) { (guidedAlpha[it] shl 24) or 0x00ffffff },
            gw, gh, Bitmap.Config.ARGB_8888
        )
        try {
            val output = src.copy(Bitmap.Config.ARGB_8888, true)
            output.setHasAlpha(true)
            val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG).apply {
                xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN)
            }
            android.graphics.Canvas(output).drawBitmap(mask, null, android.graphics.Rect(0, 0, src.width, src.height), paint)
            // Decontaminate boundary edge colors so dark table pixels don't bleed as a halo inside the white sticker ring
            val outPixels = IntArray(output.width * output.height)
            output.getPixels(outPixels, 0, output.width, 0, 0, output.width, output.height)
            GuidedAlphaFilter.decontaminateEdgePixels(outPixels, output.width, output.height)
            output.setPixels(outPixels, 0, output.width, 0, 0, output.width, output.height)
            return output
        } finally { mask.recycle() }
    }

    /** 从模型输入信息解析边长；解析失败回退到 fallback（按模型风格） */
    private fun detectInputSize(session: OrtSession, inputName: String, fallback: Int): Int {
        val infoStr = runCatching { session.inputInfo[inputName]?.toString() }.getOrNull() ?: return fallback
        val m = Regex("\\[(\\d+),\\s*(\\d+),\\s*(\\d+),\\s*(\\d+)\\]").find(infoStr)
        val w = m?.groupValues?.get(3)?.toIntOrNull()
        return if (w != null && w in 1..2048) w else fallback
    }

}
