package com.healthdiary.app.data.nutrition

import com.healthdiary.app.util.FoodStickersTable

/** Report-only grouping. No ingredient substring matches or changes to stored names. */
internal object ReportFoodNames {
    private val amount = """(?:\d+(?:\.\d+)?|[一二两三四五六七八九十半]+)(?:公斤|千克|毫升|克|斤|个|碗|杯|瓶|袋|包|盒|桶|份|只|根|块|片|盘|条|kg|ml|g|l)"""
    private val portion = Regex("^(?:约?$amount|超?[大中小]份)|(?:约?$amount|超?[大中小][份杯碗]|袋装|桶装|瓶装|杯装|罐装|少冰|去冰|常温|正常冰|均值)$")
    private val separators = Regex("""[\s（）()\[\]【】·_-]+""")
    private val marketing = Regex("^(?:招牌|经典款|人气推荐|手工现做|外卖专享|店长推荐)")
    private val kfc = Regex("^kfc")
    private val aliases = buildMap<String, String> {
        // Generic sticker fallbacks often cover different dishes. Only use product-level names.
        for (item in FoodStickersTable.all) {
            if (item.no < 505 || item.no in 702..720) continue
            val canonical = basic(item.name)
            for (alias in item.aliases) {
                val key = basic(alias)
                if (key.length >= 3 && key !in setOf("康师傅泡面", "康师傅方便面"))
                    putIfAbsent(key, canonical)
            }
        }
        for (group in listOf(
            listOf("水煮蛋", "水煮鸡蛋", "白煮蛋", "白煮鸡蛋", "煮鸡蛋"),
            listOf("米饭", "白米饭", "白饭", "大米饭", "米饭蒸"),
            listOf("方便面", "泡面", "速食面"),
            listOf("番茄炒蛋", "番茄炒鸡蛋", "鸡蛋炒番茄"),
            listOf("牛奶", "纯牛奶", "纯牛乳"),
            listOf("鸡胸肉", "鸡胸脯肉", "鸡脯肉"),
            listOf("三养原味火鸡面", "三养火鸡面", "三养火鸡拌面", "原味火鸡面"),
            listOf("临榆黄金炸鸡腿", "临榆炸鸡腿", "临榆大鸡腿", "临榆炸大鸡腿"),
            listOf("鸡蛋炒饭", "蛋炒饭", "炒饭加蛋"),
            listOf("青椒肉丝", "青椒炒肉丝", "肉丝炒青椒")
        )) for (name in group) put(basic(name), basic(group.first()))
    }

    private fun basic(raw: String): String {
        var s = java.text.Normalizer.normalize(raw, java.text.Normalizer.Form.NFKC)
            .lowercase().replace(separators, "").replace(marketing, "")
        while (true) {
            val shorter = s.replace(portion, "")
            if (shorter.isEmpty() || shorter == s) break
            s = shorter
        }
        return NutritionNormalizer.normalize(s)
            .replaceFirst(kfc, "肯德基")
            .replace("西红柿", "番茄").replace("临渝炸鸡腿", "临榆炸鸡腿")
            .replace("火鸡拌面", "火鸡面")
            .replace("牛肉泡面", "牛肉方便面")
    }

    fun key(raw: String): String = basic(raw).let { aliases[it] ?: it }

    fun counts(names: List<String>): Map<String, Int> = names.groupBy(::key)
        .filterKeys { it.isNotBlank() }.values.associate { it.first().trim() to it.size }
}
