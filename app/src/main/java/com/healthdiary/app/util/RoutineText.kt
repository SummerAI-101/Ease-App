package com.healthdiary.app.util

import java.io.Reader

/** Bound the whole import, including readers that return short chunks. Never truncate silently. */
fun readRoutineText(reader: Reader, limit: Int = 20000): String {
    require(limit > 0)
    val result = StringBuilder()
    val buffer = CharArray(2048)
    while (true) {
        val count = reader.read(buffer, 0, minOf(buffer.size, limit + 1 - result.length))
        if (count < 0) break
        if (count == 0) continue
        result.append(buffer, 0, count)
        require(result.length <= limit) { "安排内容超过字数限制" }
    }
    return result.toString().removePrefix("\uFEFF").replace("\r\n", "\n")
}
