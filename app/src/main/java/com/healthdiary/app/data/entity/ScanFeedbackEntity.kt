package com.healthdiary.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** 标记「识别不对」时可选的几种原因 */
val ScanFeedbackReasons = listOf("没认出来", "认错了", "份量差太多")

/**
 * 识别准确率反馈（纯本地）。
 *
 * 为什么要有它：**你没法改进你测不到的东西**。这 App 全本地、无上报，
 * 所以「哪类菜最常认错」此前完全靠猜。记录之后，扩库和调提示词才有依据——
 * 用户能看到「宫保虾球 认错 ×5」然后去补数据，也能据此判断是不是该换个更强的模型。
 *
 * 刻意记下 [model]：同样的菜在 A 模型上老错、B 模型上不错，那结论是换模型而不是补数据。
 */
@Entity(tableName = "scan_feedback")
data class ScanFeedbackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val date: String,
    /** AI 当时识别出的名字（用户看到并标错的那条） */
    val recognizedName: String,
    /** 当时命中的库内条目；null = 没命中（走的 AI 估算） */
    val matchedName: String? = null,
    /** 营养来源：DB / AI */
    val source: String,
    val reason: String,
    /** 当时生效的模型名，用来区分「模型不行」还是「库里没有」 */
    val model: String? = null,
    val createdAt: Long = 0L
)
