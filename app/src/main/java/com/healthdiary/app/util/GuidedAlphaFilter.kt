package com.healthdiary.app.util

import android.graphics.Bitmap
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Full 3-Channel RGB Color Guided Filter (He et al.) + contour anti-jagging +
 * multi-ring foreground boundary color decontamination.
 *
 * Unlike grayscale-only guided filtering, the 3×3 RGB covariance model snaps coarse
 * neural mattes accurately even across isoluminant color boundaries (e.g. red sauce or
 * green vegetables against wood tables of similar brightness), removes jagged staircase
 * edges, and purges dark background color bleed before white sticker outline rendering.
 */
internal object GuidedAlphaFilter {

    /**
     * Refine a low-resolution alpha matte [alpha] ([alphaW] x [alphaH]) against the actual RGB
     * edges of [src] at an aspect-preserving working size up to [maxGuideSide].
     * Returns `(refinedAlpha, guideWidth, guideHeight)`.
     */
    fun refineAgainstPhoto(
        src: Bitmap,
        alpha: IntArray,
        alphaW: Int,
        alphaH: Int,
        maxGuideSide: Int = 440,
        radius: Int = 4,
        eps: Float = 0.0018f
    ): Triple<IntArray, Int, Int> {
        val sw = src.width
        val sh = src.height
        val scale = min(1f, maxGuideSide.toFloat() / max(sw, sh).coerceAtLeast(1))
        val gw = (sw * scale).roundToInt().coerceAtLeast(16)
        val gh = (sh * scale).roundToInt().coerceAtLeast(16)

        val guideBmp = if (gw == sw && gh == sh) src else Bitmap.createScaledBitmap(src, gw, gh, true)
        val rgb = IntArray(gw * gh)
        try {
            guideBmp.getPixels(rgb, 0, gw, 0, 0, gw, gh)
        } finally {
            if (guideBmp !== src) guideBmp.recycle()
        }

        val n = gw * gh
        val rCh = FloatArray(n)
        val gCh = FloatArray(n)
        val bCh = FloatArray(n)
        for (i in 0 until n) {
            val c = rgb[i]
            rCh[i] = ((c ushr 16) and 255) / 255f
            gCh[i] = ((c ushr 8) and 255) / 255f
            bCh[i] = (c and 255) / 255f
        }
        val upsampled = bilinearResizeMask(alpha, alphaW, alphaH, gw, gh)
        val filtered = filterRgb(rCh, gCh, bCh, upsampled, gw, gh, radius, eps)
        return Triple(filtered, gw, gh)
    }

    /**
     * Pure-JVM testable Full 3-Channel RGB Color Guided Filter (closed-form 3×3 symmetric
     * covariance inversion) + boundary anti-jagging + smoothstep edge tightening.
     */
    fun filterRgb(
        guideR: FloatArray,
        guideG: FloatArray,
        guideB: FloatArray,
        input: FloatArray,
        width: Int,
        height: Int,
        radius: Int = 4,
        eps: Float = 0.0018f
    ): IntArray {
        val n = width * height
        require(
            width > 0 && height > 0 &&
                guideR.size == n && guideG.size == n && guideB.size == n && input.size == n
        )
        val r = radius.coerceIn(1, (min(width, height) / 4).coerceAtLeast(1))

        val meanR = boxMean(guideR, width, height, r)
        val meanG = boxMean(guideG, width, height, r)
        val meanB = boxMean(guideB, width, height, r)
        val meanP = boxMean(input, width, height, r)

        val covRp = subtractProduct(boxMean(mul(guideR, input), width, height, r), meanR, meanP)
        val covGp = subtractProduct(boxMean(mul(guideG, input), width, height, r), meanG, meanP)
        val covBp = subtractProduct(boxMean(mul(guideB, input), width, height, r), meanB, meanP)

        val varRR = subtractProduct(boxMean(mul(guideR, guideR), width, height, r), meanR, meanR, addEps = eps)
        val varRG = subtractProduct(boxMean(mul(guideR, guideG), width, height, r), meanR, meanG)
        val varRB = subtractProduct(boxMean(mul(guideR, guideB), width, height, r), meanR, meanB)
        val varGG = subtractProduct(boxMean(mul(guideG, guideG), width, height, r), meanG, meanG, addEps = eps)
        val varGB = subtractProduct(boxMean(mul(guideG, guideB), width, height, r), meanG, meanB)
        val varBB = subtractProduct(boxMean(mul(guideB, guideB), width, height, r), meanB, meanB, addEps = eps)

        val aR = FloatArray(n)
        val aG = FloatArray(n)
        val aB = FloatArray(n)
        val bCoeff = FloatArray(n)

        for (i in 0 until n) {
            val s00 = varRR[i]; val s01 = varRG[i]; val s02 = varRB[i]
            val s11 = varGG[i]; val s12 = varGB[i]; val s22 = varBB[i]

            // Cofactors of symmetric 3×3 matrix (Sigma + eps*I)
            val c00 = s11 * s22 - s12 * s12
            val c01 = s02 * s12 - s01 * s22
            val c02 = s01 * s12 - s02 * s11
            val c11 = s00 * s22 - s02 * s02
            val c12 = s01 * s02 - s00 * s12
            val c22 = s00 * s11 - s01 * s01

            val det = s00 * c00 + s01 * c01 + s02 * c02
            if (det > 1e-12f) {
                val invDet = 1f / det
                val crp = covRp[i]; val cgp = covGp[i]; val cbp = covBp[i]
                val ar = (c00 * crp + c01 * cgp + c02 * cbp) * invDet
                val ag = (c01 * crp + c11 * cgp + c12 * cbp) * invDet
                val ab = (c02 * crp + c12 * cgp + c22 * cbp) * invDet
                aR[i] = ar
                aG[i] = ag
                aB[i] = ab
                bCoeff[i] = meanP[i] - ar * meanR[i] - ag * meanG[i] - ab * meanB[i]
            } else {
                bCoeff[i] = meanP[i]
            }
        }

        val meanAR = boxMean(aR, width, height, r)
        val meanAG = boxMean(aG, width, height, r)
        val meanAB = boxMean(aB, width, height, r)
        val meanB0 = boxMean(bCoeff, width, height, r)

        val q = FloatArray(n) { i ->
            (meanAR[i] * guideR[i] + meanAG[i] * guideG[i] + meanAB[i] * guideB[i] + meanB0[i]).coerceIn(0f, 1f)
        }
        return finishAlpha(q, width, height)
    }

    /** Pure-JVM testable Grayscale Fast Guided Filter + smoothstep edge tightening. */
    fun filter(
        guide: FloatArray,
        input: FloatArray,
        width: Int,
        height: Int,
        radius: Int = 4,
        eps: Float = 0.0022f
    ): IntArray {
        val n = width * height
        require(width > 0 && height > 0 && guide.size == n && input.size == n)
        val r = radius.coerceIn(1, (min(width, height) / 4).coerceAtLeast(1))

        val meanI = boxMean(guide, width, height, r)
        val meanP = boxMean(input, width, height, r)
        val corrI = boxMean(mul(guide, guide), width, height, r)
        val corrIp = boxMean(mul(guide, input), width, height, r)

        val a = FloatArray(n)
        val b = FloatArray(n)
        for (i in 0 until n) {
            val varI = (corrI[i] - meanI[i] * meanI[i]).coerceAtLeast(0f)
            val covIp = corrIp[i] - meanI[i] * meanP[i]
            val ai = covIp / (varI + eps)
            a[i] = ai
            b[i] = meanP[i] - ai * meanI[i]
        }

        val meanA = boxMean(a, width, height, r)
        val meanB = boxMean(b, width, height, r)

        val q = FloatArray(n) { i -> (meanA[i] * guide[i] + meanB[i]).coerceIn(0f, 1f) }
        return finishAlpha(q, width, height)
    }

    /**
     * Gentle 1px boundary anti-jagging + smoothstep edge tightening so curves along bowls,
     * plates, and food look silky-smooth with zero staircase teeth.
     */
    private fun finishAlpha(q: FloatArray, width: Int, height: Int): IntArray {
        val n = width * height
        val smoothed = antiJagEdge(q, width, height)
        val out = IntArray(n)
        for (i in 0 until n) {
            val t = ((smoothed[i] - 0.20f) / 0.60f).coerceIn(0f, 1f)
            val smooth = t * t * (3f - 2f * t)
            val a8 = (smooth * 255f).roundToInt().coerceIn(0, 255)
            out[i] = if (a8 < 14) 0 else a8
        }
        return out
    }

    private fun antiJagEdge(src: FloatArray, w: Int, h: Int): FloatArray {
        if (w < 3 || h < 3) return src
        val tmp = src.copyOf()
        for (y in 0 until h) {
            val row = y * w
            for (x in 1 until w - 1) {
                val c = src[row + x]
                if (c > 0.02f && c < 0.98f) {
                    tmp[row + x] = (src[row + x - 1] + 2f * c + src[row + x + 1]) * 0.25f
                }
            }
        }
        val out = tmp.copyOf()
        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 0 until w) {
                val c = tmp[row + x]
                if (c > 0.02f && c < 0.98f) {
                    out[row + x] = (tmp[row - w + x] + 2f * c + tmp[row + w + x]) * 0.25f
                }
            }
        }
        return out
    }

    /**
     * Multi-ring (radius 3, 2-pass) distance-weighted foreground color decontamination:
     * pulls RGB of semi-transparent edge pixels cleanly toward nearby solid interior food/plate
     * pixels so background table color never bleeds as a dark halo inside the white sticker ring.
     */
    fun decontaminateEdgePixels(pixels: IntArray, width: Int, height: Int) {
        val n = width * height
        if (width < 3 || height < 3 || pixels.size != n) return

        // Clear ghost alpha pixels first
        for (i in 0 until n) {
            if ((pixels[i] ushr 24) < 14) pixels[i] = 0
        }

        // Two passes propagate pure foreground color outward across wider 2-3px feathered rims
        val radius = 3
        repeat(2) { pass ->
            val copy = pixels.clone()
            val solidThreshold = if (pass == 0) 232 else 170
            for (y in 0 until height) {
                val row = y * width
                for (x in 0 until width) {
                    val i = row + x
                    val argb = copy[i]
                    val alpha = argb ushr 24
                    if (alpha < 14 || alpha >= 232) continue

                    var sumR = 0f
                    var sumG = 0f
                    var sumB = 0f
                    var wSum = 0f
                    val y0 = max(0, y - radius)
                    val y1 = min(height - 1, y + radius)
                    val x0 = max(0, x - radius)
                    val x1 = min(width - 1, x + radius)
                    for (yy in y0..y1) {
                        val rOff = yy * width
                        val dy = yy - y
                        for (xx in x0..x1) {
                            val nb = copy[rOff + xx]
                            val na = nb ushr 24
                            if (na >= solidThreshold) {
                                val dx = xx - x
                                val w = (na / 255f) / (1f + dx * dx + dy * dy)
                                sumR += ((nb ushr 16) and 255) * w
                                sumG += ((nb ushr 8) and 255) * w
                                sumB += (nb and 255) * w
                                wSum += w
                            }
                        }
                    }
                    if (wSum > 0f) {
                        val wFg = (1f - alpha / 255f).coerceIn(0.32f, 0.92f)
                        val curR = (argb ushr 16) and 255
                        val curG = (argb ushr 8) and 255
                        val curB = argb and 255
                        val nr = (curR * (1f - wFg) + (sumR / wSum) * wFg).roundToInt().coerceIn(0, 255)
                        val ng = (curG * (1f - wFg) + (sumG / wSum) * wFg).roundToInt().coerceIn(0, 255)
                        val nb = (curB * (1f - wFg) + (sumB / wSum) * wFg).roundToInt().coerceIn(0, 255)
                        pixels[i] = (alpha shl 24) or (nr shl 16) or (ng shl 8) or nb
                    }
                }
            }
        }
    }

    internal fun bilinearResizeMask(src: IntArray, sw: Int, sh: Int, dw: Int, dh: Int): FloatArray {
        val out = FloatArray(dw * dh)
        if (sw == dw && sh == dh) {
            for (i in src.indices) out[i] = (src[i].coerceIn(0, 255)) / 255f
            return out
        }
        val scaleX = if (dw > 1) (sw - 1).toFloat() / (dw - 1).toFloat() else 0f
        val scaleY = if (dh > 1) (sh - 1).toFloat() / (dh - 1).toFloat() else 0f
        for (y in 0 until dh) {
            val sy = y * scaleY
            val y0 = sy.toInt().coerceIn(0, sh - 1)
            val y1 = min(sh - 1, y0 + 1)
            val fy = sy - y0
            val r0 = y0 * sw
            val r1 = y1 * sw
            val dstRow = y * dw
            for (x in 0 until dw) {
                val sx = x * scaleX
                val x0 = sx.toInt().coerceIn(0, sw - 1)
                val x1 = min(sw - 1, x0 + 1)
                val fx = sx - x0
                val top = src[r0 + x0] * (1f - fx) + src[r0 + x1] * fx
                val bot = src[r1 + x0] * (1f - fx) + src[r1 + x1] * fx
                out[dstRow + x] = ((top * (1f - fy) + bot * fy) / 255f).coerceIn(0f, 1f)
            }
        }
        return out
    }

    private fun mul(a: FloatArray, b: FloatArray): FloatArray = FloatArray(a.size) { a[it] * b[it] }

    private fun subtractProduct(
        corr: FloatArray,
        meanA: FloatArray,
        meanB: FloatArray,
        addEps: Float = 0f
    ): FloatArray = FloatArray(corr.size) { corr[it] - meanA[it] * meanB[it] + addEps }

    /** O(N) separable sliding-window box filter with exact clamped bounds. */
    private fun boxMean(src: FloatArray, w: Int, h: Int, r: Int): FloatArray {
        val tmp = FloatArray(w * h)
        val prefix = FloatArray(max(w, h) + 1)
        for (y in 0 until h) {
            val row = y * w
            prefix[0] = 0f
            for (x in 0 until w) prefix[x + 1] = prefix[x] + src[row + x]
            for (x in 0 until w) {
                val x0 = max(0, x - r)
                val x1 = min(w - 1, x + r)
                tmp[row + x] = (prefix[x1 + 1] - prefix[x0]) / (x1 - x0 + 1)
            }
        }
        val out = FloatArray(w * h)
        for (x in 0 until w) {
            prefix[0] = 0f
            for (y in 0 until h) prefix[y + 1] = prefix[y] + tmp[y * w + x]
            for (y in 0 until h) {
                val y0 = max(0, y - r)
                val y1 = min(h - 1, y + r)
                out[y * w + x] = (prefix[y1 + 1] - prefix[y0]) / (y1 - y0 + 1)
            }
        }
        return out
    }
}
