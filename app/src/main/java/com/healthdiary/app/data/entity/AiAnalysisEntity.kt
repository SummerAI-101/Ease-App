package com.healthdiary.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 报表/周报的 AI 分析缓存：**按键缓存**，同区间只生成一次。
 *
 * 用 Room 而不是 DataStore：需要按键读写、按前缀清理、跟其它数据一起进备份/事务。
 * 报表分析是用户点按钮触发的，不进缓存就会「每切一次窗口发一次请求」。
 *
 * cacheKey 形态见 `AnalysisPrompts.cacheKey*`：
 * - 周报 `weekly:<from>_<to>`
 * - 报表 `report:<range>:<from>_<to>`
 * 同区间的聚合结果稳定，因此不设 TTL，靠「重新分析」按钮强制刷新。
 */
@Entity(tableName = "ai_analysis")
data class AiAnalysisEntity(
    @PrimaryKey val cacheKey: String,
    val text: String,
    val generatedAt: Long
)
