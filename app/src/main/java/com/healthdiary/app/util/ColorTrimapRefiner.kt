package com.healthdiary.app.util

import kotlin.math.abs

/**
 * Multi-angle TTA consensus fusion + 3D RGB color-likelihood trimap refinement.
 *
 * Solves two root causes of meal-photo cutout artifacts across different camera angles:
 * 1. Viewpoint/flip inconsistency & single-view hallucinations (over-cut / under-cut):
 *    fusing aspect-preserving, horizontally flipped, and edge-padded probability maps with
 *    disagreement damping + 3-view median suppresses single-angle false positives while
 *    keeping subjects consistent regardless of left/right camera tilt.
 * 2. Uncertain-band table shadows & dim dish rims:
 *    building smoothed 16×16×16 RGB histograms from sure foreground vs sure background and
 *    refining only the uncertain band trims background-colored clutter (fixing over-cut) and
 *    rescues foreground-colored bowl/food rims (fixing under-cut).
 */
internal object ColorTrimapRefiner {

    private const val BINS = 16
    private const val TOTAL_BINS = BINS * BINS * BINS

    /**
     * Fuse aspect-preserving [aspect], horizontally-flipped-and-restored [hflip], and
     * optional context-padded [padded] probability maps (`[0f..1f]`, [size]×[size]).
     */
    fun fuseMultiViewMasks(
        aspect: FloatArray,
        hflip: FloatArray?,
        padded: FloatArray?,
        size: Int
    ): FloatArray {
        val n = aspect.size
        if (n == 0) return aspect
        val flip = hflip?.takeIf { it.size == n } ?: aspect
        val sym = FloatArray(n)
        for (i in 0 until n) {
            val a = aspect[i]
            val f = flip[i]
            val mean = 0.5f * (a + f)
            val low = minOf(a, f)
            val diff = abs(a - f)
            // Where original and flipped views strongly disagree, damp toward the lower consensus
            // to kill single-angle background hallucinations (over-cut).
            val disagreeWeight = ((diff - 0.22f) / 0.38f).coerceIn(0f, 1f)
            sym[i] = mean * (1f - 0.65f * disagreeWeight) + low * (0.65f * disagreeWeight)
        }

        val pad = padded?.takeIf { it.size == n } ?: return sym
        // Border leak guard: reject padded view if it flooded the outer frame with high probability
        val borderSym = borderMean(sym, size)
        val borderPad = borderMean(pad, size)
        if (borderPad > borderSym + 0.14f && borderPad > 0.24f) {
            return sym
        }

        return FloatArray(n) { i ->
            val a = aspect[i]
            val f = flip[i]
            val p = pad[i]
            val med = median3(a, f, p)
            val combined = if (med >= 0.50f) {
                // 2-of-3 views agree on foreground: rescue single-angle under-cut without dragging toward min
                0.78f * med + 0.22f * ((a + f + p) / 3f)
            } else {
                // 2-of-3 views agree on background: strongly suppress single-angle over-cut
                0.75f * med + 0.25f * sym[i]
            }
            combined.coerceIn(0f, 1f)
        }
    }

    /**
     * Refine [prob] (`[0f..1f]`) inside its uncertain band using a smoothed 3D RGB color
     * likelihood model learned from sure foreground and sure background pixels of [pixels].
     */
    fun refine(
        prob: FloatArray,
        pixels: IntArray,
        width: Int,
        height: Int
    ): FloatArray {
        val n = width * height
        if (width < 12 || height < 12 || prob.size != n || pixels.size != n) return prob

        val fgHist = FloatArray(TOTAL_BINS)
        val bgHist = FloatArray(TOTAL_BINS)
        val binIndex = IntArray(n)
        var fgCount = 0
        var bgCount = 0
        val borderBand = minOf(6, minOf(width, height) / 6).coerceAtLeast(1)

        for (y in 0 until height) {
            val row = y * width
            val yBorder = y < borderBand || y >= height - borderBand
            for (x in 0 until width) {
                val i = row + x
                val c = pixels[i]
                val rb = (c ushr 20) and 15
                val gb = (c ushr 12) and 15
                val bb = (c ushr 4) and 15
                val idx = (rb shl 8) or (gb shl 4) or bb
                binIndex[i] = idx
                val p = prob[i]
                val onBorder = yBorder || x < borderBand || x >= width - borderBand
                if (p >= 0.74f) {
                    fgHist[idx] += 1f
                    fgCount++
                } else if (p <= 0.08f || (onBorder && p < 0.26f)) {
                    bgHist[idx] += 1f
                    bgCount++
                }
            }
        }

        if (fgCount < 60 || bgCount < 60) return prob

        val smoothFg = smoothHistogram3d(fgHist)
        val smoothBg = smoothHistogram3d(bgHist)
        val invFg = 1f / (smoothFg.sum() + 1e-6f)
        val invBg = 1f / (smoothBg.sum() + 1e-6f)
        for (i in 0 until TOTAL_BINS) {
            smoothFg[i] *= invFg
            smoothBg[i] *= invBg
        }

        val out = prob.copyOf()
        val eps = 1e-5f
        for (i in 0 until n) {
            val p = prob[i]
            if (p <= 0.08f || p >= 0.78f) continue
            val idx = binIndex[i]
            val pFg = smoothFg[idx]
            val pBg = smoothBg[idx]
            val like = (pFg + eps) / (pFg + pBg + 2f * eps)
            var refined = p * 0.70f + like * 0.30f
            if (like < 0.20f && p < 0.56f) {
                // Strong background color match -> suppress residual shadow / table over-cut
                refined = p * 0.52f
            } else if (like > 0.80f && p > 0.16f) {
                // Strong foreground color match -> rescue dimly lit bowl / dish edge under-cut
                refined = maxOf(refined, p * 0.78f + 0.18f)
            }
            out[i] = refined.coerceIn(0f, 1f)
        }
        return out
    }

    private fun borderMean(mask: FloatArray, size: Int): Float {
        if (size <= 0 || mask.size < size * size) return 0f
        var sum = 0f
        val lastRow = (size - 1) * size
        for (i in 0 until size) {
            sum += mask[i] + mask[lastRow + i] + mask[i * size] + mask[i * size + size - 1]
        }
        return sum / (4f * size)
    }

    private fun median3(a: Float, b: Float, c: Float): Float =
        maxOf(minOf(a, b), minOf(maxOf(a, b), c))

    /** Separable 1-2-1 smoothing along R, G, B histogram axes for smooth color generalization. */
    private fun smoothHistogram3d(src: FloatArray): FloatArray {
        val tmp1 = FloatArray(TOTAL_BINS)
        val tmp2 = FloatArray(TOTAL_BINS)
        val out = FloatArray(TOTAL_BINS)

        // Along B axis (stride 1)
        for (r in 0 until BINS) for (g in 0 until BINS) {
            val base = (r shl 8) or (g shl 4)
            for (b in 0 until BINS) {
                val b0 = (b - 1).coerceAtLeast(0)
                val b2 = (b + 1).coerceAtMost(BINS - 1)
                tmp1[base + b] = (src[base + b0] + 2f * src[base + b] + src[base + b2]) * 0.25f
            }
        }
        // Along G axis (stride 16)
        for (r in 0 until BINS) {
            val rBase = r shl 8
            for (g in 0 until BINS) {
                val g0 = ((g - 1).coerceAtLeast(0)) shl 4
                val g1 = g shl 4
                val g2 = ((g + 1).coerceAtMost(BINS - 1)) shl 4
                for (b in 0 until BINS) {
                    tmp2[rBase or g1 or b] =
                        (tmp1[rBase or g0 or b] + 2f * tmp1[rBase or g1 or b] + tmp1[rBase or g2 or b]) * 0.25f
                }
            }
        }
        // Along R axis (stride 256)
        for (r in 0 until BINS) {
            val r0 = ((r - 1).coerceAtLeast(0)) shl 8
            val r1 = r shl 8
            val r2 = ((r + 1).coerceAtMost(BINS - 1)) shl 8
            for (gb in 0 until 256) {
                out[r1 or gb] = (tmp2[r0 or gb] + 2f * tmp2[r1 or gb] + tmp2[r2 or gb]) * 0.25f
            }
        }
        return out
    }
}
