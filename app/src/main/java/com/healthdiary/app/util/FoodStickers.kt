package com.healthdiary.app.util

/**
 * 食物名 → 内置贴纸的匹配。**全 App 唯一的贴纸匹配出口**。
 *
 * ## 为什么是「最长匹配」而不是「第一个关键词命中」
 *
 * 需求点名了六种**不能**发生的错误匹配：
 *
 * | 输入 | 不能匹配 | 必须匹配 |
 * |---|---|---|
 * | 牛肉面 | 牛排 | 牛肉面 003 |
 * | 鸡蛋汤 | 水煮鸡蛋 | 紫菜蛋花汤 013 |
 * | 草莓蛋糕 | 草莓 | 草莓奶油蛋糕 014 |
 * | 奶茶 | 牛奶 | 珍珠奶茶 012 |
 * | 鸡胸肉 | 炸鸡腿 | 鸡胸肉 024 |
 * | 清炒虾仁 | 清蒸鱼 | 清炒虾仁 055 |
 *
 * 这六条全都栽在「按词表顺序取第一个命中的词」上。改成**在所有命中的别名里挑最长的那个**
 * 之后，六条自然全部成立 —— 「鸡蛋汤」(3 字) 压过「鸡蛋」(2 字)、「草莓蛋糕」(4 字) 压过
 * 「草莓」(2 字)，而「牛肉面」里根本不含「牛排」，压根不会命中。
 *
 * ## 为什么最多只做子串匹配、绝不模糊
 *
 * 需求原话：「不要把明显不同的食物强行匹配到不相关的具体菜品」。所以这里没有拼音、
 * 没有编辑距离、没有同义词扩展 —— 匹配不上就老老实实走 [resolve] 的大类兜底。
 *
 * ## 调用方须知
 *
 * [resolve] **永不返回 null、永不抛异常**。它是纯函数，不碰数据库、不碰网络
 * （需求：分类映射失败不能影响饮食记录保存 —— 结构上它就不在写入链路上）。
 */
object FoodStickers {

    private val genericAliases = setOf("粥", "稀饭", "面条", "拉面", "饮料")
    private val packageSuffix = Regex("""[（(]?(?:\d+(?:\.\d+)?(?:g|克|ml|毫升)|袋装|桶装|瓶装|罐装|[大中小]杯)[）)]?$""", RegexOption.IGNORE_CASE)
    private val exactAssets = buildMap {
        FoodStickersTable.all.filterNot { it.no == 16 }.forEach { item ->
            (item.aliases + item.name).filterNot { it in genericAliases }.forEach { name ->
                putIfAbsent(normalize(name).replace('（', '(').replace('）', ')'), item.asset)
            }
        }
    }

    fun explicitAsset(foodName: String?): String? {
        val name = normalize(foodName.orEmpty()).replace('（', '(').replace('）', ')').removeSuffix("(均值)")
        return exactAssets[if (name == "米饭(蒸)") "米饭" else name]
            ?: exactAssets[name.replace(packageSuffix, "")]
    }

    data class VisualPart(val asset: String?, val label: String)

    /** 展示策略不再把分类或未知食物伪装成某道具体菜。组合名称先拆分，专图仍优先。 */
    fun visualParts(foodName: String?, category: String? = null): List<VisualPart> {
        val name = normalize(foodName.orEmpty())
        val asset = explicitAsset(name)
        val exact = FoodStickersTable.all.firstOrNull { name == it.name || name in it.aliases }
            ?: asset?.let { path -> FoodStickersTable.all.firstOrNull { it.asset == path } }
        if (exact != null && exact.no != 16) return listOf(VisualPart(exact.asset, exact.name))
        if (name == "酒" || name == "酒类") {
            return listOf("啤酒", "红酒", "白酒").mapNotNull { label ->
                FoodStickersTable.all.firstOrNull { it.name == label }?.let { VisualPart(it.asset, it.name) }
            }.ifEmpty { listOf(VisualPart(null, name)) }
        }
        malatangWithNoodles(name)?.let { return listOf(VisualPart(it.asset, it.name)) }
        val parts = name.split(Regex("[+＋、,，;；/&]|搭配|配上|和|与"))
            .map(String::trim).filter(String::isNotBlank).take(3)
        return parts.ifEmpty { listOf(category?.takeIf(String::isNotBlank) ?: "餐食") }.map { part ->
            val item = match(part)?.takeUnless { it.no == 16 }
            VisualPart(item?.asset, if (item != null) item.name else part)
        }
    }

    fun visualKey(foodName: String?, category: String? = null): String =
        visualParts(foodName, category).joinToString("|") { it.asset ?: "label:${it.label}" }

    /**
     * 别名最短长度。
     *
     * 取 2 是刻意的：单字别名（「虾」「茶」「肉」）会传染 —— 「虾」会命中「虾仁」之外的
     * 一堆名字，「茶」会命中「奶茶」。两字起步的噪音小得多，而漏掉的那点长尾由大类兜底接住。
     */
    private const val MIN_ALIAS_LEN = 2
    private val exactOnlyNames = setOf("淮扬菜", "饮料", "烤肉自助")

    /**
     * ⚠️ **必须在 `generic` 之前初始化**：object 的属性按声明顺序求值，
     * 把 [generic] 写在前面会读到一张还没填好的空表（Kotlin object 里这是静默的 null/空，
     * 不会报错，只会在运行时变成「所有食物都匹配不上」）。
     */
    private val byNo: Map<Int, FoodStickersTable.Item> =
        FoodStickersTable.all.associateBy { it.no }

    /** 兜底的「通用美食贴纸」。见 [resolve] 的说明 */
    val generic: FoodStickersTable.Item = byNo.getValue(16)

    /**
     * 食物的**显示**分类 → 该类的代表贴纸编号。
     *
     * 两张表合一：左边是项目现有的 `FoodCategory`（食物库筛选在用的 11 类，值存在
     * `food.category` 列里），右边是素材自带的 20 个大类。两边可能同时命中，值一致。
     *
     * ⚠️ 这里只影响**画哪张图**，不动数据库里的分类值。分类表本身一个字都没改。
     */
    private val CATEGORY_REP: Map<String, Int> = mapOf(
        // —— 项目现有 FoodCategory ——
        FoodCategory.CANTEEN to 16,   // 食堂外卖 → 中式套餐（它字面就是快餐/外卖）
        "主食" to 1,                   // → 白米饭
        "肉蛋奶" to 6,                 // → 红烧肉（名字里有「鸡蛋」时会先命中 009）
        "蔬菜" to 8,                   // → 清炒西兰花
        "水果" to 10,                  // → 苹果与橙子
        "豆制品" to 51,                // → 家常豆腐（唯一一张豆制品）
        "饮品" to 12,                  // → 珍珠奶茶
        "零食" to 15,                  // → 黄油曲奇
        "坚果" to 39,                  // → 混合坚果
        "调味" to 16,                  // → 通用
        "其他" to 16,                  // → 通用
        // —— 素材自带的大类 ——
        "米饭杂粮" to 1, "粥类" to 2, "面条米粉" to 3, "面点" to 4, "面包烘焙" to 5,
        "肉类菜肴" to 6, "鱼虾海鲜" to 7, "蛋类" to 9, "乳制品" to 11, "汤羹" to 13,
        "甜品" to 14, "综合餐食" to 16, "快餐" to 34, "快餐小吃" to 36, "菌菇" to 54
    )

    /**
     * 按名字匹配。命中返回条目，否则 null。
     *
     * 顺序：
     *   ① **完整菜名 / 别名完全相等**
     *   ② 最长的完整菜名或别名，与末尾的主体类型共同判断
     *   ③ 菜名包含主体类型时保留专图，只有食材命中时使用主体类型
     *
     * 都没有就交给 [resolve] 兜底。
     */
    fun match(foodName: String): FoodStickersTable.Item? {
        val q = normalize(foodName)
        if (q.isEmpty()) return null
        malatangWithNoodles(q)?.let { return it }

        // ① 完全相等。菜名本身也算一条（表里新条目的 aliases 里已经带了名字，
        //    老条目不一定带，所以两条都查）
        for (item in FoodStickersTable.all) {
            if (q == item.name) return item
            for (key in item.aliases) if (q == key) return item
        }

        // 调味粉/原料粉与米粉不是同一类；酱、油、菇也不能按其中的食材词匹配。
        // 专图精确命中在上面完成，未知长尾留给分类兜底。
        if (listOf("奶茶粉", "面粉", "蛋白粉", "纤维粉", "咖喱粉", "五香粉", "孜然粉", "淀粉",
                "玉米面", "沙拉酱", "沙拉汁", "花生油", "花生酱", "鸡腿菇", "汉堡胚")
                .any { q.endsWith(it) }) return null
        if (q.endsWith("粉") && listOf("米粉", "河粉", "酸辣粉", "螺蛳粉", "凉粉", "肠粉")
                .none { q.endsWith(it) }) return null

        // 品牌名中的「汉堡」不是菜品：汉堡王薯条仍是薯条。
        if (q.startsWith("汉堡王") && q.length > 3) return match(q.removePrefix("汉堡王"))

        // Names as well as aliases participate: 苹果（带皮） must still find 苹果.
        var best: FoodStickersTable.Item? = null
        var bestKey = ""
        var bestLen = 0
        for (item in FoodStickersTable.all) {
            // Cuisine/category labels must not swallow a specific dish such as 四川麻辣烫.
            if (item.name in exactOnlyNames) continue
            // A chain name and unqualified product aliases are exact-only.
            if (item.no in 702..720 || item.name == "茉莉妃") continue
            for (key in if (item.no in 505..792) listOf(item.name) else item.aliases + item.name) {
                if (key == "四川麻辣") continue // Shorthand is exact-only; it must not swallow other dishes.
                if (key.length >= MIN_ALIAS_LEN && key.length > bestLen && q.contains(key)) {
                    best = item
                    bestKey = key
                    bestLen = key.length
                }
            }
        }
        // Keep the actual food type. 方便面 outranks 面 and 豆皮鸡肉卷 outranks 鸡肉卷;
        // 鸡腿 in 鸡腿饭 and 鸡蛋 in 鸡蛋面 are only toppings, so they cannot win.
        val body = BODY.firstOrNull { (word, _) -> q.endsWith(word) }
        if (body != null && !(bestKey.length > body.first.length && bestKey.endsWith(body.first))) {
            return byNo[body.second]
        }
        return best
    }

    private fun malatangWithNoodles(name: String): FoodStickersTable.Item? =
        if ((name.contains("麻辣烫") || name.contains("冒菜")) &&
            (name.contains("方便面") || name.contains("泡面"))) {
            FoodStickersTable.all.firstOrNull { it.name == "麻辣烫加方便面" }
        } else null

    /**
     * 中文菜名的主体类型词 → 代表贴纸编号。
     *
     * ## 为什么需要这一级
     *
     * 老规则是「在所有命中的别名里挑最长的」，它解决的是「牛肉面 ≠ 牛排」这一类，
     * 但对**组合餐食**完全失效：`卤鸡腿饭` 里没有「卤鸡腿饭」这个别名，只有「鸡腿」，
     * 于是整道盖饭被画成一根鸡腿；`番茄鸡蛋面` 同理被画成鸡蛋。而中文菜名的构词是
     * **做法 + 食材 + 主体类型**，决定「这是哪一类食物」的是**末尾那个主体词**。
     *
     * ## 必须是「后缀 + 整词」，不能取最后一个字
     *
     * 判定用 `endsWith` 而不是 `contains`，也绝不是「取最后一个汉字」：
     * 「饭团」末尾是「团」不是「饭」，所以它不会被当成米饭；
     * 「绿豆汤」虽然是「汤」结尾，但它在 ① 就精确命中 194，根本轮不到这里；
     * 「鸡蛋羹」同理命中 066。
     *
     * ## 顺序
     *
     * 列表**按词长从长到短**排好（见 [BODY]），这样「盖浇饭」先于「饭」命中，
     * 「鸡肉卷」先于「卷」命中。加新词时也要守住这个顺序。
     */
    private val BODY: List<Pair<String, Int>> = listOf(
        // 组合饭食：盖饭/套餐类，代表用「一盘饭配几样菜」的中式套餐
        "盖浇饭" to 16, "盖饭" to 16, "拌饭" to 16, "炒饭" to 17,
        "套餐" to 16, "便当" to 16, "盒饭" to 16, "快餐" to 16,
        "米饭" to 1, "饭" to 16,
        // 面条米粉
        "肠粉" to 102, "米线" to 3, "米粉" to 3, "河粉" to 3, "拉面" to 3, "面条" to 3, "冷面" to 149, "面" to 3,
        // 粥 / 汤
        "粥" to 2, "排骨汤" to 179, "汤" to 13,
        // 轻食与快餐
        "沙拉" to 25, "三明治" to 44, "汉堡" to 34, "披萨" to 35, "比萨" to 35,
        "寿司" to 57, "火锅" to 56,
        // 卷类
        "鸡肉卷" to 148, "卷饼" to 148, "卷" to 148,
        // 甜品 / 乳制品
        "蛋糕" to 14, "奶昔" to 125, "酸奶" to 52, "面包" to 300
    ).sortedByDescending { it.first.length }

    /** 大类兜底：这个分类该画哪张图。分类认不出返回 null */
    fun representativeOf(category: String?): FoodStickersTable.Item? {
        val c = category?.trim().orEmpty()
        if (c.isEmpty()) return null
        return CATEGORY_REP[c]?.let { byNo[it] }
    }

    /**
     * 完整解析链，**永不返回 null**：
     *   ① 名字精确/别名命中 → 具体食物贴纸
     *   ② 名字没中，但有手工指定的相近食物 → 那张
     *   ③ 名字没中，用所属大类 → 该大类的代表贴纸
     *   ④ 都没有 → [generic]（中式套餐，全库唯一一张"一盘饭配几样菜"的图）
     *
     * 需求第四条说「没有合适的代表贴纸，则使用通用美食贴纸」。
     * **拿来当通用的是 016 中式套餐** —— 别为了凑这一条去造一张新图。
     */
    fun resolve(foodName: String?, category: String? = null): FoodStickersTable.Item =
        match(foodName.orEmpty()) ?: representativeOf(category) ?: generic

    /**
     * 归一化：去掉空白与常见量词前缀。
     *
     * 「一碗牛肉面」不去量词也能靠子串命中，但去掉之后能走「完全相等」那条快路，
     * 而且「一杯珍珠奶茶」这类带量词的记录不会再退化成子串匹配。
     */
    private fun normalize(raw: String): String {
        var s = raw.trim().replace(Regex("\\s+"), "")
        // 前置量词：「一碗」「两份」「3个」…… 只在开头剥一层
        s = s.replace(Regex("^[0-9一二两三四五六七八九十半]*(碗|份|个|杯|瓶|袋|盒|盘|只|块|片|根|条|串|斤|把|碟)"), "")
        return when {
            s.startsWith("KFC", ignoreCase = true) -> "肯德基" + s.drop(3)
            s.startsWith("BurgerKing", ignoreCase = true) -> "汉堡王" + s.drop(10)
            s.startsWith("塔斯汀中国汉堡") && s.length > 7 -> "塔斯汀" + s.removePrefix("塔斯汀中国汉堡")
            else -> s
        }
    }
}
