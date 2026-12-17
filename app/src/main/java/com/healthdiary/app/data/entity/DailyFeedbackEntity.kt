package com.healthdiary.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** 每日 AI 反馈缓存：date 主键，同一天只生成/展示一次（失败兜底不落库） */
@Entity(tableName = "daily_feedback")
data class DailyFeedbackEntity(
    @PrimaryKey val date: String,           // yyyy-MM-dd
    val feedbackText: String,
    val generatedAt: Long
)
