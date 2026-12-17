package com.healthdiary.app.ui.components

/** Shared by the glass and incoming stream. Values are dp, including the visible headroom. */
internal object WaterCupGeometry {
    const val widthFraction = .42f
    const val topInset = 10f
    const val bottomInset = 6f
    fun surfaceY(height: Float, fraction: Float): Float =
        height-bottomInset-(height-topInset-bottomInset)*fraction.coerceIn(0f,1f)
}
