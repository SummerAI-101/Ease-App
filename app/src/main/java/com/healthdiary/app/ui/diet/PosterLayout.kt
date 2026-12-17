package com.healthdiary.app.ui.diet

import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * 分享图的**版式规划**：五款模板各一套排列规则，纯计算、不碰 Compose。
 *
 * ## 为什么五套而不是一套 + 换皮
 *
 * 需求要求五款「必须建立五套独立的视觉设计体系」——排列方式、图片尺寸与裁切、
 * 文字位置、版式结构都要不一样，**不能靠换颜色冒充新模板**。
 * 但「都不一样」不等于「都乱写」：真正会出错的是几何（图片叠在一起、文字出界、
 * 食物被裁歪），而几何是**算得出来**的。所以五套排列都在这里用同一种方式产出，
 * 由 `PosterLayoutTest` 对**五套逐一**跑同一组断言。
 *
 * ## 坐标口径
 *
 * 一律以 **band 宽度**为单位：`x ∈ [0,1]`、`y ∈ [0, 1/aspect]`、图片的
 * 半宽 `hw` 半高 `hh` 也是宽度单位。两个轴同一个单位，**圆就是圆、方就是方**，
 * 断言不需要长宽比修正，Compose 侧只有一个乘数（band 的实测宽度）。
 */
object PosterLayout {

    /** 一页最多摆几样。超过就分页或折成「还有 N 样」 */
    const val MAX_SLOTS = 6

    /** 标签一行的高度（band 宽的比例） */
    const val LINE_UNIT = 0.046f

    /** 两个图形之间必须留的最小空档，单测用 */
    const val MIN_GAP = 0.018f

    /** 标签框与**别人**的图之间必须留的最小空档，单测用 */
    const val MIN_LABEL_CLEAR = 0.008f

    /**
     * 图形相对半宽/半高的放大系数，单测用它把「轻微倾斜」算进去 ——
     * 矩形转过 θ 后外接轴对齐框的半边长 ≈ 半边长 × (|cosθ| + |sinθ|)，
     * 6° 时是 1.105。按 1.12 保守估计。
     */
    const val EXTENT = 1.12f

    /** 图片怎么放进框里 */
    enum class Fit {
        /** 完整放进去（不裁），空白由底色兜 */
        FIT,

        /** 铺满框、超出部分裁掉 —— 画册/杂志那种"摄影裁切" */
        CROP
    }

    /** 文字在标签框里怎么对齐 */
    enum class Align { START, CENTER, END }

    /** 第几页取 `records[start until start+count]` */
    data class PageSpan(val start: Int, val count: Int)

    data class Plan(val spans: List<PageSpan>) {
        val pages: Int get() = spans.size
    }

    /**
     * 一张图的摆位。`cx/cy` 是中心，`hw/hh` 是**半宽/半高**（宽度单位）。
     * ⚠️ 非正方形只能靠 hw ≠ hh —— 这正是画册/杂志和网格的区别所在。
     */
    data class Slot(
        val cx: Float,
        val cy: Float,
        val hw: Float,
        val hh: Float,
        val angleDeg: Float,
        val fit: Fit
    )

    /**
     * 名称的呈现方式。**三种各走各的绘制逻辑**，不混在一起：
     * - [ARC] 沿虚线圆外侧的**弧形名称**（另有上/下之分）
     * - [ARROW] **手绘引线**把菜名牵到食物圈上
     * - [PLAIN] 只要名称、图片、虚线圆，**不加任何额外绘制**
     */
    enum class NameStyle { ARC, ARROW, PLAIN }

    /** 名称在圈的哪一侧 —— 渲染层据此决定"怎么画" */
    enum class Side2 { ABOVE, BELOW, LEFT, RIGHT }

    /**
     * 名称的固定框（**沿着虚线圆圈外侧的弧形**排，不再用箭头连线）。
     *
     * 宽高与文字量无关，摆位时就能算出来 —— 弧形只是在框内怎么画的问题。
     */
    data class Label(
        val x: Float,
        val y: Float,
        val w: Float,
        val h: Float,
        val align: Align,
        /** 弧线在圈的上方（向上凸）还是下方（向下凹） */
        val side: Side2 = Side2.ABOVE
    )

    /**
     * 一条手绘引线：`(x0,y0)` 在圈的圆周上（贴着食物外轮廓），`(x1,y1)` 在菜名框的边上。
     * 渲染成**一条均匀虚线的单弧 + 实线箭头**。
     */
    data class Arrow(
        val x0: Float,
        val y0: Float,
        val x1: Float,
        val y1: Float
    )

    /** 一道菜的完整摆位。index 是**页内**下标 */
    data class Spot(
        val index: Int,
        val slot: Slot,
        val label: Label,
        /** 只有 [NameStyle.ARROW] 才有 */
        val arrow: Arrow? = null
    )

    data class Layout(
        val spots: List<Spot>,
        val folded: Int,
        val bandAspect: Float
    )

    // ==================================================================
    // 分页
    // ==================================================================

    /**
     * 排几页、每页取哪一段。切点沿用 [PosterMetrics.splitHalf]（按**条数**对半切）。
     *
     * ⚠️ 两条兜底：`splitHalf` 在「最后一餐才越过半程」时会返回 `mealSizes.size`
     * （那样第二页是空的）；只有一餐时它给不出切点，改用条数切。
     */
    fun plan(mealSizes: List<Int>): Plan {
        val total = mealSizes.sum()
        if (total <= MAX_SLOTS) return Plan(listOf(PageSpan(0, total)))
        val half = PosterMetrics.splitHalf(mealSizes)
        val byMeal = if (half in 1 until mealSizes.size) mealSizes.take(half).sum() else 0
        val cut = (if (byMeal in 1 until total) byMeal else minOf(MAX_SLOTS, total - 1))
            .coerceIn(1, total - 1)
        return Plan(listOf(PageSpan(0, cut), PageSpan(cut, total - cut)))
    }

    // ==================================================================
    // 五套排列 —— 参数是先用脚本按同一组断言逐条验证过、再固化到这里的
    // ==================================================================

    /**
     * 复古手帐内部的**版式选项**。
     *
     * ⚠️ 这是「手帐内部的一种排法」，**不是第六个模板** —— 所以页面不新增缩略图，
     * 只由调用方传这个参数。当前默认走 [JournalVariant.SCATTER]，
     * 老的双列之字形完整保留在 [journalS] 里，随时可以切回去。
     */
    enum class JournalVariant {
        /** 双列之字形（老版式，保留） */
        S_SHAPE,

        /** 自由散点：真正散布在整张画布上，不排成列 */
        SCATTER
    }

    /** 按模板选排列。**这里是五款「版式不一样」的唯一开关** */
    fun layout(
        style: PosterStyle,
        count: Int,
        baseIndex: Int,
        labelLines: Int,
        journalVariant: JournalVariant = JournalVariant.S_SHAPE,
        nameStyle: NameStyle = NameStyle.ARROW,
        /** 弧形样式下强制名称在圈的上/下方；null = 上下交替 */
        arcSide: Side2? = null
    ): Layout {
        val n = count.coerceIn(0, MAX_SLOTS)
        return when (style) {
            PosterStyle.NOTEBOOK -> editorial(n, count, baseIndex, labelLines, nameStyle, 4)
            PosterStyle.JOURNAL -> when (journalVariant) {
                JournalVariant.S_SHAPE ->
                    journalS(n, count, baseIndex, labelLines, nameStyle, arcSide)
                JournalVariant.SCATTER ->
                    journalScatter(n, count, baseIndex, labelLines, nameStyle, arcSide)
            }
            PosterStyle.CREAM -> editorial(n, count, baseIndex, labelLines, nameStyle, 0)
            PosterStyle.MENU -> editorial(n, count, baseIndex, labelLines, nameStyle, 1)
            PosterStyle.MAGAZINE -> editorial(n, count, baseIndex, labelLines, nameStyle, 2)
            PosterStyle.WHITE -> editorial(n, count, baseIndex, labelLines, nameStyle, 3)
        }
    }

    /** Caption-first photo layouts. Rows expand with labels, so long names never cover another dish. */
    private fun editorial(n: Int, count: Int, base: Int, lines: Int, nameStyle: NameStyle, variant: Int): Layout {
        if (n == 0) return emptyLayout(count)
        val labelHeight = labelH(lines)
        val spots = ArrayList<Spot>()
        var top = .045f
        if (variant == 1) {
            repeat(n) { index ->
                val half = .145f
                val rowHeight = maxOf(half * EXTENT * 2, labelHeight) + .09f
                val slot = Slot(.22f, top + rowHeight / 2, half, half, 0f, Fit.FIT)
                val label = Label(.46f, slot.cy - labelHeight / 2, .50f, labelHeight, Align.START, Side2.RIGHT)
                spots += Spot(base + index, slot, label, if (nameStyle == NameStyle.ARROW) arrowFor(slot, label) else null)
                top += rowHeight
            }
        } else {
            var index = 0
            while (index < n) {
                val hero = variant == 2 && index == 0
                val columns = if (hero || n == 1) 1 else 2
                val half = if (hero) .27f else if (n == 1) .23f else if (variant == 3) .15f else .18f
                val photoHalfH = if (variant == 0) half * .85f else half
                val rowHeight = photoHalfH * EXTENT * 2 + .05f + labelHeight + .07f
                repeat(minOf(columns, n - index)) { column ->
                    val cx = if (columns == 1) .5f else .25f + column * .5f
                    val slot = Slot(cx, top + photoHalfH * EXTENT, half, photoHalfH, 0f, if (variant == 0 || hero) Fit.CROP else Fit.FIT)
                    val label = Label(cx - .21f, slot.cy + photoHalfH * EXTENT + .035f, .42f, labelHeight, Align.CENTER, Side2.BELOW)
                    spots += Spot(base + index, slot, label, if (nameStyle == NameStyle.ARROW) arrowFor(slot, label) else null)
                    index++
                }
                top += rowHeight
            }
        }
        return Layout(spots, count - n, 1f / (top + .025f))
    }

    /** 名称与虚线圆之间的视觉间距（约 8dp） */
    const val ARC_GAP = 0.030f

    /**
     * 名称贴着虚线圆**外侧**排：[index] 决定在圈上方还是下方 ——
     * 偶数号放下方、奇数号放上方(之字形里正好是左列/右列)，相邻两条名称因此错开，
     * 各自缩进两行之间的空白里，行距不用翻倍。
     */
    private fun arcLabel(
        cx: Float, cy: Float, half: Float, h: Float, index: Int, forced: Side2? = null
    ): Label {
        // 用户选了「上」或「下」就一律照办；没选就上下交替，相邻两条错开、省一半行距
        val above = when (forced) {
            Side2.ABOVE -> true
            Side2.BELOW -> false
            else -> index % 2 == 1
        }
        val x = (cx - LABEL_W / 2f).coerceIn(0f, 1f - LABEL_W)
        val y = if (above) cy - half - ARC_GAP - h else cy + half + ARC_GAP
        return Label(x, y, LABEL_W, h, Align.CENTER, if (above) Side2.ABOVE else Side2.BELOW)
    }

    private fun labelH(lines: Int) = lines * LINE_UNIT

    /** 图注：贴在图下方，宽度与图同宽 */
    private fun caption(s: Slot, h: Float, x: Float, w: Float, align: Align) =
        Label(x, s.cy + s.hh + 0.022f, w, h, align)

    // ------------------------------------------------------------------
    // 01 复古手帐：错落拼贴（一左一右之字形）+ 菜名在侧面 + 卷曲引线
    // ------------------------------------------------------------------

    /**
     * 半径（band 宽的比例，大的在前）—— 手挑的，不是公式推的。
     * 一左一右错开是为了**给标签让出中间那条空白带**：band 只有卡片宽的 88%，
     * 一菜一签并排就要 0.34 + 0.42 宽，两列就是 1.5，放不下。
     */
    private val JOURNAL_R = mapOf(
        1 to listOf(0.200f),
        2 to listOf(0.205f, 0.190f),
        3 to listOf(0.200f, 0.185f, 0.170f),
        4 to listOf(0.195f, 0.180f, 0.165f, 0.150f),
        5 to listOf(0.190f, 0.175f, 0.160f, 0.150f, 0.140f),
        6 to listOf(0.185f, 0.175f, 0.165f, 0.150f, 0.140f, 0.130f)
    )
    private val JOURNAL_ANG = listOf(-3f, 4f, -2f, 5f, 3f, -4f)

    /** 标签与图之间的空档。**它基本决定箭头有多长** */
    const val LABEL_GAP = 0.12f

    /** 手帐的标签框宽。一行约放 10 个字（见 [NAME_CHARS_PER_LINE]） */
    const val LABEL_W = 0.42f

    /** 一行大约放得下几个字。调用方用它决定要不要给菜名留两行 */
    const val NAME_CHARS_PER_LINE = 10

    private fun journalS(
        n: Int, count: Int, base: Int, lines: Int, nameStyle: NameStyle, arcSide: Side2?
    ): Layout {
        if (n <= 0) return emptyLayout(count)
        val rs = JOURNAL_R.getValue(n)
        val h = labelH(lines)
        // 行距随名称样式变：
        // - ARROW：名称挂在**侧面**，行距只要半个标签高
        // - ARC / PLAIN：名称在**上下方**，行距得留出一整个标签高，否则会顶到上一张图
        // ⚠️ ARC/PLAIN 的行距**不等于标签高**：名称上下交替、又分处左右两列，
        // 所以相邻两条名称可以**共用同一段垂直空档**。真正的约束是
        // 「同一列隔一行的那张图，不能被上面那条名称压到」——
        // 也就是两行的高度和要盖住 (r+r)*E + 间距 + 标签高。按这个算出来 0.10 就够，
        // 之前按"一整个标签高"给（0.17）让整张海报高到 1058dp，没必要。
        val step = if (nameStyle == NameStyle.ARROW) h / 2f + 0.01f else 0.10f
        val headPad = if (nameStyle == NameStyle.ARROW) 0.015f else ARC_GAP + h
        val tailPad = if (nameStyle == NameStyle.ARROW) 0.02f else ARC_GAP + h + 0.02f
        // 纵坐标按规则推：行距必须含**半个标签高** —— 克数/花费一开标签会长高，
        // 行距不跟着放宽就会压到相邻的菜上（单测抓出来过）
        // ⚠️ 名称现在排在圈的**上下方**（沿圆外侧弧排），不再挂在侧面 ——
        // 行距里因此要留出**一整个标签高**（含间距），否则上方那条名称会顶到上一张图上。
        // 这是"图片位置不动、只改名称排布"必然带来的高度代价。
        val cys = ArrayList<Float>(n)
        rs.forEachIndexed { i, r ->
            cys += if (i == 0) r * EXTENT + headPad
            else cys[i - 1] + EXTENT * maxOf(rs[i - 1], r) + step
        }
        val hgt = cys[n - 1] + rs[n - 1] * EXTENT + tailPad
        val spots = (0 until n).map { i ->
            val r = rs[i]
            val cx = if (n == 1) r * EXTENT + 0.03f else if (i % 2 == 0) 0.25f else 0.75f
            val cy = cys[i]
            val slot = Slot(cx, cy, r, r, JOURNAL_ANG[i % JOURNAL_ANG.size], Fit.FIT)
            if (nameStyle == NameStyle.ARROW) {
                val right = cx < 0.5f
                val lx = (if (right) cx + r + LABEL_GAP else cx - r - LABEL_GAP - LABEL_W)
                    .coerceIn(0f, 1f - LABEL_W)
                val lb = Label(
                    lx, cy - h / 2f, LABEL_W, h,
                    if (right) Align.START else Align.END,
                    if (right) Side2.RIGHT else Side2.LEFT
                )
                Spot(base + i, slot, lb, arrowFor(slot, lb))
            } else {
                Spot(base + i, slot, arcLabel(cx, cy, r * EXTENT, h, i, arcSide))
            }
        }
        return Layout(spots, count - n, 1f / hgt)
    }

    /**
     * 引线两端：**尾在圈的圆周上**（贴着食物外轮廓、不穿过食物），
     * **头落在菜名框朝向食物那条边**上 —— 从框心朝食物发一条射线打在边界上，
     * 四向通用，且永远不会退化成零向量（早先用"把圆心夹进框里"的写法踩过这个坑）。
     */
    private fun arrowFor(s: Slot, l: Label): Arrow {
        val bcx = l.x + l.w / 2f
        val bcy = l.y + l.h / 2f
        var vx = s.cx - bcx
        var vy = s.cy - bcy
        if (hypot(vx, vy) < 1e-4f) { vx = 0f; vy = -1f }
        val vlen = hypot(vx, vy)
        val nx = vx / vlen
        val ny = vy / vlen
        val tx = if (nx > 1e-6f) (l.w / 2f) / nx else if (nx < -1e-6f) (-l.w / 2f) / nx else Float.MAX_VALUE
        val ty = if (ny > 1e-6f) (l.h / 2f) / ny else if (ny < -1e-6f) (-l.h / 2f) / ny else Float.MAX_VALUE
        val hit = minOf(tx, ty)
        val dx = bcx + nx * hit - s.cx
        val dy = bcy + ny * hit - s.cy
        val len = hypot(dx, dy).coerceAtLeast(1e-4f)
        val ringR = (s.hw + s.hh) / 2f * RING_PAD
        return Arrow(bcx + nx * hit, bcy + ny * hit, s.cx + dx / len * ringR, s.cy + dy / len * ringR)
    }

    /** 圈画在图外多少 */
    const val RING_PAD = 1.03f

    // ==================================================================
    // 分页
    // ==================================================================

    /**
     * 排几页、每页取哪一段。切点沿用 [PosterMetrics.splitHalf]（按**条数**对半切）。
     *
     * ⚠️ 两条兜底：`splitHalf` 在「最后一餐才越过半程」时会返回 `mealSizes.size`
     * （那样第二页是空的）；只有一餐时它给不出切点，改用条数切。
     */
    // ==================================================================
    // 自由散点：紧凑构图 + **整组等比放大填满画布**
    // ==================================================================

    /**
     * 每种数量的**紧凑构图**骨架：`(x, y, r)`，三者同一个相对单位，
     * 位置是"斜三角 / 四角 / 多瓣"的自然摆法，半径取**刚好不重叠的最大值**。
     *
     * ⚠️ 重点是**紧凑**：上一版把食物散在 0~1 的锚点网里再拉一个很高的画布
     * （3 道菜拉到 1.46 高），结果又小又空。现在反过来 ——
     * **骨架摆紧 → 整组等比放大到填满可用宽度**，食物大、间距自然、画面是满的。
     */
    private val SCATTER_PATTERN: Map<Int, List<Triple<Float, Float, Float>>> = mapOf(
        1 to listOf(Triple(0.50f, 0.50f, 0.300f)),
        2 to listOf(
            Triple(0.32f, 0.30f, 0.180f), Triple(0.68f, 0.70f, 0.162f)
        ),
        3 to listOf(
            Triple(0.28f, 0.24f, 0.173f), Triple(0.72f, 0.44f, 0.147f),
            Triple(0.46f, 0.80f, 0.159f)
        ),
        4 to listOf(
            Triple(0.26f, 0.22f, 0.204f), Triple(0.74f, 0.28f, 0.179f),
            Triple(0.30f, 0.72f, 0.188f), Triple(0.72f, 0.80f, 0.171f)
        ),
        5 to listOf(
            Triple(0.24f, 0.20f, 0.121f), Triple(0.72f, 0.24f, 0.107f),
            Triple(0.48f, 0.50f, 0.109f), Triple(0.26f, 0.80f, 0.112f),
            Triple(0.74f, 0.82f, 0.102f)
        ),
        6 to listOf(
            Triple(0.22f, 0.18f, 0.119f), Triple(0.70f, 0.20f, 0.105f),
            Triple(0.46f, 0.46f, 0.111f), Triple(0.22f, 0.76f, 0.109f),
            Triple(0.72f, 0.78f, 0.101f), Triple(0.47f, 0.94f, 0.098f)
        )
    )

    private fun journalScatter(
        n: Int, count: Int, base: Int, lines: Int, nameStyle: NameStyle, arcSide: Side2?
    ): Layout {
        if (n <= 0) return emptyLayout(count)
        val pat = SCATTER_PATTERN.getValue(n)
        val h = labelH(lines)
        val side = 0.035f

        // 1) 骨架的外接框（含轻微倾斜的余量）
        var minX = Float.MAX_VALUE; var maxX = -Float.MAX_VALUE
        var minY = Float.MAX_VALUE; var maxY = -Float.MAX_VALUE
        pat.forEach { (x, y, r) ->
            minX = minOf(minX, x - r * EXTENT); maxX = maxOf(maxX, x + r * EXTENT)
            minY = minOf(minY, y - r * EXTENT); maxY = maxOf(maxY, y + r * EXTENT)
        }
        val spanX = (maxX - minX).coerceAtLeast(0.05f)
        val spanY = (maxY - minY).coerceAtLeast(0.05f)

        // 2) 等比放大 k：先把**宽度**填满（"充分利用画布"的主指标）
        val availW = 1f - side * 2f
        var k = availW / spanX
        // 3) 高度上限：宽高比不低于 0.52 → 高最多 1/0.52 ≈ 1.92（是**高度**方向的上限）
        val maxBandH = 1f / 0.52f
        val needH = spanY * k + (h + ARC_GAP) * 2f
        if (needH > maxBandH) k *= maxBandH / needH
        if (n == 1) k = minOf(k, 0.340f / pat[0].third)

        // 4) 缩放 + 居中，顶部留出"上方名称"的位置
        val topPad = if (nameStyle == NameStyle.ARROW) side else ARC_GAP + h + side
        val cxMid = (minX + maxX) / 2f
        val slots = pat.map { (x, y, r) ->
            Slot(0.5f + (x - cxMid) * k, topPad + (y - minY) * k, r * k, r * k, 0f, Fit.FIT)
        }
        val compBottom = topPad + spanY * k

        // 5) 名称：贴着自己那张图的上/下方，绝不脱离食物
        val labelBoxes = ArrayList<Box>(n)
        val labels = ArrayList<Label>(n)
        val scales = floatArrayOf(1f, 0.80f, 0.62f, 0.48f, 0.36f)
        val sids = listOf(-1f, -0.5f, 0f, 0.5f, 1f)
        val narrowFallback = minOf(LABEL_W, 0.30f)
        for (i in 0 until n) {
            val s0 = slots[i]
            fun clearance(c: Label): Float {
                val cb = Box(c.x + c.w / 2f, c.y + c.h / 2f, c.w / 2f, c.h / 2f)
                var g = Float.MAX_VALUE
                for (j in slots.indices) {
                    g = minOf(g, boxOf(slots[j].cx, slots[j].cy, slots[j].hw).gapTo(cb))
                }
                for (lb in labelBoxes) g = minOf(g, lb.gapTo(cb))
                return g
            }
            var best: Label? = null
            var bestGap = -Float.MAX_VALUE
            var found = false
            for (scale in scales) {
                if (found) break
                val lw = LABEL_W * scale
                val narrow = minOf(lw, s0.hw * 3.2f)
                for (off in sids) {
                    if (found) break
                    val sh = off * 0.07f
                    val aboveOnly = arcSide == Side2.ABOVE
                    val belowOnly = arcSide == Side2.BELOW
                    val cands = if (nameStyle == NameStyle.ARROW) listOf(
                        Label(s0.cx + s0.hw + LABEL_GAP, s0.cy - h / 2f + sh, lw, h, Align.START, Side2.RIGHT),
                        Label(s0.cx - s0.hw - LABEL_GAP - lw, s0.cy - h / 2f + sh, lw, h, Align.END, Side2.LEFT)
                    ) else listOf(
                        Label(
                            s0.cx - narrow / 2f + sh,
                            s0.cy - s0.hh * EXTENT - ARC_GAP - h, narrow, h,
                            Align.CENTER, Side2.ABOVE
                        ),
                        Label(
                            s0.cx - narrow / 2f + sh,
                            s0.cy + s0.hh * EXTENT + ARC_GAP, narrow, h,
                            Align.CENTER, Side2.BELOW
                        )
                    ).filter {
                        (!aboveOnly || it.side == Side2.ABOVE) && (!belowOnly || it.side == Side2.BELOW)
                    }
                    for (raw in cands) {
                        val c = raw.copy(
                            x = raw.x.coerceIn(0f, 1f - raw.w),
                            y = raw.y.coerceAtLeast(0f)
                        )
                        val g = clearance(c)
                        if (g > bestGap) { bestGap = g; best = c }
                        if (g >= MIN_LABEL_CLEAR) { found = true; break }
                    }
                }
            }
            val lb = best ?: Label(
                (s0.cx - narrowFallback / 2f).coerceIn(0f, 1f - narrowFallback),
                s0.cy + s0.hh * EXTENT + ARC_GAP, narrowFallback, h, Align.CENTER, Side2.BELOW
            )
            labels += lb
            labelBoxes += Box(lb.x + lb.w / 2f, lb.y + lb.h / 2f, lb.w / 2f, lb.h / 2f)
        }

        var bottom = compBottom
        for (i in 0 until n) {
            bottom = maxOf(bottom, slots[i].cy + slots[i].hh, labels[i].y + labels[i].h)
        }
        val spots = (0 until n).map { i ->
            val slot = slots[i]
            val lb = labels[i]
            Spot(base + i, slot, lb, if (nameStyle == NameStyle.ARROW) arrowFor(slot, lb) else null)
        }
        return Layout(spots, count - n, 1f / (bottom + side))
    }

    /** 轴对齐包围盒（已乘 EXTENT，含"轻微倾斜"余量）—— 排名称时用来算间隙 */
    private data class Box(val cx: Float, val cy: Float, val hw: Float, val hh: Float) {
        fun gapTo(o: Box): Float {
            val dx = kotlin.math.abs(cx - o.cx) - (hw + o.hw)
            val dy = kotlin.math.abs(cy - o.cy) - (hh + o.hh)
            return if (dx > 0f || dy > 0f) kotlin.math.hypot(maxOf(dx, 0f), maxOf(dy, 0f))
            else -minOf(-dx, -dy)
        }
    }

    private fun boxOf(cx: Float, cy: Float, r: Float) = Box(cx, cy, r * EXTENT, r * EXTENT)

    private fun emptyLayout(count: Int) = Layout(emptyList(), count, 1f)
}
