package com.healthdiary.app.ui.diet

import com.healthdiary.app.data.entity.FoodRecordEntity
import org.json.JSONObject

/** Share-only copies. Never persists names, ordering or captions into meal records. */
internal fun shareFoodRecords(records: List<FoodRecordEntity>, order: List<Long>, edits: String): List<FoodRecordEntity> {
    val json = runCatching { JSONObject(edits) }.getOrDefault(JSONObject())
    val positions = order.withIndex().associate { it.value to it.index }
    return records.withIndex().sortedBy { positions[it.value.id] ?: (order.size + it.index) }.map { (_, record) ->
        val name = json.optJSONObject(record.id.toString())?.optString("name")?.trim()?.takeIf { it.isNotBlank() }
        if (name == null) record else record.copy(foodName = name)
    }
}

internal fun shareFoodNotes(edits: String): Map<Long, String> {
    val json = runCatching { JSONObject(edits) }.getOrDefault(JSONObject())
    return json.keys().asSequence().mapNotNull { key -> key.toLongOrNull()?.let { it to json.optJSONObject(key)?.optString("note").orEmpty() } }.toMap()
}

internal fun editShareFood(edits: String, id: Long, field: String, text: String): String {
    val json = runCatching { JSONObject(edits) }.getOrDefault(JSONObject())
    val item = json.optJSONObject(id.toString()) ?: JSONObject()
    item.put(field, text)
    return json.put(id.toString(), item).toString()
}

internal fun moveShareFood(ids: List<Long>, id: Long, delta: Int): List<Long> {
    val index = ids.indexOf(id)
    if (index < 0) return ids
    val target = (index + delta).coerceIn(0, ids.lastIndex)
    return ids.toMutableList().apply { add(target, removeAt(index)) }
}
