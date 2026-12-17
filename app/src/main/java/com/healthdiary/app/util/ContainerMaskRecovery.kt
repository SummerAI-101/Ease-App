package com.healthdiary.app.util

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * 食物容器（碗、盘、杯、餐盒等）蒙版恢复器。
 *
 * U²-NetP 等通用显著性模型在面对白瓷碗、磨砂碗、深色陶碗或浅色盘子时，
 * 往往只给「碗里的食物」高置信度，却把紧贴食物外圈的碗沿和碗身压到 0.02~0.25 导致抠丢。
 *
 * 本模块从主体食物核心向外做「主背景色簇排斥 + 桌面投影免疫 + 径向步数守卫 + 防泄漏回退」的容器生长：
 * 1. 对画幅外框做量化色簇统计，只保留占比 ≥ 6% 的真实主背景色（避免边角一小条白椅/桌沿污染白碗识别）；
 * 2. 识别与桌面背景同色相仅偏暗的 cast shadow（投影），避免把碗底阴影误当深色碗壁；
 * 3. 在主体核心周围构建带最大径向深度的容器生长窗，要求低置信度像素具有微弱显著性或明确瓷白特征，
 *    防止跨过高反差边界串连到远处显示器、人物或调料瓶；
 * 4. 若触发防泄漏守卫，自动退回到高置信度保守恢复，确保桌面绝不误入；
 * 5. 对合并后的「食物 + 容器」做 2px 闭运算与内部空洞填实，保证碗壁与汤面高光完整不破洞。
 */
internal object ContainerMaskRecovery {

    /**
     * @param alpha 当前 0..255 透明蒙版（输入不会被原地破坏，返回新数组）
     * @param rawProb 模型归一化后的原始显著性概率 0f..1f
     * @param pixels 与蒙版同尺寸的 ARGB 像素
     * @param width 宽
     * @param height 高
     * @param isolatedRegion true 表示多菜裁剪的单区域，收紧搜索范围避免串连相邻菜盘
     */
    fun recover(
        alpha: IntArray,
        rawProb: FloatArray,
        pixels: IntArray,
        width: Int,
        height: Int,
        isolatedRegion: Boolean = false
    ): IntArray {
        val total = width * height
        if (width < 16 || height < 16 || alpha.size != total || rawProb.size != total || pixels.size != total) {
            return alpha
        }

        val primary = SubjectPromptPlan.mainComponent(alpha, width, height)
        var coreCount = 0
        var coreL = width
        var coreT = height
        var coreR = -1
        var coreB = -1
        for (i in 0 until total) {
            if (!primary[i]) continue
            coreCount++
            val x = i % width
            val y = i / width
            if (x < coreL) coreL = x
            if (x > coreR) coreR = x
            if (y < coreT) coreT = y
            if (y > coreB) coreB = y
        }
        // 核心太小或几乎铺满全图时无需容器扩展
        if (coreCount < max(12, total / 220) || coreCount > total * 0.80f) {
            return alpha
        }

        val (bgClusters, bgIsPale) = sampleDominantBorderBackground(alpha, rawProb, pixels, width, height)
        if (bgClusters.isEmpty()) return alpha

        val coreW = (coreR - coreL + 1).coerceAtLeast(1)
        val coreH = (coreB - coreT + 1).coerceAtLeast(1)
        val padSide = if (isolatedRegion) {
            max((width * 0.13f).roundToInt(), (coreW * 0.22f).roundToInt())
        } else {
            max((width * 0.19f).roundToInt(), (coreW * 0.32f).roundToInt())
        }
        val padTop = if (isolatedRegion) {
            max((height * 0.11f).roundToInt(), (coreH * 0.18f).roundToInt())
        } else {
            max((height * 0.15f).roundToInt(), (coreH * 0.24f).roundToInt())
        }
        // 45° 俯拍时碗身与碗底位于食物下方，底部允许更大的恢复窗口
        val padBottom = if (isolatedRegion) {
            max((height * 0.17f).roundToInt(), (coreH * 0.32f).roundToInt())
        } else {
            max((height * 0.25f).roundToInt(), (coreH * 0.48f).roundToInt())
        }

        val winL = (coreL - padSide).coerceAtLeast(1)
        val winR = (coreR + padSide).coerceAtMost(width - 2)
        val winT = (coreT - padTop).coerceAtLeast(1)
        val winB = (coreB + padBottom).coerceAtMost(height - 2)

        val maxDepth = if (isolatedRegion) {
            max(14, (min(width, height) * 0.16f).roundToInt())
        } else {
            max(18, (min(width, height) * 0.22f).roundToInt())
        }

        val expanded = growContainer(
            primary = primary,
            rawProb = rawProb,
            pixels = pixels,
            bgClusters = bgClusters,
            bgIsPale = bgIsPale,
            width = width,
            height = height,
            winL = winL,
            winT = winT,
            winR = winR,
            winB = winB,
            coreCount = coreCount,
            maxDepth = maxDepth,
            strict = false
        ) ?: growContainer(
            primary = primary,
            rawProb = rawProb,
            pixels = pixels,
            bgClusters = bgClusters,
            bgIsPale = bgIsPale,
            width = width,
            height = height,
            winL = winL,
            winT = winT,
            winR = winR,
            winB = winB,
            coreCount = coreCount,
            maxDepth = maxDepth,
            strict = true
        ) ?: return alpha

        val merged = IntArray(total) { i ->
            when {
                expanded[i] -> max(alpha[i], 255)
                else -> alpha[i]
            }
        }
        val closed = closeSmallGaps(merged, width, height)
        return SubjectMaskRefinement.fillInterior(closed, width, height)
    }

    private fun growContainer(
        primary: BooleanArray,
        rawProb: FloatArray,
        pixels: IntArray,
        bgClusters: List<RgbSample>,
        bgIsPale: Boolean,
        width: Int,
        height: Int,
        winL: Int,
        winT: Int,
        winR: Int,
        winB: Int,
        coreCount: Int,
        maxDepth: Int,
        strict: Boolean
    ): BooleanArray? {
        val total = width * height
        val mask = BooleanArray(total) { primary[it] }
        val depth = IntArray(total) { if (primary[it]) 0 else -1 }
        val queue = IntArray(total)
        var head = 0
        var tail = 0

        for (i in 0 until total) {
            if (!primary[i]) continue
            val x = i % width
            val y = i / width
            val isBoundary = (x > 0 && !primary[i - 1]) ||
                (x + 1 < width && !primary[i + 1]) ||
                (y > 0 && !primary[i - width]) ||
                (y + 1 < height && !primary[i + width])
            if (isBoundary) queue[tail++] = i
        }

        var added = 0
        var borderTouchCount = 0
        val maxAdded = if (strict) {
            min((total * 0.25f).roundToInt(), (coreCount * 1.35f).roundToInt())
        } else {
            min((total * 0.44f).roundToInt(), max((coreCount * 2.3f).roundToInt(), total / 5))
        }
        val maxTotalFg = (total * 0.84f).roundToInt()

        val softProbThreshold = if (strict) 0.14f else 0.08f
        val wallProbMin = if (strict) 0.06f else 0.035f
        val softBgDistMin = if (strict) 34f else 25f
        val wallBgDistMin = if (strict) 44f else 33f
        val wallColorStepMax = if (strict) 28f else 36f
        val paleBgDistMin = if (strict) 36f else 27f

        while (head < tail) {
            val cur = queue[head++]
            val cd = depth[cur]
            if (cd >= maxDepth) continue
            val cx = cur % width
            val cy = cur / width
            val curFromCore = cd == 0
            val curPx = pixels[cur]

            fun tryVisit(nx: Int, ny: Int) {
                if (nx < winL || nx > winR || ny < winT || ny > winB) return
                val ni = ny * width + nx
                if (mask[ni]) return

                val px = pixels[ni]
                val prob = rawProb[ni]
                val bgDist = minBgDistance(px, bgClusters)
                if (bgDist < softBgDistMin && prob < 0.36f) return

                // Reject cast shadows on the table (same chromaticity as table, moderately darker, low prob)
                if (prob < 0.34f && isLikelyTableShadow(px, bgClusters)) return

                val stepDist = if (curFromCore) 0f else perceptualDistance(curPx, px)

                val accept = when {
                    // 1) 模型给出了明确弱显著性且与桌面背景有区分
                    prob >= 0.22f && bgDist >= softBgDistMin * 0.85f -> true
                    // 2) 模型弱显著性 + 明确区别于桌面背景 + 与相邻容器色泽连续
                    prob >= softProbThreshold && bgDist >= softBgDistMin && stepDist <= wallColorStepMax * 1.15f -> true
                    // 3) 瓷碗/陶碗/餐盘外壁：需有一定模型显著性 (>= wallProbMin) 且色泽明确异于背景并平滑延伸
                    prob >= wallProbMin && bgDist >= wallBgDistMin && stepDist <= wallColorStepMax -> true
                    // 4) 常见浅色/白色陶瓷碗沿：桌面非浅白 + 碗沿明显瓷白 + 有微弱模型响应
                    !bgIsPale && isPaleCeramic(px) && bgDist >= paleBgDistMin && prob >= 0.015f && stepDist <= wallColorStepMax -> true
                    else -> false
                }
                if (!accept) return

                mask[ni] = true
                depth[ni] = cd + 1
                added++
                if (nx <= 2 || nx >= width - 3 || ny <= 2 || ny >= height - 3) {
                    borderTouchCount++
                }
                if (added > maxAdded || coreCount + added > maxTotalFg) return
                queue[tail++] = ni
            }

            if (added > maxAdded || coreCount + added > maxTotalFg) return null
            if (cx > 0) tryVisit(cx - 1, cy)
            if (cx + 1 < width) tryVisit(cx + 1, cy)
            if (cy > 0) tryVisit(cx, cy - 1)
            if (cy + 1 < height) tryVisit(cx, cy + 1)
        }

        if (added == 0) return null
        val maxBorderTouches = max(16, (width + height) / 11)
        if (borderTouchCount > maxBorderTouches) return null
        return mask
    }

    /**
     * 对四条画幅外框的背景像素做 3D 量化直方图聚类，只保留占比 ≥ 6% 的真实主背景色簇，
     * 防止边角出现的一小条白椅、纸巾或碗沿反过来把「白瓷碗」误判成桌面背景。
     */
    internal fun sampleDominantBorderBackground(
        alpha: IntArray,
        rawProb: FloatArray,
        pixels: IntArray,
        width: Int,
        height: Int
    ): Pair<List<RgbSample>, Boolean> {
        val ring = 4
        val samples = ArrayList<Int>((width + height) * ring * 2)
        val fallback = ArrayList<Int>((width + height) * ring * 2)
        for (y in 0 until height) {
            val onVert = y < ring || y >= height - ring
            for (x in 0 until width) {
                if (!onVert && x >= ring && x < width - ring) continue
                val i = y * width + x
                val px = pixels[i]
                fallback.add(px)
                if (alpha[i] < 64 && rawProb[i] < 0.22f) {
                    samples.add(px)
                }
            }
        }
        val pool = if (samples.size >= 16) samples else fallback
        if (pool.isEmpty()) return emptyList<RgbSample>() to false

        class Bin(var sr: Long = 0, var sg: Long = 0, var sb: Long = 0, var count: Int = 0)
        val bins = HashMap<Int, Bin>()
        for (c in pool) {
            val r = (c ushr 16) and 255
            val g = (c ushr 8) and 255
            val b = c and 255
            val key = ((r / 28) shl 10) or ((g / 28) shl 5) or (b / 28)
            val bin = bins.getOrPut(key) { Bin() }
            bin.sr += r
            bin.sg += g
            bin.sb += b
            bin.count++
        }

        val sorted = bins.values.sortedByDescending { it.count }
        val total = pool.size.toFloat()
        val clusters = mutableListOf<RgbSample>()
        var paleShare = 0f

        for (bin in sorted.take(10)) {
            val share = bin.count / total
            val mr = bin.sr.toFloat() / bin.count
            val mg = bin.sg.toFloat() / bin.count
            val mb = bin.sb.toFloat() / bin.count
            val lo = min(mr, min(mg, mb))
            val hi = max(mr, max(mg, mb))
            if (lo >= 165f && (hi - lo) <= 40f) {
                paleShare += share
            }
            if (share < 0.06f && clusters.isNotEmpty()) break
            val candidate = RgbSample(mr, mg, mb)
            val farEnough = clusters.all { existing ->
                val dr = existing.r - candidate.r
                val dg = existing.g - candidate.g
                val db = existing.b - candidate.b
                sqrt(dr * dr + dg * dg + db * db) > 22f
            }
            if (farEnough) clusters.add(candidate)
            if (clusters.size >= 5) break
        }
        return clusters to (paleShare >= 0.22f)
    }

    /**
     * Detect soft cast shadows on the table: same chromaticity as a dominant table cluster,
     * moderately darker (46%..94% of table luma). Dark stoneware bowls (~23% luma or different hue)
     * remain unaffected.
     */
    internal fun isLikelyTableShadow(pixel: Int, clusters: List<RgbSample>): Boolean {
        val r = ((pixel ushr 16) and 255).toFloat()
        val g = ((pixel ushr 8) and 255).toFloat()
        val b = (pixel and 255).toFloat()
        val lumaPx = 0.299f * r + 0.587f * g + 0.114f * b
        val sumPx = (r + g + b).coerceAtLeast(1f)
        val rn = r / sumPx
        val gn = g / sumPx
        val bn = b / sumPx
        for (c in clusters) {
            val lumaC = 0.299f * c.r + 0.587f * c.g + 0.114f * c.b
            if (lumaC < 45f) continue
            val ratio = lumaPx / lumaC
            if (ratio in 0.46f..0.94f) {
                val sumC = (c.r + c.g + c.b).coerceAtLeast(1f)
                val chromaDiff = abs(rn - c.r / sumC) + abs(gn - c.g / sumC) + abs(bn - c.b / sumC)
                if (chromaDiff < 0.085f) return true
            }
        }
        return false
    }

    private fun minBgDistance(pixel: Int, clusters: List<RgbSample>): Float {
        val r = ((pixel ushr 16) and 255).toFloat()
        val g = ((pixel ushr 8) and 255).toFloat()
        val b = (pixel and 255).toFloat()
        var best = Float.MAX_VALUE
        for (c in clusters) {
            val dr = r - c.r
            val dg = g - c.g
            val db = b - c.b
            val d = sqrt((2f * dr * dr + 4f * dg * dg + 3f * db * db) / 9f)
            if (d < best) best = d
        }
        return best
    }

    private fun perceptualDistance(a: Int, b: Int): Float {
        val dr = (((a ushr 16) and 255) - ((b ushr 16) and 255)).toFloat()
        val dg = (((a ushr 8) and 255) - ((b ushr 8) and 255)).toFloat()
        val db = ((a and 255) - (b and 255)).toFloat()
        return sqrt((2f * dr * dr + 4f * dg * dg + 3f * db * db) / 9f)
    }

    private fun isPaleCeramic(c: Int): Boolean {
        val r = (c ushr 16) and 255
        val g = (c ushr 8) and 255
        val b = c and 255
        val lo = min(r, min(g, b))
        val hi = max(r, max(g, b))
        return lo >= 156 && (hi - lo) <= 40
    }

    /** 2px 闭运算（膨胀后再腐蚀）平滑碗口细微缺口 */
    private fun closeSmallGaps(src: IntArray, w: Int, h: Int): IntArray {
        val dilated = morphPass(src, w, h, radius = 2, maximum = true)
        return morphPass(dilated, w, h, radius = 2, maximum = false)
    }

    private fun morphPass(src: IntArray, w: Int, h: Int, radius: Int, maximum: Boolean): IntArray {
        val tmp = IntArray(src.size)
        val out = IntArray(src.size)
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                var v = if (maximum) 0 else 255
                val x0 = max(0, x - radius)
                val x1 = min(w - 1, x + radius)
                for (xx in x0..x1) {
                    val c = src[row + xx]
                    v = if (maximum) max(v, c) else min(v, c)
                }
                tmp[row + x] = v
            }
        }
        for (y in 0 until h) {
            val y0 = max(0, y - radius)
            val y1 = min(h - 1, y + radius)
            for (x in 0 until w) {
                var v = if (maximum) 0 else 255
                for (yy in y0..y1) {
                    val c = tmp[yy * w + x]
                    v = if (maximum) max(v, c) else min(v, c)
                }
                out[y * w + x] = v
            }
        }
        return out
    }

    internal data class RgbSample(val r: Float, val g: Float, val b: Float)
}
