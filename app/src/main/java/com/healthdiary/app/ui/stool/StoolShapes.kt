package com.healthdiary.app.ui.stool

import com.healthdiary.app.ui.icons.EaseGlyph
import com.healthdiary.app.ui.icons.EaseIcons

/** Bristol chart glyphs in clinical order. The selector displays the type number beside each. */
object StoolShapeIcons {
    val S1 = EaseIcons.StoolType1
    val S2 = EaseIcons.StoolType2
    val S3 = EaseIcons.StoolType3
    val S4 = EaseIcons.StoolType4
    val S5 = EaseIcons.StoolType5
    val S6 = EaseIcons.StoolType6
    val S7 = EaseIcons.StoolType7

    val all = listOf(S1, S2, S3, S4, S5, S6, S7)

    fun of(code: String): EaseGlyph = when (code) {
        "s1" -> S1
        "s2" -> S2
        "s3" -> S3
        "s5" -> S5
        "s6" -> S6
        "s7" -> S7
        else -> S4
    }
}
