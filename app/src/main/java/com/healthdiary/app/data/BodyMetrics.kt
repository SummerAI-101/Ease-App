package com.healthdiary.app.data

/** 当前身高/体重：最新记录优先，其次档案基线（档案不再作为永久固定值） */
data class BodyMetrics(
    val heightCm: Float,
    val weightKg: Float
) {
    val isComplete: Boolean get() = heightCm > 0f && weightKg > 0f
}
