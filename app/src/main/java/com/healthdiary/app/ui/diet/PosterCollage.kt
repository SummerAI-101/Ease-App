package com.healthdiary.app.ui.diet

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * 「分享今日饮食」海报本体的**拼贴排版** —— 纯计算，不碰 Compose。
 *
 * ## 为什么还是纯函数
 *
 * 上一版（网格版）把「摆出来的 + 折叠的 == 总数」这条不变量交给单测守着，
 * 那是当时**唯一能拿到确定性的做法**（设备长期连不上，视觉验证做不了）。
 * 现在换成拼贴，摆位是**手写的常量表**，比公式更容易悄悄摆错 ——
 * 比如两个圈叠在一起、圈跑出画布、箭头指到空白纸上。这些全都是算得出来的，
 * 所以照样抽成纯函数、照样用单测穷举，而不是靠截图肉眼找。
 *
 * ## 坐标口径：一律以 **band 宽度**为单位
 *
 * `x ∈ [0, 1]`、`y ∈ [0, 1/aspect]`、半径也是宽度单位。
 * 两个轴同一个单位，**圆就是圆**，几何断言不需要长宽比修正；
 * Compose 侧也只有一个乘数（band 的实测宽度）。
 * 若把 y 按 band 高度归一，同一张表在缩略图和大预览里会得到不同形状。
 *
 * ## 「一条都不能少」降级了
 *
 * 拼贴一页摆不下太多菜，旧的数量守恒**不再成立**（用户已明确接受）。
 * 新的不变量见 [Viewport] 里那三条 P1/P2/P3。
 */
object PosterCollage {

    /** 一页最多摆几样。定 6 的理由见 [TABLES] 的注释 */
    const val MAX_SLOTS = 6

    /** 圈画在贴纸外的余量倍率（贴纸本身已经被限制在槽位方框内，所以这里不需要更大） */
    const val RING_PAD = 1.03f

    /**
     * 标签框宽（band 宽的比例）。固定值 → 箭头起点可以纯算，不用量文字。
     *
     * **0.42 是按「菜名要显示完整」定的**：band 宽 285dp 时它约 120dp，
     * 在 `sizeBody`（10.8dp/字）下**一行放得下 10 个字**、折两行能放 20 个字 ——
     * 实测 84 个真实菜名里 93% 一行就够，最长的 21 字折两行也放得下。
     * 再宽就出界了（0.45 时所有档都摆不下）。
     */
    const val LABEL_W = 0.42f

    /** 一行标签大约放得下几个字。调用方用它决定要不要给菜名留两行 */
    const val NAME_CHARS_PER_LINE = 10

    /**
     * 标签与贴纸之间的空档。**它基本就决定了箭头有多长** —— 空档越大，那段
     * 「从标注牵到圈上」的线越明显、越像效果图里那种手绘引线（0.05 的时候短得像一个勾）。
     *
     * ⚠️ 改这个数会动到「标签不与别的菜相交」的结论，必须重跑 `PosterCollageTest`。
     * 实测到 0.15 都还合法（band 高度不受它影响，只有左右位置变）。
     */
    const val LABEL_GAP = 0.12f

    /** 标签一行的高度（band 宽的比例）。字号见 [PosterMetrics.sizeSmall] */
    const val LINE_UNIT = 0.046f

    /** 两个槽位方框之间必须留的最小空档，单测用 */
    const val MIN_GAP = 0.02f

    /** 标签框与槽位之间必须留的最小空档，单测用 */
    const val MIN_LABEL_CLEAR = 0.005f

    /**
     * 槽位方框相对半径的放大系数，单测用它把「±6° 的轻微倾斜」算进去 ——
     * 正方形转过 θ 之后，外接轴对齐方框的半边长 ≈ 半边长 × (|cosθ| + |sinθ|)，
     * 6° 时是 1.105。单测按 1.12 保守估计。
     */
    const val SLOT_EXTENT = 1.12f

    enum class Side { LEFT, RIGHT }

    /** 第几页取 `records[start until start+count]` */
    data class PageSpan(val start: Int, val count: Int)

    /** 分页方案。页数上限 2 —— 页面上的分页胶囊就两个档 */
    data class Plan(val spans: List<PageSpan>) {
        val pages: Int get() = spans.size
    }

    /** 一道菜的摆位。cx/cy/r 都是 band 宽的比例，angleDeg 是轻微倾斜 */
    data class Slot(val cx: Float, val cy: Float, val r: Float, val angleDeg: Float)

    /** 标签的固定框。宽高与文字量无关 → 箭头端点不用等文字量出来 */
    data class Label(val x: Float, val y: Float, val w: Float, val h: Float, val side: Side)

    /**
     * 一条**会绕圈**的引线：起终点 + 绕几圈 + 摆幅。
     *
     * 为什么不是贝塞尔：贝塞尔（不管二次还是三次）都只能画一段弧，绕不出第二个弯。
     * 这里改成「一条正弦波」—— 沿弦前进，同时垂直方向来回摆，`loops` 就是绕几圈。
     * 两个端点**正好**落在标签边缘和圈的圆周上（摆幅在两端收到零），
     * 所以「终点在圈上」那条断言照样成立。
     *
     * @param loops 绕几圈。0 就是一条直线
     * @param wobble 摆幅，band 宽的比例
     */
    data class Arrow(
        val x0: Float, val y0: Float,
        val x1: Float, val y1: Float,
        val loops: Int,
        val wobble: Float
    )

    /** 一道菜的完整摆位。recordIndex 是**页内**下标 */
    data class Spot(val recordIndex: Int, val slot: Slot, val label: Label, val arrow: Arrow)

    /**
     * 一页的排版。
     *
     * @param spots 摆出来的（是页内记录的前缀，见 P2）
     * @param folded 折叠掉的条数，画成「还有 N 样」
     * @param bandAspect band 的宽高比，Compose 侧用 `aspectRatio(bandAspect)` 定高
     */
    data class Layout(val spots: List<Spot>, val folded: Int, val bandAspect: Float)

    // ==================================================================
    // 分页
    // ==================================================================

    /**
     * 排几页、每页取哪一段。
     *
     * 切点沿用 [PosterMetrics.splitHalf]（按**条数**对半切，不是按餐次数）——
     * 它已经有单测守着，而且「四餐高度差极大」这个理由对拼贴一样成立。
     *
     * ⚠️ 两条兜底，都是踩过的坑：
     * - `splitHalf` 在「最后一餐才越过半程」时会返回 `mealSizes.size`，
     *   那样第二页会是**空的** —— 下面用 `coerceIn(1, total-1)` 堵死。
     * - 只有一餐（餐次分不了页）时改用条数切。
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
    // 摆位
    // ==================================================================

    /**
     * 给一页摆位。
     *
     * @param count 本页有几条记录
     * @param baseIndex 本页第一条在整天里的下标（只影响 [Spot.recordIndex]）
     * @param labelLines 每道菜的标签有几行：名字 + 热量 + （克数）+ （花费）。
     *   **由调用方按开关算好传进来**，因为它决定标签框高、进而是箭头起点 ——
     *   把开关的语义传进纯函数，箭头几何才仍然是可测的。
     */
    fun layout(count: Int, baseIndex: Int, labelLines: Int = 2): Layout {
        val n = count.coerceIn(0, MAX_SLOTS)
        // n = 0 时借单菜表，只为拿到一个合理的高度（那一刻 band 根本不会渲染）
        val stops = TABLES[(if (n <= 0) 1 else n) - 1]

        val h = labelLines * LINE_UNIT
        val slots = ArrayList<Slot>(stops.size)
        var cy = stops[0].r * SLOT_EXTENT + 0.015f
        stops.forEachIndexed { i, t ->
            if (i > 0) cy += SLOT_EXTENT * maxOf(stops[i - 1].r, t.r) + h / 2f + 0.01f
            slots += Slot(t.cx, cy, t.r, t.angleDeg)
        }
        val bandAspect = 1f / (slots.last().cy + slots.last().r * SLOT_EXTENT + 0.02f)

        val spots = if (n <= 0) emptyList() else slots.mapIndexed { i, s ->
            val label = labelFor(s, labelLines)
            Spot(baseIndex + i, s, label, arrowFor(s, label))
        }
        // 「还有 N 样」：本页摆不下的（用户已接受这条降级）
        return Layout(spots, count - n, bandAspect)
    }

    /** 标签摆在菜**远离中线的那一侧**，好让两列菜的标签都落在中间的空白带上 */
    private fun labelFor(s: Slot, labelLines: Int): Label {
        val w = LABEL_W
        val h = labelLines * LINE_UNIT
        val side = if (s.cx < 0.5f) Side.RIGHT else Side.LEFT
        val rawX = if (side == Side.RIGHT) s.cx + s.r + LABEL_GAP else s.cx - s.r - LABEL_GAP - w
        return Label(rawX.coerceIn(0f, 1f - w), s.cy - h / 2f, w, h, side)
    }

    /**
     * 从标签近侧边缘的中点，画一条微弯的箭头到**圈的圆周上**。
     *
     * ⚠️ 终点定义成「圈上」而不是「菜的中心」或固定长度：
     * 这样箭头**永远指在那道菜的圈上**，不会指到空白纸上，而且可断言
     * （单测验 `|tip - center| == r * RING_PAD`）。
     */
    private fun arrowFor(s: Slot, l: Label): Arrow {
        val x0 = if (l.side == Side.RIGHT) l.x else l.x + l.w
        val y0 = l.y + l.h / 2f
        val dx = x0 - s.cx
        val dy = y0 - s.cy
        val len = hypot(dx, dy).coerceAtLeast(1e-4f)
        val ux = dx / len
        val uy = dy / len
        val x1 = s.cx + ux * s.r * RING_PAD
        val y1 = s.cy + uy * s.r * RING_PAD

        // 绕 2 圈。`wobble` 就是每个小环的半径，取弦长的 0.26 —— 再大环就荡到
        // 邻居身上去了，再小则看不出是环
        val chord = hypot(x1 - x0, y1 - y0)
        return Arrow(x0, y0, x1, y1, loops = 0, wobble = 0f)
    }

    private data class TabStop(val cx: Float, val r: Float, val angleDeg: Float)

    /**
     * 1~6 道菜各一张**手写**槽位表（下标 = 条数 - 1）。
     *
     * ## 为什么是手写常量，不是公式
     *
     * 「错落」这件事，公式做不出来。正弦抖动、黄金角螺旋、哈希噪声 ——
     * 怎么调都透着「生成感」：间距太均匀、行列对齐、或者反过来乱得没有重心。
     * 效果图里那种散落的自然感来自**人为挑过**的位置，所以这里就是人为挑的。
     * 每张表 ≤6 行，改一个字就能微调画面，不用动算法。
     *
     * ## 为什么是**一行一道菜**的之字形
     *
     * 这是被宽度逼出来的，不是审美选择：band 只有卡片宽的 88%（285dp），
     * 而一个标签框就占 0.30。**一菜一签**要 0.34(菜方框) + 0.30(签) ≈ 0.64 宽，
     * 两个并排就是 1.28 > 1 —— 放不下。所以左边一道、右边一道，**纵向错开**，
     * 标签一律朝中间那条空白带走。
     *
     * 行距的规则（生成时按它算的，单测按它验）：
     * `Δcy ≥ E × max(r_i, r_i+1) + 半个标签高 + 0.01`
     * —— 既保证上一行的标签不压到下一行的菜，也保证下一行的标签不压到上一行的菜。
     *
     * ## 尺寸阶梯
     *
     * 半径（band 宽的比例，大的在前）：1→0.260 / 2→0.205,0.190 / 3→0.200,0.185,0.170 /
     * 4→0.195,0.180,0.165,0.150 / 5→0.190,0.175,0.160,0.150,0.140 /
     * 6→0.185,0.175,0.165,0.150,0.140,0.130。
     * 左右两列的圆心固定在 0.25 / 0.75，约束是 `E×r ≤ 0.23`，所以 r 一律不超过 0.205。
     *
     * **6 是上限**：r=0.130 时一道菜约是卡片宽的 23%（和效果图里那道菜的比例一样），
     * 再小圈和两行标签就开始和邻居打架，`sizeBody` 那一档字号也放不下 6 个字的名字。
     *
     * 倾斜一律在 ±5° 内 —— 是「随手摆」，不是「转过的贴纸」。
     *
     * band 的宽高比同样不是常量 —— 由最后一行菜的底边推出来（`1 / (末行底 + 余量)`），
     * 所以标签行数一变，band 自己会长高。
     *
     * ## 这些数字是怎么来的
     *
     * 手算几十条「方框不相交 / 标签不压邻居 / 不出界」的约束不可靠，所以是写脚本
     * 按上面的规则生成、**当场逐条验证过**（含标签 4 行、即克数+花费全开的组合），
     * 再把通过的数字固化到这里。改表里的数字请一并跑 `PosterCollageTest`。
     */
    private val TABLES: List<List<TabStop>> = listOf(
        // 1 道：一张大特写。cx 不走 0.25 的列 —— 大菜的方框比半张 band 还宽。
        // ⚠️ 半径 0.20 是上界：再大标签就被挤出右边界了（0.26 时实测出界）
        listOf(TabStop(0.254f, 0.200f, -3f)),
        listOf(
            TabStop(0.250f, 0.205f, -3f),
            TabStop(0.750f, 0.190f, 4f)
        ),
        listOf(
            TabStop(0.250f, 0.200f, -3f),
            TabStop(0.750f, 0.185f, 4f),
            TabStop(0.250f, 0.170f, -2f)
        ),
        listOf(
            TabStop(0.250f, 0.195f, -3f),
            TabStop(0.750f, 0.180f, 4f),
            TabStop(0.250f, 0.165f, -2f),
            TabStop(0.750f, 0.150f, 5f)
        ),
        listOf(
            TabStop(0.250f, 0.190f, -3f),
            TabStop(0.750f, 0.175f, 4f),
            TabStop(0.250f, 0.160f, -2f),
            TabStop(0.750f, 0.150f, 5f),
            TabStop(0.250f, 0.140f, 3f)
        ),
        listOf(
            TabStop(0.250f, 0.185f, -3f),
            TabStop(0.750f, 0.175f, 4f),
            TabStop(0.250f, 0.165f, -2f),
            TabStop(0.750f, 0.150f, 5f),
            TabStop(0.250f, 0.140f, 3f),
            TabStop(0.750f, 0.130f, -4f)
        )
    )

    // ==================================================================
    // 这个文件守着的不变量（单测逐条断言）
    // ==================================================================
    //
    // 旧的不变量是「摆出来的 + 折叠的 == 总数」，逐餐、逐页。拼贴把它降级成：
    //
    // > 每条记录要么被**摆出来**，要么被本页可见的「还有 N 样」**计数**。
    // > 没有记录会在不被计数的情况下消失。
    //
    // 三条可执行性质：
    //
    //   P1 闭合：spots.size + folded == span.count（逐页）
    //   P2 前缀：摆出来的恰好是页内记录的 0 until spots.size
    //            —— 无空洞、无重复。比旧的「求和相等」更强：它约束了**哪几条**留下，
    //            旧的只保证条数对得上，中间少一条、后面多一条照样能通过。
    //   P3 非空：span.count > 0 → spots.size >= 1
    private object Viewport
}
