package com.healthdiary.app.ui.life

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas

internal object WidgetArtwork {
    fun base(context: Context, canvas: Canvas, style: Int, w: Float, h: Float, kind: String = "") =
        PortraitWidgetArtwork.base(context, canvas, style, w, h, kind)
    fun content(context: Context, store: LifeStore, kind: String, data: DesktopContent, width: Int, height: Int): Bitmap =
        PortraitWidgetArtwork.render(context, store, kind, width, height, data)
    fun shortcut(context: Context, store: LifeStore, width: Int, height: Int, style: Int): Bitmap =
        PortraitWidgetArtwork.render(context, store, "life", width, height, style = style)
}
