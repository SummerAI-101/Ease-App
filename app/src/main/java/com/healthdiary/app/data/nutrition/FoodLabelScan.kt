package com.healthdiary.app.data.nutrition

import org.json.JSONObject

/** 一张“营养成分表”识别出的每100g数值 */
data class LabelValues(
    val kcalPer100g: Float?,
    val proteinPer100g: Float?,
    val carbPer100g: Float?,
    val fatPer100g: Float?
) {
    val hasEnergy: Boolean get() = kcalPer100g != null && kcalPer100g!! > 0f
}

/** 营养成分表 OCR：只读“每100克”那一行的能量/蛋白质/碳水/脂肪；看不清不编。 */
object FoodLabelScan {

    fun prompt(): String = """
        你是营养成分表识别助手。这张图是中国食品包装的「营养成分表」（通常每100g或每100ml）。
        请只读「每100克/每100毫升」那一行：
        - 能量：若写千焦 kJ 就给 energy_kj_per100g，若写千卡/大卡 kcal 就给 energy_kcal_per100g；两个都给也可以，不要换算；
        - 蛋白质(每100g克)：protein_per100g
        - 碳水化合物(每100g克)：carb_per100g
        - 脂肪(每100g克)：fat_per100g
        只输出一个 JSON 对象，不要解释、不要 markdown；看清哪个填哪个，看不清的就不要填，绝不编造。
        示例：{"energy_kj_per100g":240,"energy_kcal_per100g":57,"protein_per100g":3.4,"carb_per100g":8.6,"fat_per100g":1.6}
    """.trimIndent()

    fun parse(raw: String): LabelValues {
        val s = raw.indexOf('{')
        val e = raw.lastIndexOf('}')
        if (s < 0 || e <= s) return LabelValues(null, null, null, null)
        return try {
            val o = JSONObject(raw.substring(s, e + 1))
            val kj = optFloat(o, "energy_kj_per100g")
            val kcal = optFloat(o, "energy_kcal_per100g")
            val energy = when {
                kcal != null && kcal > 0f -> kcal.coerceIn(0f, 900f)
                kj != null && kj > 0f -> (kj / 4.184f).coerceIn(0f, 900f)
                else -> null
            }
            LabelValues(
                kcalPer100g = energy,
                proteinPer100g = optFloat(o, "protein_per100g")?.coerceIn(0f, 100f),
                carbPer100g = optFloat(o, "carb_per100g")?.coerceIn(0f, 100f),
                fatPer100g = optFloat(o, "fat_per100g")?.coerceIn(0f, 100f)
            )
        } catch (_: Exception) {
            LabelValues(null, null, null, null)
        }
    }

    private fun optFloat(o: JSONObject, key: String): Float? =
        if (o.has(key) && !o.isNull(key)) o.optDouble(key, Double.NaN).toFloat().takeIf { !it.isNaN() } else null
}
