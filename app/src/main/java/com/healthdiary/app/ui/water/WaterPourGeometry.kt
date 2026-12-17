package com.healthdiary.app.ui.water

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Coordinates are dp; the same bottle transform determines its open mouth and stream. */
internal object WaterPourGeometry {
    data class Point(val x: Float, val y: Float)
    data class Pose(val center: Point, val mouth: Point, val angle: Float, val lift: Float)

    private fun smooth(value: Float) = value.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }

    fun pose(progress: Float, width: Float, bottleWidth: Float, mouthDistance: Float = 45.92f,
        mouthOffsetX: Float = 0f, halfHeight: Float = 56f, tiltDegrees: Float = -98f,
        raisedCenterFraction: Float = .70f): Pose {
        val p = progress.coerceIn(0f, 1f)
        val lift = if (p < .76f) smooth(p / .30f) else 1 - smooth((p - .76f) / .24f)
        // Turn while lifting: an upright bottle must not disappear above the scene.
        val turn = if (p < .70f) smooth((p - .05f) / .27f) else 1 - smooth((p - .70f) / .25f)
        val angle = tiltDegrees * turn
        val radians = Math.toRadians(angle.toDouble()).toFloat()
        val extent = abs(cos(radians)) * halfHeight + abs(sin(radians)) * bottleWidth / 2
        val center = Point(width * (.78f + (raisedCenterFraction-.78f) * lift), maxOf(124 - 96 * lift, extent + 4))
        return Pose(center, Point(center.x + mouthOffsetX * cos(radians) + mouthDistance * sin(radians),
            center.y + mouthOffsetX * sin(radians) - mouthDistance * cos(radians)), angle, lift)
    }

    fun landing(width: Float, total: Int, goal: Int): Point {
        val level = if (goal > 0) (total.toFloat() / goal).coerceIn(0f, 1f) else 0f
        // Scene is 190dp tall; use exactly the same headroom and waterline as the 130dp glass.
        return Point(width * com.healthdiary.app.ui.components.WaterCupGeometry.widthFraction * .60f,
            60 + com.healthdiary.app.ui.components.WaterCupGeometry.surfaceY(130f,level))
    }

    fun stream(start: Point, end: Point, t: Float): Point {
        val fraction = t.coerceIn(0f, 1f)
        val drop = (end.y - start.y).coerceAtLeast(0f)
        val initialDrop = minOf(abs(end.x - start.x) * .45f, drop * .32f)
        // A downward launch followed by gravity. Never bows upward from the bottle.
        return Point(start.x + (end.x - start.x) * fraction,
            start.y + initialDrop * fraction + (drop - initialDrop) * fraction * fraction)
    }
}
