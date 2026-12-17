package com.healthdiary.app.util

import androidx.datastore.preferences.core.*
import org.json.JSONArray
import org.json.JSONObject

/** Typed values retain Long/Float/Set types across a backup round trip. */
internal fun encodePreferences(values: Map<String, Any>): JSONObject = JSONObject().apply {
    values.toSortedMap().forEach { (name, value) ->
        val type = when (value) { is Boolean -> "boolean"; is Int -> "int"; is Long -> "long"; is Float -> "float"; is Double -> "double"; is Set<*> -> "set"; else -> "string" }
        put(name, JSONObject().put("type", type).put("value", if (value is Set<*>) JSONArray(value.sortedBy { it.toString() }) else value))
    }
}

internal fun decodePreferences(data: JSONObject): Map<String, Any> = data.keys().asSequence().associateWith { name ->
    val entry = data.getJSONObject(name)
    when (entry.getString("type")) {
        "boolean" -> entry.getBoolean("value")
        "int" -> entry.getInt("value")
        "long" -> entry.getLong("value")
        "float" -> entry.getDouble("value").toFloat().also { require(it.isFinite()) }
        "double" -> entry.getDouble("value").also { require(it.isFinite()) }
        "set" -> entry.getJSONArray("value").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() }
        "string" -> entry.getString("value")
        else -> error("设置类型不支持")
    }
}

internal fun MutablePreferences.putPortable(name: String, value: Any) {
    when (value) {
        is Boolean -> this[booleanPreferencesKey(name)] = value
        is Int -> this[intPreferencesKey(name)] = value
        is Long -> this[longPreferencesKey(name)] = value
        is Float -> this[floatPreferencesKey(name)] = value
        is Double -> this[doublePreferencesKey(name)] = value
        is Set<*> -> this[stringSetPreferencesKey(name)] = value.map { it.toString() }.toSet()
        is String -> this[stringPreferencesKey(name)] = value
        else -> error("设置类型不支持")
    }
}
