package com.healthdiary.app.ui.collage

import org.json.JSONObject
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.UUID

data class ArtworkDraft(val id: String, val name: String, val modified: Long, val file: File, val thumbnail: File)
data class DeletedDrafts(val folder: File, val ids: Set<String>)

/** Owns only draft JSON, metadata and thumbnails. Sticker/background sources are never removed. */
class DraftLibrary(private val folder: File) {
    init { folder.mkdirs() }
    private fun valid(id: String) = id.matches(Regex("[a-zA-Z0-9_-]{1,80}"))
    private fun file(id: String, suffix: String): File {
        require(valid(id))
        return File(folder, id + suffix).also { require(it.canonicalFile.parentFile == folder.canonicalFile) }
    }
    fun list(): List<ArtworkDraft> = folder.listFiles().orEmpty()
        .filter { it.isFile && it.extension == "json" && !it.name.endsWith(".original.json") && !it.name.endsWith(".meta.json") && valid(it.nameWithoutExtension) }
        .map { source ->
            val id = source.nameWithoutExtension
            val metadata = runCatching { JSONObject(file(id, ".meta.json").readText()) }.getOrNull()
            ArtworkDraft(id, metadata?.optString("name")?.takeIf { it.isNotBlank() } ?: "我的作品",
                metadata?.optLong("modified", source.lastModified()) ?: source.lastModified(), source, file(id, ".thumb.png"))
        }.sortedByDescending { it.modified }
    @Synchronized fun save(id: String, name: String, json: String, original: String = "", thumbnail: ByteArray? = null) {
        atomic(file(id, ".json"), json.toByteArray())
        if (original.isNotBlank()) atomic(file(id, ".original.json"), original.toByteArray())
        else file(id, ".original.json").delete()
        atomic(file(id, ".meta.json"), JSONObject().put("name", name).put("modified", System.currentTimeMillis()).toString().toByteArray())
        if (thumbnail != null) atomic(file(id, ".thumb.png"), thumbnail)
    }
    @Synchronized fun rename(id: String, name: String) {
        val entry = list().first { it.id == id }
        atomic(file(id, ".meta.json"), JSONObject().put("name", name.trim().take(60).ifBlank { "我的作品" })
            .put("modified", entry.modified).toString().toByteArray())
    }
    @Synchronized fun thumbnail(id: String, bytes: ByteArray) {
        if (file(id, ".json").isFile) atomic(file(id, ".thumb.png"), bytes)
    }
    @Synchronized fun delete(ids: Set<String>): DeletedDrafts {
        require(ids.all(::valid))
        val trash = File(folder, "trash/" + UUID.randomUUID()).apply { mkdirs() }
        val moved = mutableListOf<Pair<File, File>>()
        try {
            ids.forEach { id -> listOf(".json", ".original.json", ".meta.json", ".thumb.png").forEach { suffix ->
                val source = file(id, suffix)
                if (source.isFile) {
                    val target = File(trash, source.name)
                    Files.move(source.toPath(), target.toPath())
                    moved += target to source
                }
            } }
        } catch (failure: Exception) {
            moved.asReversed().forEach { (from, to) -> Files.move(from.toPath(), to.toPath()) }
            throw failure
        }
        return DeletedDrafts(trash, ids)
    }
    @Synchronized fun restore(deleted: DeletedDrafts) {
        require(deleted.folder.canonicalFile.parentFile == File(folder, "trash").canonicalFile)
        val sources = deleted.folder.listFiles().orEmpty().filter { source ->
            deleted.ids.any { id -> valid(id) && source.name in listOf("$id.json", "$id.original.json", "$id.meta.json", "$id.thumb.png") }
        }
        require(sources.none { File(folder, it.name).exists() }) { "同名作品已存在" }
        sources.forEach { Files.move(it.toPath(), File(folder, it.name).toPath()) }
        deleted.folder.delete()
    }
    private fun atomic(target: File, bytes: ByteArray) {
        val temporary = File(folder, target.name + ".tmp")
        temporary.outputStream().use { it.write(bytes); it.flush() }
        Files.move(temporary.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
    }
    companion object {
        fun legacyId(json: String) = MessageDigest.getInstance("SHA-256").digest(json.toByteArray()).joinToString("") { "%02x".format(it) }.take(24)
    }
}
