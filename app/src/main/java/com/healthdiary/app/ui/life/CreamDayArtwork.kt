package com.healthdiary.app.ui.life

import android.content.Context
import android.graphics.Bitmap

internal object CreamDayArtwork {
    fun render(context: Context, store: LifeStore, day: ImportantDay?, width: Int, height: Int, style: Int): Bitmap =
        PortraitWidgetArtwork.render(context, store, "day", width, height, day = day, style = style)
}
