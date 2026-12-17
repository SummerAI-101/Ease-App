package com.healthdiary.app.util

import android.graphics.Bitmap
import android.graphics.Color
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import java.util.ArrayDeque
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.sqrt
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * 抠图备用途径：ML Kit 主体分割（AI 抠图）与纯离线的边缘泛洪算法。
 * 主路径是内置 ONNX 模型（见 [RmbgCutout]）；这里的两条仅在其不可用时兜底。
 */
object StickerCutout {

    /**
     * AI 主体分割抠图：只保留食物主体、完全去除背景，返回透明底位图。
     * 首次使用联网下载模型；无 Play 服务/离线/未检出主体等失败时返回 null。
     */
    suspend fun aiCutout(bitmap: Bitmap): Bitmap? = try {
        val options = SubjectSegmenterOptions.Builder()
            .enableForegroundBitmap()
            .build()
        val segmenter = SubjectSegmentation.getClient(options)
        try {
            segmenter.getInitTask().await()
            val result = segmenter.process(InputImage.fromBitmap(bitmap, 0)).await()
            val fg = result.foregroundBitmap ?: return null
            if (!hasContent(fg)) null else fg
        } finally {
            segmenter.close()
        }
    } catch (_: Exception) {
        null
    }

    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { cont.resume(it) }
        addOnFailureListener { cont.resumeWithException(it) }
    }

    /** 去除孤立噪点：面积小于 minArea 的非透明连通域置为透明 */
    fun removeNoise(bmp: Bitmap, minArea: Int): Bitmap {
        val out = bmp.copy(Bitmap.Config.ARGB_8888, true)
        out.setHasAlpha(true)
        val px = IntArray(out.width * out.height)
        out.getPixels(px, 0, out.width, 0, 0, out.width, out.height)
        removeSmallComponents(px, out.width, out.height, minArea)
        out.setPixels(px, 0, out.width, 0, 0, out.width, out.height)
        return out
    }

    /** 位图是否含可见像素（避免 AI 未检出主体时输出空白贴纸） */
    private fun hasContent(bmp: Bitmap): Boolean {
        val px = IntArray(bmp.width * bmp.height)
        bmp.getPixels(px, 0, bmp.width, 0, 0, bmp.width, bmp.height)
        for (i in px.indices) {
            if (Color.alpha(px[i]) > 10) return true
        }
        return false
    }

    /**
     * 离线边缘泛洪抠图：从四边泛洪，把与背景色相近的连通区域置为透明。
     * 完全离线、无需模型，纯色背景效果最好；返回 null 表示无有效主体。
     */
    fun removeBackground(src: Bitmap, tolerance: Int): Bitmap? {
        val w = src.width
        val h = src.height
        if (w <= 0 || h <= 0) return null
        val out = src.copy(Bitmap.Config.ARGB_8888, true)
        out.setHasAlpha(true)

        val pixels = IntArray(w * h)
        out.getPixels(pixels, 0, w, 0, 0, w, h)

        val bg = estimateBackground(pixels, w, h)
        val tol = tolerance.coerceAtLeast(1).toFloat()
        val visited = BooleanArray(w * h)
        val queue = ArrayDeque<Int>()

        fun seed(idx: Int) {
            if (!visited[idx]) {
                visited[idx] = true
                queue.add(idx)
            }
        }
        // 四条边界作为种子
        for (x in 0 until w) {
            seed(x)
            seed((h - 1) * w + x)
        }
        for (y in 0 until h) {
            seed(y * w)
            seed(y * w + w - 1)
        }

        while (queue.isNotEmpty()) {
            val idx = queue.removeFirst()
            if (colorDistance(pixels[idx], bg) <= tol) {
                pixels[idx] = Color.TRANSPARENT
                val x = idx % w
                val y = idx / w
                if (x > 0) seed(idx - 1)
                if (x < w - 1) seed(idx + 1)
                if (y > 0) seed(idx - w)
                if (y < h - 1) seed(idx + w)
            }
        }
        // 边界残留清理：与背景相近且紧邻透明的像素一并透明，去除残留背景边缘/光晕
        cleanEdge(pixels, w, h, bg, tol * 1.8f)
        // 去除小块残留：面积过小的非透明连通域置为透明
        removeSmallComponents(pixels, w, h, maxOf(8, w * h / 400))
        out.setPixels(pixels, 0, w, 0, 0, w, h)

        // 整张图都被判为背景时不返回（避免产出全透明贴纸）
        return if (hasContent(out)) out else null
    }

    /** 去除小块残留：非透明像素做连通域标记，面积小于 minArea 的孤立区域置为透明 */
    private fun removeSmallComponents(pixels: IntArray, w: Int, h: Int, minArea: Int) {
        val n = w * h
        val compId = IntArray(n) { -1 }
        val compSize = ArrayList<Int>()
        var currentComp = 0
        val queue = ArrayDeque<Int>()
        for (i in 0 until n) {
            if (compId[i] != -1 || Color.alpha(pixels[i]) == 0) continue
            compId[i] = currentComp
            queue.add(i)
            var size = 0
            while (queue.isNotEmpty()) {
                val idx = queue.removeFirst()
                size++
                val x = idx % w
                val y = idx / w
                if (x > 0 && compId[idx - 1] == -1 && Color.alpha(pixels[idx - 1]) != 0) { compId[idx - 1] = currentComp; queue.add(idx - 1) }
                if (x < w - 1 && compId[idx + 1] == -1 && Color.alpha(pixels[idx + 1]) != 0) { compId[idx + 1] = currentComp; queue.add(idx + 1) }
                if (y > 0 && compId[idx - w] == -1 && Color.alpha(pixels[idx - w]) != 0) { compId[idx - w] = currentComp; queue.add(idx - w) }
                if (y < h - 1 && compId[idx + w] == -1 && Color.alpha(pixels[idx + w]) != 0) { compId[idx + w] = currentComp; queue.add(idx + w) }
            }
            compSize.add(size)
            currentComp++
        }
        for (i in 0 until n) {
            val c = compId[i]
            if (c != -1 && compSize[c] < minArea) {
                pixels[i] = Color.TRANSPARENT
            }
        }
    }

    /** 把紧邻透明区、颜色仍接近背景的像素也置为透明（去除残留背景与边缘光晕） */
    private fun cleanEdge(pixels: IntArray, w: Int, h: Int, bg: Int, tol: Float) {
        val src = pixels.clone()
        for (y in 0 until h) {
            for (x in 0 until w) {
                val idx = y * w + x
                if (Color.alpha(src[idx]) == 0) continue
                val neighborTransparent =
                    (x > 0 && Color.alpha(src[idx - 1]) == 0) ||
                        (x < w - 1 && Color.alpha(src[idx + 1]) == 0) ||
                        (y > 0 && Color.alpha(src[idx - w]) == 0) ||
                        (y < h - 1 && Color.alpha(src[idx + w]) == 0)
                if (neighborTransparent && colorDistance(src[idx], bg) <= tol) {
                    pixels[idx] = Color.TRANSPARENT
                }
            }
        }
    }

    /** 以边界采样中位数作为背景色估计，抗个别噪声点。`internal`：容器回收也用它，别各自实现一套 */
    internal fun estimateBackground(pixels: IntArray, w: Int, h: Int): Int {
        val samples = ArrayList<Int>(w + h)
        val step = maxOf(1, minOf(w, h) / 20)
        for (x in 0 until w step step) {
            samples.add(pixels[x])
            samples.add(pixels[(h - 1) * w + x])
        }
        for (y in 0 until h step step) {
            samples.add(pixels[y * w])
            samples.add(pixels[y * w + w - 1])
        }
        if (samples.isEmpty()) return Color.WHITE
        val n = samples.size
        val rs = IntArray(n)
        val gs = IntArray(n)
        val bs = IntArray(n)
        for (i in 0 until n) {
            val c = samples[i]
            rs[i] = Color.red(c)
            gs[i] = Color.green(c)
            bs[i] = Color.blue(c)
        }
        rs.sort()
        gs.sort()
        bs.sort()
        val m = n / 2
        return Color.rgb(rs[m], gs[m], bs[m])
    }

    /** `internal`：容器回收也用它 */
    internal fun colorDistance(a: Int, b: Int): Float {
        val dr = Color.red(a) - Color.red(b)
        val dg = Color.green(a) - Color.green(b)
        val db = Color.blue(a) - Color.blue(b)
        return sqrt((dr * dr + dg * dg + db * db).toDouble()).toFloat()
    }
}
