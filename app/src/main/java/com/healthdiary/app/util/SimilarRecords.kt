package com.healthdiary.app.util

/**
 * 「刚刚是不是记重了」的检测。**开销 / 饮食 / 运动三处共用这一份**，
 * 三个页面只是传进来的分组键不同，判定逻辑一行都不重复。
 *
 * 定位是**提示，不是拦截**：分次进食、先记一笔再补一笔都是完全正常的用法，
 * 所以这里只在列表顶部给一条不打断操作的提示条，绝不自动删除、不弹强制确认框。
 */
object SimilarRecords {

    /** 时间窗口：5 分钟内算「刚刚」 */
    const val WINDOW_MS = 5 * 60 * 1000L

    /**
     * 名称相似度门槛。
     *
     * 用「字集重合率」而不是编辑距离：重合率分母取**较长的那个**字集，
     * 避免「鸡」「饭」这种单字把分数刷满。
     *
     * ⚠️ 0.7 这个值的**实际后果**（曾经这里有句注释拿「宫保鸡丁 / 宫保鸡丁盖饭」
     * 当「同一道菜」的例子，那样写会让人以为它会被判成重复，其实不会）：
     * - 「宫保鸡丁盖饭」vs「宫保鸡丁」= 4/6 ≈ **0.667**，**低于门槛 → 不提示**
     * - 「宫保鸡丁」vs「宫保虾仁」= 2/4 = 0.5，不提示（这条才是想要的）
     *
     * 也就是说「给菜名加主食/配菜」目前落在**漏提示**那一侧。这可以接受——
     * 提示条只提示、不拦截，漏了不影响用户；但它是个**已知的边界**，
     * 不是「显然会被判成同一道菜」。要改就动这个常量，并同步改
     * [SimilarRecordsTest.addingAStapleToTheNameFallsJustBelowTheThreshold]。
     */
    const val NAME_SIMILARITY = 0.7f

    /**
     * 找出一对「同组 + 时间相近 + 名称相似」的记录，返回**先记下的那一条**。
     *
     * 返回先记的那条是因为提示文案是「刚刚已记录过类似内容，点击查看」——
     * 用户要对比的是那条已经存在的、可能要删掉的旧记录。
     *
     * @param records 记录列表，**必须按时间倒序**（最近的在前）
     * @param groupOf 分组键：开销/运动传日期，饮食传「日期+餐次」——同一天但不同餐不算重复
     * @param nameOf  参与比对的名称
     * @param timeOf  添加时间（毫秒）；<= 0 表示没有时间，直接跳过（老数据不参与比对）
     */
    data class DuplicatePair<T>(val newer: T, val older: T)

    fun <T> findRecentDuplicate(
        records: List<T>, groupOf: (T) -> String, nameOf: (T) -> String, timeOf: (T) -> Long,
        windowMs: Long = WINDOW_MS, threshold: Float = NAME_SIMILARITY
    ): T? = findRecentDuplicatePair(records, groupOf, nameOf, timeOf, windowMs, threshold)?.older

    fun <T> findRecentDuplicatePair(
        records: List<T>,
        groupOf: (T) -> String,
        nameOf: (T) -> String,
        timeOf: (T) -> Long,
        windowMs: Long = WINDOW_MS,
        threshold: Float = NAME_SIMILARITY
    ): DuplicatePair<T>? {
        if (records.size < 2) return null
        for (i in records.indices) {
            val a = records[i]
            val ta = timeOf(a)
            if (ta <= 0L) continue
            for (j in i + 1 until records.size) {
                val b = records[j]
                val tb = timeOf(b)
                if (tb <= 0L) continue
                // 列表是倒序的，b 一定不晚于 a；差得太多就可以停止往更早找了
                if (ta - tb > windowMs) break
                if (groupOf(a) != groupOf(b)) continue
                if (similarity(nameOf(a), nameOf(b)) >= threshold) return DuplicatePair(a, b)
            }
        }
        return null
    }

    /** 字集重合率 = 交集 / 较长的那个字集大小 */
    fun similarity(a: String, b: String): Float {
        val ca = normalize(a)
        val cb = normalize(b)
        if (ca.isEmpty() || cb.isEmpty()) return 0f
        val common = ca.count { it in cb }
        return common.toFloat() / maxOf(ca.size, cb.size)
    }

    /**
     * 归一化：只留汉字、字母、数字。
     * 去掉「特辣」「大份」这类描述词和标点、空格，否则「黄焖鸡米饭」和
     * 「黄焖鸡米饭（大份）」的相似度会被无关字符拉低。
     */
    private fun normalize(raw: String): Set<Char> =
        raw.lowercase().filter { it.isLetterOrDigit() }.toSet()
}
