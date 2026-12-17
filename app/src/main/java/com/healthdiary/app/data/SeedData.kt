package com.healthdiary.app.data

import com.healthdiary.app.data.entity.ExerciseTemplateEntity
import com.healthdiary.app.data.entity.FoodEntity
import com.healthdiary.app.data.entity.RecipeEntity
import com.healthdiary.app.util.FoodCategory

/** 本地种子数据与旧版预设兼容信息 */
object SeedData {

    private fun f(
        name: String,
        category: String,
        kcal: Float,
        protein: Float,
        carb: Float,
        fat: Float
    ) = FoodEntity(
        name = name, category = category,
        kcalPer100g = kcal, proteinPer100g = protein,
        carbPer100g = carb, fatPer100g = fat
    )

    // 营养值均为每 100 克可食部分估算值
    val foods: List<FoodEntity> = listOf(
        // ---- 主食 ----
        f("米饭（蒸）", "主食", 116f, 2.6f, 25.9f, 0.3f),
        f("白粥", "主食", 46f, 1.1f, 9.9f, 0.3f),
        f("小米粥", "主食", 46f, 1.4f, 8.4f, 0.7f),
        f("馒头", "主食", 223f, 7.0f, 47.0f, 1.1f),
        f("花卷", "主食", 211f, 6.4f, 45.6f, 1.0f),
        f("面条（煮）", "主食", 110f, 3.9f, 22.8f, 0.4f),
        f("意大利面（煮）", "主食", 131f, 5.0f, 25.0f, 1.1f),
        f("全麦面包", "主食", 246f, 10.0f, 41.0f, 4.2f),
        f("白面包", "主食", 265f, 8.5f, 49.0f, 3.2f),
        f("燕麦片", "主食", 367f, 15.0f, 61.0f, 6.7f),
        f("玉米（鲜）", "主食", 112f, 4.0f, 22.8f, 1.2f),
        f("红薯", "主食", 99f, 1.1f, 23.1f, 0.2f),
        f("紫薯", "主食", 106f, 1.3f, 25.0f, 0.2f),
        f("土豆", "主食", 77f, 2.0f, 17.2f, 0.2f),
        f("糙米饭", "主食", 112f, 2.6f, 23.5f, 0.9f),
        f("荞麦面", "主食", 340f, 9.3f, 66.5f, 2.3f),
        f("烧饼", "主食", 326f, 8.0f, 55.0f, 8.0f),
        f("油条", "主食", 388f, 6.9f, 51.0f, 17.6f),
        f("粽子", "主食", 195f, 5.0f, 33.0f, 5.0f),
        f("饺子（猪肉）", "主食", 240f, 9.0f, 30.0f, 10.0f),
        f("蛋炒饭", "主食", 190f, 6.0f, 25.0f, 7.0f),

        // ---- 肉蛋奶 ----
        f("鸡胸肉", "肉蛋奶", 133f, 19.4f, 2.5f, 5.0f),
        f("鸡腿肉", "肉蛋奶", 181f, 16.0f, 0f, 13.0f),
        f("鸡蛋", "肉蛋奶", 144f, 13.3f, 2.8f, 8.8f),
        f("蛋清", "肉蛋奶", 60f, 11.6f, 3.1f, 0.1f),
        f("瘦猪肉", "肉蛋奶", 143f, 20.3f, 1.5f, 6.2f),
        f("五花肉", "肉蛋奶", 508f, 7.7f, 0f, 53.0f),
        f("瘦牛肉", "肉蛋奶", 106f, 20.2f, 1.2f, 2.3f),
        f("羊肉", "肉蛋奶", 203f, 19.0f, 0f, 14.1f),
        f("三文鱼", "肉蛋奶", 139f, 17.2f, 0f, 7.8f),
        f("鲫鱼", "肉蛋奶", 108f, 17.1f, 3.8f, 2.7f),
        f("虾仁", "肉蛋奶", 48f, 10.4f, 0.7f, 0.7f),
        f("蟹", "肉蛋奶", 103f, 17.5f, 2.3f, 2.6f),
        f("猪肝", "肉蛋奶", 129f, 19.3f, 5.0f, 3.5f),
        f("火腿肠", "肉蛋奶", 212f, 12.0f, 8.0f, 15.0f),
        f("培根", "肉蛋奶", 181f, 13.0f, 2.0f, 13.0f),
        f("牛奶（全脂）", "肉蛋奶", 65f, 3.3f, 4.9f, 3.6f),
        f("牛奶（脱脂）", "肉蛋奶", 34f, 3.4f, 5.0f, 0.1f),
        f("酸奶（原味）", "肉蛋奶", 72f, 2.5f, 9.3f, 2.7f),
        f("奶酪", "肉蛋奶", 328f, 25.7f, 3.5f, 23.5f),
        f("鸭蛋", "肉蛋奶", 180f, 12.6f, 3.1f, 13.0f),

        // ---- 蔬菜 ----
        f("西兰花", "蔬菜", 36f, 4.1f, 4.3f, 0.6f),
        f("菠菜", "蔬菜", 28f, 2.6f, 4.5f, 0.3f),
        f("生菜", "蔬菜", 15f, 1.4f, 2.1f, 0.4f),
        f("黄瓜", "蔬菜", 16f, 0.8f, 2.9f, 0.2f),
        f("番茄", "蔬菜", 20f, 0.9f, 4.0f, 0.2f),
        f("胡萝卜", "蔬菜", 39f, 1.0f, 8.8f, 0.2f),
        f("大白菜", "蔬菜", 18f, 1.5f, 3.2f, 0.1f),
        f("空心菜", "蔬菜", 20f, 2.2f, 3.6f, 0.3f),
        f("芹菜", "蔬菜", 22f, 1.2f, 4.5f, 0.2f),
        f("茄子", "蔬菜", 23f, 1.1f, 4.9f, 0.2f),
        f("冬瓜", "蔬菜", 12f, 0.4f, 2.6f, 0.2f),
        f("南瓜", "蔬菜", 23f, 0.7f, 5.3f, 0.1f),
        f("蘑菇", "蔬菜", 24f, 2.7f, 4.1f, 0.1f),
        f("香菇（鲜）", "蔬菜", 26f, 2.2f, 5.2f, 0.3f),
        f("豆角", "蔬菜", 30f, 2.5f, 5.7f, 0.2f),
        f("洋葱", "蔬菜", 40f, 1.1f, 9.0f, 0.2f),
        f("青椒", "蔬菜", 22f, 1.0f, 5.4f, 0.2f),
        f("韭菜", "蔬菜", 26f, 2.4f, 4.6f, 0.4f),
        f("金针菇", "蔬菜", 32f, 2.4f, 6.0f, 0.4f),
        f("豆芽", "蔬菜", 18f, 2.1f, 2.9f, 0.1f),

        // ---- 水果 ----
        f("苹果", "水果", 53f, 0.2f, 13.7f, 0.2f),
        f("香蕉", "水果", 93f, 1.4f, 22.0f, 0.2f),
        f("橙子", "水果", 48f, 0.8f, 11.1f, 0.2f),
        f("梨", "水果", 51f, 0.3f, 13.1f, 0.1f),
        f("葡萄", "水果", 44f, 0.3f, 10.3f, 0.2f),
        f("西瓜", "水果", 26f, 0.6f, 6.8f, 0.1f),
        f("草莓", "水果", 32f, 1.0f, 7.1f, 0.2f),
        f("蓝莓", "水果", 57f, 0.7f, 14.5f, 0.3f),
        f("猕猴桃", "水果", 61f, 0.8f, 14.5f, 0.6f),
        f("火龙果", "水果", 55f, 1.1f, 13.3f, 0.2f),
        f("芒果", "水果", 35f, 0.6f, 8.3f, 0.2f),
        f("桃子", "水果", 42f, 0.6f, 10.1f, 0.1f),
        f("荔枝", "水果", 71f, 0.9f, 16.6f, 0.2f),
        f("柚子", "水果", 42f, 0.8f, 9.5f, 0.3f),

        // ---- 豆制品 ----
        f("豆腐", "豆制品", 82f, 8.1f, 4.2f, 3.7f),
        f("豆腐干", "豆制品", 140f, 16.2f, 11.5f, 3.6f),
        f("豆浆", "豆制品", 31f, 3.0f, 1.2f, 1.6f),
        f("腐竹", "豆制品", 461f, 44.6f, 22.3f, 21.7f),
        f("豆腐皮", "豆制品", 409f, 44.6f, 18.8f, 17.4f),
        f("黄豆", "豆制品", 390f, 35.0f, 34.2f, 16.0f),

        // ---- 饮品 ----
        f("可乐", "饮品", 43f, 0f, 10.8f, 0f),
        f("无糖可乐", "饮品", 0f, 0f, 0f, 0f),
        f("奶茶（含糖）", "饮品", 65f, 1.0f, 12.0f, 1.5f),
        f("黑咖啡（无糖）", "饮品", 2f, 0.1f, 0f, 0f),
        f("橙汁", "饮品", 45f, 0.7f, 10.4f, 0.2f),
        f("绿茶（无糖）", "饮品", 0f, 0f, 0f, 0f),
        f("啤酒", "饮品", 32f, 0.4f, 3.6f, 0f),
        f("红酒", "饮品", 83f, 0.1f, 2.5f, 0.1f),

        // ---- 零食 ----
        f("薯片", "零食", 548f, 5.5f, 52.0f, 37.6f),
        f("巧克力", "零食", 586f, 4.3f, 53.4f, 40.1f),
        f("饼干", "零食", 435f, 9.0f, 71.7f, 12.7f),
        f("蛋糕", "零食", 347f, 6.0f, 54.0f, 13.0f),
        f("冰淇淋", "零食", 127f, 2.4f, 17.3f, 5.3f),
        f("辣条", "零食", 420f, 10.0f, 50.0f, 20.0f),

        // ---- 坚果 ----
        f("葵花籽", "坚果", 606f, 22.6f, 13.0f, 52.8f),
        f("核桃", "坚果", 646f, 14.9f, 19.1f, 58.8f),
        f("花生米", "坚果", 574f, 24.1f, 21.7f, 44.4f),
        f("杏仁", "坚果", 578f, 21.3f, 20.5f, 50.6f),
        f("腰果", "坚果", 552f, 17.3f, 41.6f, 36.7f),

        // ---- 调味 / 其他 ----
        f("蜂蜜", "调味", 321f, 0.4f, 80.0f, 0f),
        f("白糖", "调味", 400f, 0f, 99.9f, 0f),
        f("番茄酱", "调味", 81f, 1.0f, 19.0f, 0.2f),
        f("花生油", "调味", 899f, 0f, 0f, 99.9f),
        f("沙拉酱", "调味", 680f, 1.0f, 10.0f, 70.0f),
        f("酱油", "调味", 63f, 5.6f, 10.1f, 0.1f),
        f("蒸红薯", "其他", 90f, 1.0f, 21.0f, 0.2f),

        // ---- 食堂外卖 ----
        // 只放「内置营养库里没有、或需要挂到这个分类下」的食堂家常菜。
        // 品牌单品 / 外卖套餐（黄焖鸡米饭、螺蛳粉、沙县拌面、各类盖饭、麦当劳肯德基…）
        // **刻意不在这里重复一份**——它们已经在 assets 里，由营养库通过合并搜索提供，
        // 还自带「1份=xxx g」的份量信息。这里手抄一份反而会丢掉份量、变成两个真相来源。
        // 营养值取自内置营养库同名条目（food_db.json / food_db_dishes.json，多为「参考常见做法估算」）。
        f("番茄炒蛋", FoodCategory.CANTEEN, 120f, 6.0f, 5.0f, 8.0f),
        f("青椒肉丝", FoodCategory.CANTEEN, 180f, 10.0f, 5.0f, 13.0f),
        f("宫保鸡丁", FoodCategory.CANTEEN, 220f, 13.0f, 10.0f, 14.0f),
        f("红烧肉", FoodCategory.CANTEEN, 470f, 9.0f, 8.0f, 44.0f),
        f("麻婆豆腐", FoodCategory.CANTEEN, 130f, 7.0f, 5.0f, 9.0f),
        f("酸辣土豆丝", FoodCategory.CANTEEN, 120f, 2.0f, 15.0f, 5.5f),
        // 库里没有「炒时蔬」，按清炒绿叶菜的量级估算
        f("炒时蔬", FoodCategory.CANTEEN, 65f, 2.0f, 6.0f, 3.5f),
        f("麻辣烫", FoodCategory.CANTEEN, 120f, 7.0f, 8.0f, 7.0f),
        f("麻辣香锅", FoodCategory.CANTEEN, 220f, 10.0f, 12.0f, 15.0f),
        f("卤味拼盘", FoodCategory.CANTEEN, 200f, 18.0f, 4.0f, 12.0f)
    )

    private fun ex(name: String, met: Float) = ExerciseTemplateEntity(name = name, met = met)

    val exercises: List<ExerciseTemplateEntity> = listOf(
        ex("散步", 3.0f),
        ex("快走", 4.3f),
        ex("慢跑", 8.0f),
        ex("跑步", 9.8f),
        ex("跳绳", 11.0f),
        ex("游泳", 8.0f),
        ex("骑行", 7.5f),
        ex("瑜伽", 3.0f),
        ex("普拉提", 3.5f),
        ex("力量训练", 6.0f),
        ex("健身操", 7.0f),
        ex("羽毛球", 5.5f),
        ex("乒乓球", 4.0f),
        ex("篮球", 6.5f),
        ex("足球", 7.0f),
        ex("爬山", 7.0f),
        ex("爬楼梯", 8.0f),
        ex("舞蹈", 5.0f),
        ex("呼啦圈", 4.0f),
        ex("拳击", 9.0f),
        // 新增项目参考 2024 Adult Compendium；原地慢跑的强度档围绕其通用值估算。
        ex("跑步机爬坡", 7.0f),
        ex("原地超慢跑（低强度）", 4.0f),
        ex("原地超慢跑（中强度）", 4.8f),
        ex("原地超慢跑（高强度）", 6.0f),
        ex("慢速跳绳（低于 100 次/分钟）", 8.3f),
        ex("中速跳绳（100–120 次/分钟）", 11.8f),
        ex("快速跳绳（120–160 次/分钟）", 12.3f),
        ex("走路通勤", 3.5f),
        ex("爬楼梯（走）", 6.8f),
        ex("爬楼梯（跑）", 15.0f),
        ex("椭圆机", 5.0f),
        ex("深蹲", 3.0f),
        ex("平板支撑", 2.8f),
        ex("仰卧起坐", 3.8f)
    )

    // Original recipe text identifies presets restored from older local databases and cloud backups.
    private data class RecipePreset(val name: String, val ingredients: String, val steps: String)

    private val presetsByName by lazy { legacyRecipePresets.associateBy { it.name } }
    val builtinRecipeNames: Set<String> get() = presetsByName.keys

    fun isUntouchedRecipePreset(recipe: RecipeEntity): Boolean {
        if (recipe.createdAt != 0L || recipe.isFavorite) return false
        val preset = presetsByName[recipe.name] ?: return false
        return recipe.ingredients == preset.ingredients && recipe.steps == preset.steps
    }

    private val legacyRecipePresets = listOf(
        RecipePreset(
            "鸡胸肉蔬菜沙拉",
            "鸡胸肉 150g\n生菜 100g\n番茄 1个\n黄瓜 半根\n油醋汁 1勺",
            "鸡胸肉水煮或煎熟切块\n蔬菜洗净撕小块\n淋上油醋汁拌匀即可"
        ),
        RecipePreset(
            "燕麦牛奶杯",
            "即食燕麦 40g\n牛奶 250ml\n香蕉 半根\n蓝莓 少许",
            "燕麦加牛奶浸泡5分钟\n香蕉切片铺在表面\n点缀蓝莓即可"
        ),
        RecipePreset(
            "番茄鸡蛋汤",
            "番茄 2个\n鸡蛋 2个\n葱花 少许\n盐 适量",
            "番茄切块炒出汁\n加水烧开\n淋入蛋液搅散，加盐撒葱花"
        ),
        RecipePreset(
            "清蒸鲈鱼",
            "鲈鱼 1条\n姜丝 适量\n蒸鱼豉油 1勺\n葱段 少许",
            "鱼身划刀铺姜丝\n水开上锅蒸8分钟\n淋豉油撒葱花"
        ),
        RecipePreset(
            "全麦三明治",
            "全麦面包 2片\n鸡蛋 1个\n生菜 2片\n鸡胸肉 80g\n番茄 2片",
            "鸡蛋煎熟\n面包依次铺生菜、鸡胸肉、煎蛋、番茄\n盖上面包对半切"
        ),
        RecipePreset(
            "杂粮粥",
            "燕麦 20g\n小米 20g\n红豆 15g\n红枣 3颗\n水 适量",
            "红豆提前泡发\n所有材料入锅加水\n小火熬煮30分钟至软糯"
        ),
        RecipePreset(
            "清炒西兰花",
            "西兰花 200g\n蒜 2瓣\n盐 适量\n橄榄油 半勺",
            "西兰花焯水1分钟\n热油爆香蒜片\n下西兰花快炒，加盐出锅"
        ),
        RecipePreset(
            "水煮蛋",
            "鸡蛋 2个\n水 适量",
            "冷水下锅\n水开后煮6分钟\n捞出过凉水剥壳"
        )
    )
}
