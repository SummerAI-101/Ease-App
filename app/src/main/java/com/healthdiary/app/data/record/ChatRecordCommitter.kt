package com.healthdiary.app.data.record

import androidx.room.withTransaction
import com.healthdiary.app.data.AppDatabase
import com.healthdiary.app.util.DateUtils
import kotlinx.coroutines.CancellationException

/** Record and its success receipt commit together so a retry after interruption cannot duplicate it. */
class ChatRecordCommitter(private val db: AppDatabase, private val writer: RecordDraftWriter) {
    /** Cancel the proposed write while preserving both messages and all saved records. */
    suspend fun cancel(messageId: Long): Boolean = db.withTransaction {
        val message = db.chatMessageDao().getAll().firstOrNull { it.id == messageId } ?: return@withTransaction false
        val box = DraftBox.decode(message.draftJson)
        if (!box.hasPending || box.items.any { it.saved }) return@withTransaction false
        db.chatMessageDao().update(message.copy(
            draftJson = box.copy(status = DraftStatus.CANCELLED,
                items = box.items.map { it.copy(selected = false) }).encode(),
            updatedAt = DateUtils.nowMillis()))
        true
    }

    suspend fun confirm(messageId: Long, submitted: List<RecordDraft>): Set<String> {
        require(submitted.map { it.key }.distinct().size == submitted.size) { "记录编号重复 请重新生成草稿" }
        val added = mutableSetOf<String>()
        for (d in submitted.filter { it.selected && !it.saved }) {
            try {
                val wrote = db.withTransaction {
                    val message = db.chatMessageDao().getAll().firstOrNull { it.id == messageId } ?: return@withTransaction false
                    val box = DraftBox.decode(message.draftJson)
                    if (box.status == DraftStatus.CANCELLED || box.items.none { it.key == d.key && !it.saved }) return@withTransaction false
                    val original = box.items.first { it.key == d.key }
                    require(original.priceUpdateUid == d.priceUpdateUid && original.priceBefore == d.priceBefore) { "更正目标发生变化，请重新核对" }
                    val linked=writer.writeLinked(d)
                    val items = box.items.map { old ->
                        if (old.key == d.key) linked.copy(saved = true, savedAt = DateUtils.nowMillis(), failure = "")
                        else if (old.saved) old else submitted.firstOrNull { it.key == old.key }?.copy(failure = old.failure) ?: old
                    }
                    db.chatMessageDao().update(message.copy(draftJson = DraftBox(DraftStatus.ADDED, items).encode(), updatedAt = DateUtils.nowMillis()))
                    true
                }
                if (wrote) added += d.key
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                val explanation = if (e is IllegalArgumentException && e.message.orEmpty().any { it in '\u4e00'..'\u9fff' }) e.message!! else "保存失败 请修改内容或稍后重试"
                // The failed record transaction has rolled back before its retryable error is saved.
                db.withTransaction {
                    val message = db.chatMessageDao().getAll().firstOrNull { it.id == messageId } ?: return@withTransaction
                    val box = DraftBox.decode(message.draftJson)
                    if (box.status == DraftStatus.CANCELLED) return@withTransaction
                    val items = box.items.map { old -> if (old.key == d.key && !old.saved) d.copy(failure = explanation) else old }
                    db.chatMessageDao().update(message.copy(draftJson = DraftBox(if (items.any { it.saved }) DraftStatus.ADDED else DraftStatus.FAILED, items).encode(), updatedAt = DateUtils.nowMillis()))
                }
            }
        }
        return added
    }
}
