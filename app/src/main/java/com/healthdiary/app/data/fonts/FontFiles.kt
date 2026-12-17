package com.healthdiary.app.data.fonts

import java.io.File
import java.io.InputStream
import java.util.zip.ZipFile
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext

private const val MAX_FONT_IMPORT_BYTES = 80_000_000L

internal suspend fun copyFontImport(input: InputStream, target: File) {
    target.outputStream().use { output ->
        val buffer = ByteArray(32768)
        var total = 0L
        while (true) {
            coroutineContext.ensureActive()
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            check(total <= MAX_FONT_IMPORT_BYTES) { "字体文件过大" }
            output.write(buffer, 0, count)
        }
    }
}

internal fun isFontArchive(file: File): Boolean = file.inputStream().buffered().use {
    it.read() == 0x50 && it.read() == 0x4b
}

internal suspend fun unpackFontImport(archive: File, target: File): String {
    // Unflagged ZIP names may use a legacy encoding. Only their ASCII extensions matter.
    ZipFile(archive, Charsets.ISO_8859_1).use { zip ->
        val entries = zip.entries().asSequence().filter { entry ->
            !entry.isDirectory && !entry.name.startsWith("__MACOSX/") &&
                !entry.name.substringAfterLast('/').startsWith("._")
        }
        val fonts = entries.filter {
            it.name.endsWith(".ttf", ignoreCase = true) || it.name.endsWith(".otf", ignoreCase = true)
        }.toList()
        val font = fonts.firstOrNull { it.name.endsWith(".ttf", ignoreCase = true) }
            ?: fonts.firstOrNull()
            ?: error("ZIP 内没有 TTF 或 OTF 字体")
        check(font.size <= MAX_FONT_IMPORT_BYTES) { "字体文件过大" }
        zip.getInputStream(font).use { copyFontImport(it, target) }
        return cleanFontDisplayName(font.name.substringAfterLast('/'))
    }
}

internal fun cleanFontDisplayName(raw: String?): String {
    val trimmed = raw.orEmpty()
        .substringAfterLast('/')
        .substringAfterLast('\\')
        .replace(Regex("\\.(ttf|otf|zip)$", RegexOption.IGNORE_CASE), "")
        .trim()
    return trimmed.take(32)
}

/** Imports and downloads from older releases remain user-owned files. */
internal fun fontIdFromFileName(name: String): String? {
    if (!name.endsWith(".ttf") || '/' in name || '\\' in name) return null
    val stem = name.removeSuffix(".ttf")
    if (stem.startsWith("local_") && stem.length > 6) return stem
    val revision = Regex("^([a-zA-Z0-9_-]+)_([a-f0-9]{12})$").matchEntire(stem) ?: return null
    return revision.groupValues[1]
}
