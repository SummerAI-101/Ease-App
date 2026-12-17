package com.healthdiary.app.util

/** Persist stable IDs, never positions or translated labels. */
fun moveRecordTool(ids: List<String>, from: String, to: String): List<String> {
    val start = ids.indexOf(from)
    val end = ids.indexOf(to)
    if (start < 0 || end < 0 || start == end) return ids
    return ids.toMutableList().apply { add(end, removeAt(start)) }
}

fun completeMealName(names: List<String>): String {
    val clean = names.map { it.trim() }.filter { it.isNotEmpty() }
    return if (clean.size == 1) clean.first() else clean.joinToString("、") + if (clean.isEmpty()) "" else "套餐"
}
