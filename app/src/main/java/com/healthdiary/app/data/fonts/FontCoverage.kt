package com.healthdiary.app.data.fonts

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Checks the font's own cmap, since Paint.hasGlyph also sees Android's fallback fonts. */
fun missingFontGlyphs(file: File, text: String): String? = runCatching {
    RandomAccessFile(file, "r").use { input ->
        var sfnt = 0L
        if (input.readInt() == 0x74746366) { input.seek(12); sfnt = input.readInt().toLong() and 0xffffffffL }
        input.seek(sfnt + 4)
        val count = input.readUnsignedShort()
        require(count in 1..256)
        var cmapOffset = -1L; var cmapSize = 0
        repeat(count) { i ->
            input.seek(sfnt + 12 + i * 16)
            val tag = input.readInt(); input.readInt()
            val offset = input.readInt().toLong() and 0xffffffffL; val length = input.readInt()
            if (tag == 0x636d6170) { cmapOffset = offset; cmapSize = length }
        }
        require(cmapOffset >= 0 && cmapSize in 4..4_000_000 && cmapOffset + cmapSize <= input.length())
        val bytes = ByteArray(cmapSize); input.seek(cmapOffset); input.readFully(bytes)
        missingCmapGlyphs(bytes, text)
    }
}.getOrNull()

internal fun missingCmapGlyphs(bytes: ByteArray, text: String): String {
    val data = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
    fun u16(at: Int) = data.getShort(at).toInt() and 0xffff
    fun u32(at: Int) = data.getInt(at).toLong() and 0xffffffffL
    val count = u16(2)
    require(count in 1..256)
    val tables = (0 until count).map { u32(4 + it * 8 + 4).toInt() }
        .filter { it >= 0 && it + 2 <= bytes.size && u16(it) in listOf(4, 12) }.distinct()
    require(tables.isNotEmpty())
    fun hasGlyph(code: Int, table: Int): Boolean {
        return when (u16(table)) {
            12 -> {
                val groups = u32(table + 12).toInt()
                require(groups >= 0 && table.toLong() + 16 + groups.toLong() * 12 <= bytes.size)
                var low = 0; var high = groups - 1
                var found = false
                while (low <= high) {
                    val mid = (low + high) ushr 1; val at = table + 16 + mid * 12
                    val start = u32(at); val end = u32(at + 4)
                    if (code.toLong() < start) high = mid - 1 else if (code.toLong() > end) low = mid + 1
                    else { found = u32(at + 8) + code - start != 0L; break }
                }
                found
            }
            4 -> {
                if (code > 0xffff) return false
                val segments = u16(table + 6) / 2
                val ends = table + 14; val starts = ends + 2 * segments + 2
                val deltas = starts + 2 * segments; val offsets = deltas + 2 * segments
                for (i in 0 until segments) {
                    if (code < u16(starts + i * 2) || code > u16(ends + i * 2)) continue
                    val delta = u16(deltas + i * 2); val offset = u16(offsets + i * 2)
                    if (offset == 0) return (code + delta) and 0xffff != 0
                    val address = offsets + i * 2 + offset + 2 * (code - u16(starts + i * 2))
                    val glyph = u16(address)
                    return glyph != 0 && (glyph + delta) and 0xffff != 0
                }
                false
            }
            else -> false
        }
    }
    return text.codePoints().toArray().filter { !Character.isWhitespace(it) }.distinct()
        .filter { code -> tables.none { hasGlyph(code, it) } }
        .joinToString("") { String(Character.toChars(it)) }
}
