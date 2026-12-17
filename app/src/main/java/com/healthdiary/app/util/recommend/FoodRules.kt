package com.healthdiary.app.util.recommend

/**
 * 推荐引擎的全部规则表：份量、价格、避让标签、可获得途径、「其他要求」解析。
 *
 * 纯数据 + 纯函数，没有状态、没有 IO。改规则只改这个文件。
 *
 * ⚠️ **这里的价格/标签全是启发式估算**，不是营养学或消费统计结论。
 * UI 上一律带「约」，并优先显示区间而不是精确值——「约 10–15 元」比「12 元」诚实。
 */
object FoodRules {

    // -----------------------------------------------------------------------
    // 参考份量
    // -----------------------------------------------------------------------

    /**
     * 各类食物的参考份量（g）。
     *
     * ⚠️ 这个方法**从 `WeightLossPlanViewModel` 搬过来的**（原来是那里的 private `sampleGrams`），
     * 不是复制——两份份量表迟早漂移，而且不会有任何编译错误提醒。
     * 搬的时候补了「食堂外卖」一档：旧表没有这个分类，会落到 `else → 120g`，
     * 对食堂一份菜明显偏小。
     */
    fun sampleGrams(category: String): Int = when (category) {
        "主食" -> 150
        "肉蛋奶" -> 120
        "蔬菜" -> 180
        "水果" -> 150
        "食堂外卖" -> 200
        else -> 120
    }

    // -----------------------------------------------------------------------
    // 价格
    // -----------------------------------------------------------------------

    /**
     * 关键词 → 单份价位（元），**按顺序匹配，先命中者胜**。
     *
     * ⚠️ 这张表**独立于** `WeightLossPlanViewModel` 里的 `FOOD_KEYWORDS`：
     * 那张是「关键词 → 食物分类」，这张是「关键词 → 价位」，是两件事。
     * 合并会让两张表都越长越怪。
     *
     * 顺序：贵的/具体的排前面，便宜/泛化的排后面——否则「三文鱼」会先命中「鱼」。
     */
    private val PRICE_KEYWORDS: List<Pair<List<String>, Float>> = listOf(
        listOf("蛋白粉", "代餐", "能量棒", "轻食", "沙拉") to 30f,
        listOf("牛油果", "藜麦", "奇亚籽", "羽衣甘蓝", "希腊酸奶", "进口") to 25f,
        listOf("车厘子", "蓝莓", "树莓", "榴莲", "山竹", "牛油果") to 30f,
        listOf("三文鱼", "金枪鱼", "鳕鱼", "龙利鱼", "虾", "蟹", "贝", "生蚝", "扇贝", "鱿鱼", "章鱼") to 35f,
        listOf("牛排", "西冷", "菲力", "牛腩", "肥牛", "牛里脊", "羊排", "鸭胸", "牛肉", "羊肉") to 28f,
        listOf("鸡胸", "鸡腿", "鸡肉", "猪肉", "里脊", "排骨") to 12f,
        listOf("鲫鱼", "草鱼", "鲈鱼", "巴沙鱼", "带鱼", "鱼") to 15f,
        listOf("苹果", "香蕉", "橘", "橙", "梨", "桃", "西瓜", "葡萄", "柚") to 6f,
        listOf("青菜", "白菜", "菠菜", "生菜", "黄瓜", "番茄", "西红柿", "土豆", "萝卜",
            "冬瓜", "南瓜", "茄子", "芹菜", "豆芽", "西兰花") to 4f,
        listOf("鸡蛋", "水煮蛋", "豆腐", "豆浆", "豆干") to 3f,
        listOf("米饭", "白饭", "粥", "馒头", "面条", "花卷", "包子") to 2f
    )

    /** 分类兜底价位（元）——关键词一条都没命中时用 */
    private fun categoryPrice(category: String): Float = when (category) {
        "主食" -> 3f
        "肉蛋奶" -> 12f
        "蔬菜" -> 5f
        "水果" -> 7f
        "豆制品" -> 5f
        "饮品" -> 6f
        "零食" -> 8f
        "坚果" -> 15f
        "调味" -> 5f
        "食堂外卖" -> 15f
        else -> 10f
    }

    /**
     * 品牌连锁的价位分档。**必须分档，不能一律一个价**：
     * 一份麦当劳套餐和一份沙县拌面差了三四倍，混成一个数之后，
     * 「每天 15–25 元」的用户要么看到一堆买不起的，要么反过来被砍得只剩白米饭。
     */
    private val BRAND_PRICEY = listOf(
        "星巴克", "麦当劳", "肯德基", "必胜客", "汉堡王", "喜茶", "奈雪", "海底捞",
        "赛百味", "吉野家", "肯打鸡", "德克士"
    )
    private val BRAND_CHEAP = listOf(
        "沙县", "兰州", "黄焖鸡", "麻辣烫", "螺蛳粉", "华莱士", "蜜雪", "正新",
        "塔斯汀", "老乡鸡", "乡村基", "真功夫", "永和", "米线", "拌面", "盖饭",
        "面馆", "快餐", "小吃"
    )

    private fun brandPrice(name: String, brand: String): Float? {
        val hay = "$brand $name"
        return when {
            BRAND_PRICEY.any { hay.contains(it) } -> 30f
            BRAND_CHEAP.any { hay.contains(it) } -> 12f
            brand.isNotBlank() -> 18f
            else -> null
        }
    }

    /**
     * 一份的估价（元）。null = 估不出（调用方按 UNKNOWN 处理：不参与预算硬过滤，只扣分）。
     *
     * 判定顺序：**品牌档 → 关键词表 → 分类兜底**。
     * 品牌排最前是有意的：品牌单品的价位由品牌决定，不由菜名里的食材决定——
     * 「星巴克鸡肉卷」不该按「鸡肉」算成 12 元。
     */
    fun estimatePrice(
        name: String,
        category: String,
        brand: String,
        source: FoodSourceKind
    ): Float? {
        brandPrice(name, brand)?.let { return it }
        PRICE_KEYWORDS.forEach { (keys, price) ->
            if (keys.any { name.contains(it) }) {
                // SEED 的「食堂外卖」是家常菜（番茄炒蛋、炒时蔬），比品牌套餐便宜
                return if (source == FoodSourceKind.SEED && category == "食堂外卖") {
                    minOf(price, 12f)
                } else price
            }
        }
        return categoryPrice(category)
    }

    // -----------------------------------------------------------------------
    // 标签与复杂度
    // -----------------------------------------------------------------------

    /** 需要烤箱 / 烘烤的做法 */
    private val OVEN_KEYS = listOf("烤", "焗", "烘焙", "披萨", "派", "塔", "蛋挞")

    /** 需要特殊厨具 */
    private val TOOL_KEYS = mapOf(
        FoodTag.AIR_FRYER to listOf("空气炸锅"),
        FoodTag.STEAMER to listOf("蒸箱", "蒸锅"),
        FoodTag.BLENDER to listOf("破壁机", "榨汁", "奶昔", "冰沙")
    )

    /** 家常开火做法（COOK） */
    private val COOK_KEYS = listOf(
        "炒", "炖", "烧", "焖", "煨", "煎", "煮", "卤", "酱", "蒸", "拌", "烩", "煲", "汤", "羹"
    )

    /** 多步骤 / 费时（MULTI_STEP） */
    private val MULTI_STEP_KEYS = listOf(
        "红烧", "慢炖", "干煸", "油炸", "炸", "糖醋", "拔丝", "水煮", "回锅", "舒芙蕾",
        "慕斯", "提拉米苏", "千层", "戚风", "拉丝", "火锅", "麻辣香锅", "麻辣烫"
    )

    /** 贵 */
    private val PREMIUM_KEYS = listOf(
        "三文鱼", "金枪鱼", "鳕鱼", "龙利鱼", "牛排", "西冷", "菲力", "牛腩", "肥牛",
        "牛里脊", "羊排", "鸭胸", "牛肉", "羊肉", "虾", "蟹", "贝", "生蚝", "扇贝",
        "鱿鱼", "章鱼", "牛油果", "藜麦", "奇亚籽", "羽衣甘蓝", "希腊酸奶", "进口",
        "车厘子", "蓝莓", "树莓", "榴莲", "山竹", "蛋白粉", "代餐", "能量棒"
    )

    /** 不容易买到 */
    private val SPECIALTY_KEYS = listOf(
        "三文鱼", "金枪鱼", "鳕鱼", "龙利鱼", "生蚝", "扇贝", "鱿鱼", "章鱼",
        "羽衣甘蓝", "藜麦", "奇亚籽", "希腊酸奶", "蛋白粉", "代餐"
    )

    /** 进口 / 洋气 */
    private val IMPORTED_KEYS = listOf(
        "进口", "牛油果", "藜麦", "奇亚籽", "羽衣甘蓝", "希腊酸奶", "车厘子", "蓝莓", "树莓"
    )

    /**
     * 生鲜易坏——**只给高价值生鲜与品牌现做品打**。
     *
     * ⚠️ 这是整张表里最容易写错的一条：按 `PERISHABLE` 一刀切的话，
     * 绿叶菜、鸡蛋、牛奶全会被「不方便长期购买」排掉，
     * 而用户的合理意图是「别给我推要专门跑一趟的东西」。
     * 所以这里**刻意不包含**普通蔬菜/鸡蛋/牛奶。
     */
    private val PERISHABLE_KEYS = listOf(
        "三文鱼", "金枪鱼", "鳕鱼", "鲜虾", "生蚝", "现做", "现烤", "轻食", "沙拉", "刺身"
    )

    /** 高油高糖（软打分里扣分，不参与硬过滤） */
    private val JUNK_KEYS = listOf(
        "薯片", "炸", "油条", "蛋糕", "巧克力", "冰淇淋", "雪糕", "奶茶", "可乐",
        "糖", "拔丝", "奶油", "肥肉", "五花", "培根", "火腿肠"
    )

    /**
     * 关键词 → 标签集合。多张表求并集，不互斥。
     *
     * @param brand 品牌名非空时补 [FoodTag.BRAND]（营养库里 brands/combos 两个文件带来的）
     */
    fun tagsOf(name: String, category: String, brand: String): Set<FoodTag> {
        val out = mutableSetOf<FoodTag>()
        fun hit(keys: List<String>) = keys.any { name.contains(it) }

        if (PREMIUM_KEYS.any { name.contains(it) }) out += FoodTag.PREMIUM
        if (hit(SPECIALTY_KEYS)) out += FoodTag.SPECIALTY
        if (hit(IMPORTED_KEYS)) out += FoodTag.IMPORTED
        if (hit(OVEN_KEYS)) out += FoodTag.OVEN
        if (hit(COOK_KEYS)) out += FoodTag.COOK
        if (hit(MULTI_STEP_KEYS)) out += FoodTag.MULTI_STEP
        if (hit(PERISHABLE_KEYS)) out += FoodTag.PERISHABLE
        if (hit(JUNK_KEYS)) out += FoodTag.HIGH_FAT_SUGAR
        TOOL_KEYS.forEach { (tag, keys) -> if (hit(keys)) out += tag }

        if (brand.isNotBlank()) out += FoodTag.BRAND
        // 品牌/套餐类一律算成品，不吃「自己做」那条路
        if (category == "食堂外卖") out += FoodTag.BRAND
        if (category == "零食") out += FoodTag.HIGH_FAT_SUGAR
        return out
    }

    /** 烹饪复杂度：OVEN > MULTI_STEP > COOK > SIMPLE > RAW（取最高的那一档） */
    fun complexityOf(name: String, tags: Set<FoodTag>): CookComplexity = when {
        FoodTag.OVEN in tags -> CookComplexity.OVEN
        FoodTag.COOK in tags || FoodTag.MULTI_STEP in tags -> CookComplexity.COOK
        // 生食/即食/凉拌这类不需要开火
        RAW_KEYS.any { name.contains(it) } -> CookComplexity.RAW
        else -> CookComplexity.SIMPLE
    }

    private val RAW_KEYS = listOf(
        "生菜", "黄瓜", "番茄", "西红柿", "水果", "苹果", "香蕉", "橘", "橙", "梨",
        "桃", "西瓜", "葡萄", "柚", "牛奶", "酸奶", "即食", "开袋", "生食", "刺身"
    )

    // -----------------------------------------------------------------------
    // 可获取途径（H1 的依据）
    // -----------------------------------------------------------------------

    /**
     * 「朴素家常食材」：全国的食堂、外卖、家里都能搞到的东西。
     * 只有这一小撮食材能同时进「食堂/外卖」这两条途径——
     * 否则「只勾食堂」的用户会收到一堆要他下厨的生鲜。
     */
    private val PANTRY_KEYS = listOf(
        "米饭", "白饭", "粥", "馒头", "花卷", "面条", "包子", "饺子", "饼", "粉",
        "鸡蛋", "水煮蛋", "鸡胸", "鸡腿", "鸡肉", "猪肉", "瘦肉", "里脊", "排骨",
        "青菜", "白菜", "菠菜", "生菜", "黄瓜", "番茄", "西红柿", "土豆", "萝卜",
        "冬瓜", "南瓜", "茄子", "芹菜", "豆芽", "西兰花", "豆腐", "豆浆", "豆干",
        "苹果", "香蕉", "橘", "橙", "梨", "西瓜", "玉米", "香菇", "蘑菇"
    )

    /**
     * 一个候选能在哪些地方获得。
     *
     * ⚠️ **这一条是「推荐能不能落地」的关键，也是最容易写错的一条**。
     * 需求里的反例要求：只勾「食堂 + 外卖」时也能推荐米饭/鸡蛋/鸡肉/猪肉/青菜，
     * 而这五样在食物库里都是**食材分类**（不是「食堂外卖」分类）。
     * 所以判定必须按「这个东西在现实中能从哪来」，**不能按数据库里的分类硬卡**——
     * 按分类卡的话那个反例根本无法实现。
     *
     * 反向的错误同样致命：途径给太宽（比如给生鲜食材也开「食堂」），
     * 只勾食堂的用户就会收到一堆要他下厨的东西。
     */
    fun channelsOf(
        name: String,
        category: String,
        brand: String,
        source: FoodSourceKind
    ): Set<String> {
        // 用户自己存的东西（手输的自定义食物 / 食物本 / 常吃）不替他假设——
        // 他既然存了，就说明他知道自己怎么搞到它。限制反而是僭越。
        if (source == FoodSourceKind.CUSTOM ||
            source == FoodSourceKind.FOOD_BOOK ||
            source == FoodSourceKind.FAVORITE
        ) return DiningMethod.all.toSet()

        // 成菜 / 品牌单品 / 外卖套餐：能点、能买，但没人靠自己「做」这个
        val isReadyMade = category == "食堂外卖" || brand.isNotBlank() ||
            name.contains("套餐") || name.contains("外卖")
        if (isReadyMade) {
            return setOf(DiningMethod.CANTEEN, DiningMethod.TAKEOUT, DiningMethod.OUTSIDE)
        }

        val pantry = PANTRY_KEYS.any { name.contains(it) }
        return if (pantry) {
            // 家常食材：食堂有、家里能做，外卖也点得到（一份米饭/炒青菜）
            setOf(DiningMethod.CANTEEN, DiningMethod.SELF, DiningMethod.TAKEOUT, DiningMethod.OUTSIDE)
        } else {
            // 其余食材默认只能自己做——想放宽得靠单品自己带的信息（品牌/成菜），
            // 而不是靠我们猜「这个食堂大概有」
            setOf(DiningMethod.SELF)
        }
    }

    // -----------------------------------------------------------------------
    // 「＋ 添加其他要求」的自由文本解析
    // -----------------------------------------------------------------------

    private val NEGATION_KEYS = listOf("不要", "不吃", "不喜欢", "不想", "别", "尽量不", "少", "不推荐", "避免")

    /**
     * 抽实体时要剥掉的虚词。
     *
     * ⚠️ **「菜 / 肉 / 蛋 / 鱼」这类字绝不能放进来**：它们是食物名的一部分，
     * 「不要香菜」会被削成「香」、「不要菠菜」变成「菠」，然后匹配不上任何食物名，
     * 用户写了半天等于没写，而且不会有任何报错。
     * 泛称改由 [GENERIC_EDGE_WORDS] 只在**首尾**剥。
     */
    private val PARTICLE_WORDS = listOf(
        "推荐", "给我", "安排", "然后", "其次", "尽量", "吃", "喝", "想", "多",
        "的", "了", "和", "跟", "还", "但", "是", "要", "太"
    )

    /** 只在首尾剥的泛称：「推荐的食物」会被剥空，而「香菜」不受影响 */
    private val GENERIC_EDGE_WORDS = listOf("食物", "食材", "东西", "菜品", "菜名")

    /** 出现这些词说明剥完之后剩下的不是食物名，而是结构性描述 —— 直接丢弃 */
    private val STRUCTURAL_WORDS = listOf(
        "需要", "自己", "做饭", "下厨", "厨房", "连续", "一样", "重复", "长期", "方便",
        "购买", "买到", "买", "复杂", "烹饪", "厨具", "特殊", "每天", "每天吃", "两天"
    )

    /**
     * 从「＋ 添加其他要求」的自由文本里抽出「不喜欢的食物」词表。
     *
     * ⚠️ **顺序是错的就会出错**：必须**先按标点切片 → 再对每片判有没有否定词 → 最后才抽实体**。
     * 反过来的话，「可以吃牛肉，但不要羊肉」会把牛肉也加进黑名单。
     *
     * 这是**关键词级解析，不是 NLP**：「不要连续两天吃一样的东西」能被 [wantsNoRepeat] 消化，
     * 「我想吃点热乎的」不能——那种只能原样喂给 AI，AI 也可能忽略。
     */
    fun parseDislikes(text: String): List<String> {
        if (text.isBlank()) return emptyList()
        val out = mutableListOf<String>()
        text.split('，', ',', '。', '；', ';', '、', '\n', ' ')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .forEach { fragment ->
                // 这一步必须在抽实体之前：整片没有否定词就不是在说「不要什么」
                if (NEGATION_KEYS.none { fragment.contains(it) }) return@forEach

                var s = fragment
                (NEGATION_KEYS + PARTICLE_WORDS).forEach { s = s.replace(it, "") }
                s = s.trim()
                // 泛称只在首尾剥。放中间剥的话「香菜」「菠菜」这类名字会被削掉尾巴
                GENERIC_EDGE_WORDS.forEach { g ->
                    if (s.startsWith(g)) s = s.removePrefix(g)
                    if (s.endsWith(g)) s = s.removeSuffix(g)
                }
                s = s.trim()

                if (s.isEmpty() || s.length > 5) return@forEach
                if (STRUCTURAL_WORDS.any { s.contains(it) }) return@forEach
                if (s !in out) out += s
            }
        return out
    }

    /** 「不做饭 / 不会做饭 / 没有厨房」→ 强制只走外食，硬过滤掉要开火的候选 */
    fun wantsNoCooking(text: String): Boolean {
        if (text.isBlank()) return false
        val keys = listOf("不做饭", "不会做饭", "没有厨房", "不用做饭", "不能做饭", "吃食堂", "不做菜")
        return keys.any { text.contains(it) }
    }

    /** 「不要连续两天 / 不重样 / 吃腻了」→ 强化去重权重 */
    fun wantsNoRepeat(text: String): Boolean {
        if (text.isBlank()) return false
        val keys = listOf("不要连续", "不重样", "吃腻", "换着", "别重复", "不要天天")
        return keys.any { text.contains(it) }
    }

    // -----------------------------------------------------------------------
    // 旧偏好迁移
    // -----------------------------------------------------------------------

    /**
     * 旧「爱吃的食物分类」→ 新「容易获得的食物」标签。
     *
     * ⚠️ **「饮品/零食/坚果/调味/其他」刻意不在表里**，等于丢弃。
     * 旧语义是「多给我推这类」，新语义是「我能买到什么」——
     * 硬映射的话，老用户勾过的「零食」会让引擎给减脂计划推薯片。
     * 这是**刻意取舍**，代价是偏好少一块，所以设置页必须给一次
     * 「已按你原来的偏好预填」的提示，否则用户会以为数据丢了。
     */
    val LEGACY_CATEGORY_EXPANSION: Map<String, List<String>> = mapOf(
        "食堂外卖" to listOf("米饭", "鸡肉", "猪肉", "鸡蛋", "青菜", "豆腐"),
        "主食" to listOf("米饭", "面条", "玉米", "土豆"),
        "肉蛋奶" to listOf("鸡蛋", "鸡肉", "猪肉", "牛肉", "鱼"),
        "蔬菜" to listOf("青菜", "西红柿", "土豆", "菌菇"),
        "水果" to listOf("水果"),
        "豆制品" to listOf("豆腐")
    )

    /** 旧「食堂外卖」分类额外推出的就餐方式——勾了食堂外卖的人，大概率就在食堂/点外卖 */
    val LEGACY_CANTEEN_DINING: List<String> = listOf(DiningMethod.CANTEEN, DiningMethod.TAKEOUT)

    // -----------------------------------------------------------------------
    // 名称 → 分类
    // -----------------------------------------------------------------------

    /**
     * 关键词 → 食物分类。
     *
     * ⚠️ **只给旧数据与用户手输兜底**：正常路径（从食物库/营养库抽的候选）带的是真实分类，
     * 走不到这里。这个方法**从 `WeightLossPlanViewModel` 搬过来的**（原来是那里的 private
     * `inferCategory`），搬的理由同 [sampleGrams]：两份表迟早漂移，且不会有编译错误提醒。
     */
    private val FOOD_KEYWORDS: List<Pair<String, List<String>>> = listOf(
        "肉蛋奶" to listOf("鸡", "牛", "猪", "羊", "鱼", "虾", "蛋", "奶", "肉", "肠", "排"),
        "豆制品" to listOf("豆腐", "豆干", "腐竹", "豆浆", "黄豆"),
        "主食" to listOf("饭", "面", "粥", "馒头", "包", "粉", "麦", "薯", "玉米", "饺", "饼"),
        "蔬菜" to listOf("菜", "瓜", "茄", "椒", "菇", "笋", "萝卜", "葱", "蒜", "菠", "芹", "兰"),
        "水果" to listOf("果", "莓", "橙", "蕉", "梨", "桃", "葡萄", "柚"),
        "饮品" to listOf("水", "茶", "咖啡", "汁", "可乐", "奶昔"),
        "坚果" to listOf("仁", "核桃", "腰果", "榛"),
        "零食" to listOf("薯片", "巧克", "糖", "蛋糕", "冰淇淋")
    )

    fun inferCategory(name: String): String =
        FOOD_KEYWORDS.firstOrNull { (_, keys) -> keys.any { name.contains(it) } }?.first ?: "其他"

    // -----------------------------------------------------------------------
    // 运动
    // -----------------------------------------------------------------------

    /**
     * 自定义运动的 MET 估算。
     *
     * ⚠️ **刻意不让用户填 MET**：那是给用户出选择题，与「只问条件、不问喜好」的产品方向相悖。
     * 猜不到就给 5.0（中强度）——比让用户对着一堆数字发呆强。
     */
    fun metOfExercise(name: String): Float = when {
        name.contains("走") || name.contains("散步") -> 3.5f
        name.contains("跑") -> 8.5f
        name.contains("骑") || name.contains("单车") || name.contains("动感") -> 7.5f
        name.contains("游") -> 8.0f
        name.contains("跳") -> 11.0f
        name.contains("爬") || name.contains("登") -> 7.5f
        name.contains("力量") || name.contains("器械") || name.contains("深蹲") ||
            name.contains("卧推") || name.contains("抗阻") -> 6.0f
        name.contains("瑜伽") || name.contains("拉伸") || name.contains("冥想") -> 3.0f
        name.contains("球") -> 5.5f
        name.contains("操") || name.contains("舞") -> 6.0f
        else -> 5.0f
    }
}
