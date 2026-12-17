package com.healthdiary.app.data.nutrition.source

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

internal fun List<BooheeNutrient>.encodeBooheeNutrients(): String =
    JSONArray().apply {
        for (nutrient in this@encodeBooheeNutrients) {
            if (nutrient.value.isFinite()) {
                put(JSONObject().put("name", nutrient.name).put("value", nutrient.value).put("unit", nutrient.unit))
            }
        }
    }.toString()

internal fun decodeBooheeNutrients(snapshot: String?): List<BooheeNutrient> {
    if (snapshot.isNullOrBlank()) return emptyList()
    val rows = try {
        JSONArray(snapshot)
    } catch (_: JSONException) {
        return emptyList()
    }
    return (0 until rows.length()).mapNotNull { index ->
        val row = rows.optJSONObject(index) ?: return@mapNotNull null
        val name = row.optString("name")
        val value = row.optDouble("value")
        val unit = row.optString("unit")
        if (name.isBlank() || !value.isFinite()) null else BooheeNutrient(name, value, unit)
    }
}
