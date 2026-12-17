package com.healthdiary.app.ui.theme

/** Font tables may include ornamental or unused glyphs far outside normal text. */
internal fun fontLineHeightRatio(reported: Float, visible: Float): Float {
    val ink = visible.takeIf { it.isFinite() && it >= 0f } ?: 1f
    return if (reported.isFinite() && reported > 0f && reported <= ink + .35f)
        maxOf(1f, reported, ink + .10f)
    else maxOf(1.2f, ink + .12f)
}

/** An explicit size keeps the role's proportion, not the role's absolute line height. */
internal fun scaledRoleLineHeight(size: Float, roleSize: Float, roleHeight: Float): Float =
    if (roleSize.isFinite() && roleSize > 0f && roleHeight.isFinite() && roleHeight > 0f)
        size * roleHeight / roleSize else size * 1.2f

/** Remove unused top/bottom space in proportion to where that space actually is. */
internal fun fontTopSpaceFraction(ascent: Float, descent: Float, inkAbove: Float, inkBelow: Float): Float {
    val top = (ascent - inkAbove).coerceAtLeast(0f)
    val bottom = (descent - inkBelow).coerceAtLeast(0f)
    val total = top + bottom
    return if (total.isFinite() && total > .01f) (top / total).coerceIn(0f, 1f) else .5f
}
