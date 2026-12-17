package com.healthdiary.app.ui.water

data class DrinkPreset(
    val name: String, val asset: String, val volumeMl: Int,
    val capFraction: Float = 0f,
    val liquidArgb: Long = 0xFF5C9AC6,
    val cup: Boolean = false,
    val openingFraction: Float = capFraction,
    val openingX: Float = .5f,
    /** Bottom of the fixed lower collar; capFraction removes only the upper lid. */
    val collarBottomFraction: Float = capFraction
)

val drinkPresets = listOf(
    DrinkPreset("景田", "jingtian_560", 560, .046f, collarBottomFraction = .08f),
    DrinkPreset("百岁山", "ganten_570", 570, .060f, collarBottomFraction = .095f),
    DrinkPreset("东鹏特饮", "dongpeng", 500, .085f, 0xFFD9A136, collarBottomFraction = .108f),
    DrinkPreset("康师傅冰红茶", "iced_tea", 1000, .065f, 0xFFC77A29, collarBottomFraction = .10f),
    DrinkPreset("阿萨姆奶茶", "assam_500", 500, .052f, 0xFFC99C6B, collarBottomFraction = .079f),
    DrinkPreset("补水啦", "bushuila", 1000, .082f, collarBottomFraction = .11f),
    DrinkPreset("瑞幸生椰拿铁", "luckin_coconut_latte", 500, liquidArgb = 0xFFBD916C, cup = true, openingFraction = .11f, openingX = .12f),
    DrinkPreset("星巴克美式咖啡", "starbucks_americano", 473, liquidArgb = 0xFF73482F, cup = true, openingFraction = .12f, openingX = .12f),
    DrinkPreset("霸王茶姬伯牙绝弦", "chagee_boya", 500, .082f, 0xFFEEE9DF, cup = true, openingFraction = .12f, openingX = .12f, collarBottomFraction = .14f),
    DrinkPreset("蜜雪冰城茉莉奶绿", "mixue_jasmine_milk", 500, liquidArgb = 0xFFE2E9CD, cup = true, openingFraction = .055f, openingX = .12f)
)

fun drinkPreset(name: String): DrinkPreset? = drinkPresets.firstOrNull {
    name.contains(it.name) || (it.asset == "iced_tea" && name.contains("冰红茶")) ||
        (it.asset == "assam_500" && name.contains("阿萨姆")) ||
        (it.asset == "luckin_coconut_latte" && name.contains("生椰拿铁")) ||
        (it.asset == "starbucks_americano" && name.contains("美式")) ||
        (it.asset == "chagee_boya" && name.contains("伯牙绝弦")) ||
        (it.asset == "mixue_jasmine_milk" && name.contains("茉莉奶绿"))
}
