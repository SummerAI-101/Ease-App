package com.healthdiary.app.util

import kotlin.math.*

data class RecordArcPoint(val x: Float, val y: Float)
const val RecordArcButtonSize = 50f
const val RecordArcRadius = 100f

fun recordArcPoints(width: Float): List<RecordArcPoint> {
    // Food, exercise and AI share a compact quarter circle around the 58dp add key.
    val radius = min(RecordArcRadius, width - 29f - RecordArcButtonSize / 2f)
    return (0..2).map { index ->
        val radians = Math.toRadians((index * 45.0))
        RecordArcPoint(width - 29f - radius * cos(radians).toFloat(), 29f - radius * sin(radians).toFloat())
    }
}
fun recordArcHit(points: List<RecordArcPoint>, x: Float, y: Float): Int? = points.indices
    .minByOrNull { hypot(points[it].x - x, points[it].y - y) }
    ?.takeIf { hypot(points[it].x - x, points[it].y - y) <= 29f }

/** A shallow quadratic sweep from the plus to a node; endpoints remain the single circle. */
fun recordArcAnimatedPoint(origin: RecordArcPoint, target: RecordArcPoint, fraction: Float): RecordArcPoint {
    val t = fraction.coerceIn(0f, 1f)
    val dx = target.x - origin.x
    val dy = target.y - origin.y
    val length = hypot(dx, dy).coerceAtLeast(1f)
    val bend = min(18f, length * .12f)
    val controlX = (origin.x + target.x) * .5f + dy / length * bend
    val controlY = (origin.y + target.y) * .5f + dx / length * bend
    val u = 1f - t
    return RecordArcPoint(u * u * origin.x + 2f * u * t * controlX + t * t * target.x,
        u * u * origin.y + 2f * u * t * controlY + t * t * target.y)
}
