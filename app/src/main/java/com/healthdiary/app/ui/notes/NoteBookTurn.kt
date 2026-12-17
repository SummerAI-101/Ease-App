package com.healthdiary.app.ui.notes

import kotlin.math.floor

/** One hinged leaf is visible over a stationary spread; pager rows never overlap. */
internal data class NoteBookTurn(
    val opening: Boolean,
    val progress: Float,
    val leftPage: Int?,
    val rightPage: Int,
    val frontPage: Int?, // null is the outside cover
    val backPage: Int,
    val spineShift: Float // leaf widths relative to the open book's center
) {
    val turning get() = opening || progress > 0f
    val backVisible get() = progress > .5f
    val rotation get() = -180f * progress

    companion object {
        fun at(position: Float, spreads: Int): NoteBookTurn {
            val p = (if(position.isFinite()) position else 0f).coerceIn(0f,spreads.coerceAtLeast(1).toFloat())
            if(p<1f) return NoteBookTurn(true,p,null,1,null,0,-.5f*(1-p))
            val spread=floor(p).toInt()-1
            val fraction=p-floor(p)
            return NoteBookTurn(false,fraction,spread*2,
                if(fraction>0f) (spread+1)*2+1 else spread*2+1,
                spread*2+1,(spread+1)*2,0f)
        }
    }
}
