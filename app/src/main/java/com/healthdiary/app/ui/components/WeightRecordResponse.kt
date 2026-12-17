package com.healthdiary.app.ui.components

import com.healthdiary.app.util.Format
import kotlin.math.abs

internal enum class WeightResponseKind { INVALID, FIRST, STEADY, DOWN, UP, REVIEW }
internal data class WeightRecordResponse(val kind: WeightResponseKind, val delta: Float?, val caption: String)

/** Input feedback only: a large difference asks for verification, never a health judgement. */
internal fun weightRecordResponse(weight: Float?, previous: Float?, saved: Boolean): WeightRecordResponse {
    val valid = weight != null && weight.isFinite() && weight in 20f..350f
    val delta = if (valid && previous != null && previous.isFinite() && previous > 0f) weight!! - previous else null
    val kind = when {
        !valid -> WeightResponseKind.INVALID
        delta == null -> WeightResponseKind.FIRST
        abs(delta) < .05f -> WeightResponseKind.STEADY
        abs(delta) >= maxOf(5f, previous!! * .05f) -> WeightResponseKind.REVIEW
        delta < 0f -> WeightResponseKind.DOWN
        else -> WeightResponseKind.UP
    }
    val detail = when (kind) {
        WeightResponseKind.INVALID -> "每一次记录 · 都是了解自己"
        WeightResponseKind.FIRST -> "从这一次开始 · 留下体重足迹"
        WeightResponseKind.STEADY -> "与最近一次持平 · 保持自己的节奏"
        WeightResponseKind.DOWN -> "比最近一次轻了 ${Format.weight(abs(delta!!))} kg"
        WeightResponseKind.UP -> "比最近一次增加 ${Format.weight(delta!!)} kg"
        WeightResponseKind.REVIEW -> "与最近一次相差 ${Format.weight(abs(delta!!))} kg · 请核对输入"
    }
    val caption = if (!saved) detail else when (kind) {
        WeightResponseKind.REVIEW -> "已记下 · 请再次核对这次体重"
        WeightResponseKind.FIRST, WeightResponseKind.INVALID -> "已记下 · 从这里慢慢开始"
        WeightResponseKind.STEADY -> "已记下 · 与最近一次持平"
        else -> "已记下 · $detail"
    }
    return WeightRecordResponse(kind, delta, caption)
}
