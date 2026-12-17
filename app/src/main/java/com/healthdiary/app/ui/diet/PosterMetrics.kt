package com.healthdiary.app.ui.diet

/**
 * 「分享今日饮食」海报的**尺寸口径**：画布宽度、导出比例、字号下限、分页切点。
 *
 * ## 它已经不管排版了
 *
 * 换拼贴之前，这里还管「该用哪一档降级、每餐最多摆几样、要不要分页」
 * （`Tier` / `Gaps` / `plan()` / `stickerHeight()`）。改成拼贴之后这些全没了：
 * 摆位归 [PosterCollage]，画布高度由 Compose 实测 + `aspectRatio` 推出来，
 * **不再有任何"估算高度"**。留下的只有两件真正全局的东西：字号口径、分页切点。
 *
 * ## 尺寸口径
 *
 * 全部按**导出像素**算（卡片宽固定 [W] = 1080px）。
 * 画布在设计稿里是 324dp 宽，导出时等比放到 1080px，比例因子 [SCALE] ≈ 3.333。
 * 所以「字号按卡片宽度的百分比」这类要求，换算到这里就是直接乘像素。
 */
object PosterMetrics {

    /** 卡片宽度（导出像素）。所有尺寸都由它推出来 */
    const val W = 1080

    /** 设计稿宽度（dp）。导出比例因子的参照 */
    private const val DESIGN_W = 324f

    /** 设计稿 → 导出像素的比例 */
    const val SCALE = W / DESIGN_W

    /** 最小高度 ≈ 4:5。画布只保证不低于它，实际高度跟随内容 */
    const val MIN_H = 1350

    /**
     * 分页切点：从前往后累加，找到**最接近总条数一半**的位置。
     *
     * 按条数切而不是按餐次数切，是因为四餐的条数差极大（早餐 1 样、晚餐 8 样），
     * 按餐次切会让两页一页撑满、一页空着。
     *
     * ⚠️ 它**可能返回 `mealSizes.size`**（最后一餐才越过半程时），此时第二页会是空的 ——
     * 调用方 [PosterCollage.plan] 必须自己兜住，别直接把返回值当切点用。
     *
     * @return 前一半包含**前几个餐次**（不是记录下标）
     */
    fun splitHalf(mealSizes: List<Int>): Int {
        if (mealSizes.size <= 1) return mealSizes.size
        val total = mealSizes.sum()
        var acc = 0
        for (i in mealSizes.indices) {
            acc += mealSizes[i]
            if (acc * 2 >= total) return i + 1
        }
        return mealSizes.size
    }

    // ------------------------------------------------------------------
    // 字号（按卡片宽度的百分比，需求指定）
    // ------------------------------------------------------------------

    /** 大日期 ≈ 卡片宽 9% */
    val sizeDate: Int get() = (W * 0.090f).toInt()

    /** 标题 / 餐次名 ≈ 4.5% */
    val sizeTitle: Int get() = (W * 0.045f).toInt()

    /** 正文 ≈ 3.4% */
    val sizeBody: Int get() = (W * 0.034f).toInt()

    /** 小字（菜名、热量、克数、花费）≈ 2.8% */
    val sizeSmall: Int get() = (W * 0.028f).toInt()

    /** 需求给的字号下限。任何一档都不得低于它 */
    const val MIN_FONT = 28
}
