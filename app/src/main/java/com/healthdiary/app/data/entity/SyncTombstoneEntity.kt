package com.healthdiary.app.data.entity

import androidx.room.Entity

/**
 * 删除墓碑：记下「这条记录在某个时刻被删了」。
 *
 * **为什么不直接在原表加 `deleted` 列**：那样每一条查询都要补 `AND deleted = 0`，
 * 这个 App 有几十处查询、还散落在各个 DAO 里，漏一处的表现是「已删除的数据又冒出来了」，
 * 而且很难查。墓碑单独一张表，**读路径一行都不用改**——只有写路径（删除时）多插一行。
 *
 * **为什么删除不能真删**：删干净了，另一台设备下次同步会看到「服务器上没有这条」，
 * 于是把它当成新记录又传回来——用户会发现删掉的东西自己长回来。
 * 墓碑就是告诉对端「这条是**被删了**，不是还没有」。
 *
 * 主键是 (module, uid)，所以同一条反复删只会留一条；重新创建同名记录会得到新 uid，
 * 不受旧墓碑影响。
 */
@Entity(tableName = "sync_tombstone", primaryKeys = ["module", "uid"])
data class SyncTombstoneEntity(
    /** [com.healthdiary.app.data.sync.SyncModule.wire]，存字符串而不是枚举——本库没有 TypeConverter */
    val module: String,
    /** 被删记录的 uid */
    val uid: String,
    /** 删除时刻（epoch 毫秒），服务端按它和记录的 updatedAt 比大小 */
    val deletedAt: Long
)
