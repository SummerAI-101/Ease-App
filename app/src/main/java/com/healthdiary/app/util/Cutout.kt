package com.healthdiary.app.util

import android.content.Context
import android.graphics.Bitmap
import com.healthdiary.app.data.CutoutPrefs
import com.healthdiary.app.data.foodscan.FoodPhotoRegion
import com.healthdiary.app.data.vision.VolcVisionClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.ensureActive
import kotlin.math.min
import kotlin.math.max

/**
 * 抠图统一入口。两条链路，由「云端分割」开关（[CutoutPrefs.cloudFirst]）决定先后：
 *
 * **开关关闭（默认）——本地优先**：
 *   1. 内置 U²-NetP 在本地生成透明蒙版
 *   2. 云端火山引擎（仅当用户填了 AK/SK 时才启用）
 *   3. ML Kit 主体分割（本地模型不可用时的回退）
 *   4. 离线边缘泛洪（最后的兜底，背景单一效果好）
 *
 * **开关打开——云端优先**：云端排到第 1 位，**失败自动回退本地**（没网 / 没配 AK/SK /
 * 接口报错时不至于抠不出图），其余顺序不变。
 *
 * 默认链路全程不联网、不上传；只有走到云端那一步才会把照片发给火山引擎。
 */
object Cutout {

    /** Camera cutout: exactly one lightweight pass; never waits for the HQ model or network. */
    suspend fun runFastLocal(context: Context, src: Bitmap): Result? =
        RmbgCutout.runPreview(context, src)?.let { Result(it, Source.LOCAL_FAST) }

    /** Use the same local model with a tighter input when recognition locates missed food. */
    suspend fun runLocal(context: Context, src: Bitmap, regions: List<FoodPhotoRegion> = emptyList()): Result? = withContext(Dispatchers.IO) {
        val guided = regions.filter(FoodPhotoRegion::isValid).take(12)
        if (guided.isEmpty()) return@withContext runFastLocal(context, src)
        val distinct = deduplicateRegions(guided)
        if (distinct.size > 1) return@withContext cutMultiple(context, src, distinct)
        // 单碗/单盘裁剪四周预留充足边距（底部额外多留空间以完整囊括碗身与碗底）
        val left = ((guided.minOf { it.left } - .18f) * src.width).toInt().coerceIn(0, src.width - 1)
        val top = ((guided.minOf { it.top } - .16f) * src.height).toInt().coerceIn(0, src.height - 1)
        val right = ((guided.maxOf { it.right } + .18f) * src.width).toInt().coerceIn(left + 1, src.width)
        val bottom = ((guided.maxOf { it.bottom } + .24f) * src.height).toInt().coerceIn(top + 1, src.height)
        val cropped = Bitmap.createBitmap(src, left, top, right - left, bottom - top)
        try {
            val cut = RmbgCutout.runPreview(context, cropped) ?: return@withContext null
            try {
                if (guided.any { region ->
                    val x = (src.width * region.centerX).toInt() - left
                    val y = (src.height * region.centerY).toInt() - top
                    android.graphics.Color.alpha(cut.getPixel(x, y)) < 128
                }) return@withContext null
                val output = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
                android.graphics.Canvas(output).drawBitmap(cut, left.toFloat(), top.toFloat(), null)
                Result(output, Source.LOCAL_FAST)
            } finally { cut.recycle() }
        } finally { if (cropped !== src) cropped.recycle() }
    }

    /**
     * Decide whether AI-detected food regions represent genuinely separate dishes that need
     * guided re-cutting, rather than multiple ingredients inside one already-intact bowl/plate.
     */
    internal fun shouldRefineWithRegions(regions: List<FoodPhotoRegion>, subject: Bitmap?): Boolean {
        val guided = regions.filter(FoodPhotoRegion::isValid).take(12)
        if (guided.isEmpty()) return false
        if (subject == null) return true
        val missesFood = guided.any { region ->
            val x = (subject.width * region.centerX).toInt().coerceIn(0, subject.width - 1)
            val y = (subject.height * region.centerY).toInt().coerceIn(0, subject.height - 1)
            android.graphics.Color.alpha(subject.getPixel(x, y)) < 128
        }
        if (missesFood) return true
        val distinct = deduplicateRegions(guided)
        if (distinct.size <= 1) return false
        // If two distinct regions are separated by a transparent gap or far apart, refine as multi-dish.
        for (i in distinct.indices) {
            for (j in i + 1 until distinct.size) {
                val a = distinct[i]
                val b = distinct[j]
                val dx = a.centerX - b.centerX
                val dy = a.centerY - b.centerY
                val distSq = dx * dx + dy * dy
                if (distSq > 0.30f * 0.30f) return true
                // Sample 5 interior points between centers; any transparent gap implies separate dishes.
                for (step in 1..5) {
                    val t = step / 6f
                    val sx = ((a.centerX + (b.centerX - a.centerX) * t) * subject.width).toInt().coerceIn(0, subject.width - 1)
                    val sy = ((a.centerY + (b.centerY - a.centerY) * t) * subject.height).toInt().coerceIn(0, subject.height - 1)
                    if (android.graphics.Color.alpha(subject.getPixel(sx, sy)) < 96) return true
                }
            }
        }
        return false
    }

    private fun deduplicateRegions(guided: List<FoodPhotoRegion>): List<FoodPhotoRegion> =
        guided.sortedByDescending { (it.right - it.left) * (it.bottom - it.top) }
            .fold(mutableListOf()) { accepted, region ->
                if (accepted.none { overlap(it, region) > .55f }) accepted.add(region)
                accepted
            }

    private fun overlap(a: FoodPhotoRegion, b: FoodPhotoRegion): Float {
        val intersection = max(0f, min(a.right, b.right) - max(a.left, b.left)) *
            max(0f, min(a.bottom, b.bottom) - max(a.top, b.top))
        return intersection / min((a.right - a.left) * (a.bottom - a.top), (b.right - b.left) * (b.bottom - b.top))
    }

    /** Keep each visible dish at its photographed position with max-alpha merging (no hull, no overlap seams). */
    private suspend fun cutMultiple(context: Context, src: Bitmap, regions: List<FoodPhotoRegion>): Result? {
        val w = src.width
        val h = src.height
        val outPixels = IntArray(w * h)
        var anyAccepted = false
        for (region in regions) {
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            // 多菜区域同样预留容器（碗沿/碗身/盘边）裁剪边距，避免把碗切掉
            val left = ((region.left - .14f) * w).toInt().coerceIn(0, w - 1)
            val top = ((region.top - .12f) * h).toInt().coerceIn(0, h - 1)
            val right = ((region.right + .14f) * w).toInt().coerceIn(left + 1, w)
            val bottom = ((region.bottom + .20f) * h).toInt().coerceIn(top + 1, h)
            val cw = right - left
            val ch = bottom - top
            val crop = Bitmap.createBitmap(src, left, top, cw, ch)
            try {
                val cut = RmbgCutout.runMealRegion(context, crop) ?: return null
                try {
                    val x = (w * region.centerX).toInt().coerceIn(left, right - 1) - left
                    val y = (h * region.centerY).toInt().coerceIn(top, bottom - 1) - top
                    if (android.graphics.Color.alpha(cut.getPixel(x, y)) < 128) return null
                    val cutPx = IntArray(cw * ch)
                    cut.getPixels(cutPx, 0, cw, 0, 0, cw, ch)
                    for (ry in 0 until ch) {
                        val dstRow = (top + ry) * w + left
                        val srcRow = ry * cw
                        for (rx in 0 until cw) {
                            val sp = cutPx[srcRow + rx]
                            val sa = sp ushr 24
                            val dp = outPixels[dstRow + rx]
                            val da = dp ushr 24
                            if (sa > da) {
                                outPixels[dstRow + rx] = sp
                            }
                        }
                    }
                    anyAccepted = true
                } finally { cut.recycle() }
            } finally { if (crop !== src) crop.recycle() }
        }
        if (!anyAccepted) return null
        val output = Bitmap.createBitmap(outPixels, w, h, Bitmap.Config.ARGB_8888)
        output.setHasAlpha(true)
        return Result(output, Source.LOCAL_FAST)
    }

    /** 抠图来源，用于界面上给用户一句可信的说明 */
    enum class Source(val label: String) {
        LOCAL_FAST("本地快速模型"),
        CLOUD("云端服务"),
        MLKIT("备用模型"),
        EDGE("离线算法")
    }

    data class Result(val bitmap: Bitmap, val source: Source)

    /**
     * 执行抠图。[prefs] 未配置 AK/SK 时全程本地（开关打开也只是空转后回退）。
     * 全部途径都失败时返回 null（调用方提示用户）。
     */
    suspend fun run(
        context: Context,
        src: Bitmap,
        prefs: CutoutPrefs = CutoutPrefs()
    ): Result? = withContext(Dispatchers.IO) {
        val cloud = prefs.takeIf { it.isConfigured }?.let {
            VolcVisionClient.Config(
                accessKey = it.accessKey,
                secretKey = it.secretKey,
                reqKey = it.reqKey.ifBlank { VolcVisionClient.DEFAULT_REQ_KEY }
            )
        }
        val local = suspend { runLocal(context, src) }
        val remote = suspend {
            cloud?.let { VolcVisionClient.segment(it, src).getOrNull() }
                ?.let { Result(it, Source.CLOUD) }
        }

        // 开关打开且确实配了 AK/SK 时才把云端提到前面；否则维持本地优先
        if (prefs.cloudFirst && cloud != null) {
            remote()?.let { return@withContext it }
            local()?.let { return@withContext it }
        } else {
            local()?.let { return@withContext it }
            remote()?.let { return@withContext it }
        }
        // 兜底两条：与开关无关，永远最后
        StickerCutout.aiCutout(src)?.let { return@withContext Result(it, Source.MLKIT) }
        StickerCutout.removeBackground(src, 50)?.let { return@withContext Result(it, Source.EDGE) }
        null
    }

}
