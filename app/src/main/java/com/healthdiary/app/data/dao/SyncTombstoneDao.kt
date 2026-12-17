package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.healthdiary.app.data.entity.SyncTombstoneEntity

@Dao
interface SyncTombstoneDao {
    @Query("SELECT EXISTS(SELECT 1 FROM sync_tombstone WHERE module = :module AND uid = :uid)")
    suspend fun contains(module: String, uid: String): Boolean

    /**
     * 记一条删除。
     *
     * 用 REPLACE：同一条记录删两次（或先删后撤销再删）时，
     * 后一次的时间戳才是对端该看到的，让它覆盖掉旧的。
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun mark(entity: SyncTombstoneEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun markAll(entities: List<SyncTombstoneEntity>)

    /**
     * **撤销一次删除**：把墓碑拿掉。
     *
     * 撤销只是「这条又回来了」，不该再往云端发一次删除；墓碑留着的话，
     * 下次同步会把刚恢复的记录重新删掉。
     */
    @Query("DELETE FROM sync_tombstone WHERE module = :module AND uid = :uid")
    suspend fun unmark(module: String, uid: String)

    /** 拉取增量墓碑用 */
    @Query("SELECT * FROM sync_tombstone WHERE deletedAt > :sinceMs ORDER BY deletedAt")
    suspend fun since(sinceMs: Long): List<SyncTombstoneEntity>

    @Query("SELECT * FROM sync_tombstone")
    suspend fun all(): List<SyncTombstoneEntity>

    /**
     * 撤销/恢复：把某条记录的墓碑去掉。
     *
     * 场景——用户删了一条又撤销回来（喝水页的「撤销一次」就是这样）：
     * 记录重新插回本地，但墓碑还留着的话，下次上传会告诉服务端「这条被删了」，
     * 服务端就会把刚传上去的记录又标成删除，另一台设备跟着删——用户看到的是「撤销无效」。
     */
    @Query("DELETE FROM sync_tombstone WHERE module = :module AND uid = :uid")
    suspend fun clear(module: String, uid: String)

    @Query("DELETE FROM sync_tombstone WHERE module = :module AND uid IN (:uids)")
    suspend fun clearAll(module: String, uids: List<String>)

    /**
     * 清空所有墓碑。
     *
     * ⚠️ 只该在「重置全部数据」里调用：那时本地记录全没了，
     * 留着墓碑会让下次上传把服务端也清空——而「重置」的语义是只清本机。
     * 备份恢复也要清：恢复出来的是另一批 uid，旧墓碑全是无主数据。
     */
    @Query("DELETE FROM sync_tombstone")
    suspend fun clearTable()
}
