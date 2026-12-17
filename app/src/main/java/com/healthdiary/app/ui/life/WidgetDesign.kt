package com.healthdiary.app.ui.life

import android.content.Context
import android.graphics.*

internal val widgetDesigns = listOf("经典蓝", "暖木橙", "森系绿")
internal fun widgetDesign(store: LifeStore) = store.preferences().optInt("widget_design", 0).coerceIn(0, 2)

internal data class WidgetPalette(val paper: Int, val accent: Int, val ink: Int, val muted: Int)
internal fun widgetPalette(style: Int) = when (style) {
    1 -> WidgetPalette(0xFFFDF6EE.toInt(), 0xFFDF7E43.toInt(), 0xFF2B221C.toInt(), 0xFF7D6B5F.toInt())
    2 -> WidgetPalette(0xFFF1F8F4.toInt(), 0xFF448E6D.toInt(), 0xFF1E2B24.toInt(), 0xFF637A6E.toInt())
    else -> WidgetPalette(0xFFF4F8FE.toInt(), 0xFF4B83D8.toInt(), 0xFF1F242D.toInt(), 0xFF757E8B.toInt())
}

internal fun designedDayArtwork(context: Context, store: LifeStore, day: ImportantDay?, width: Int, height: Int, style: Int = widgetDesign(store)): Bitmap =
    CreamDayArtwork.render(context, store, day, width, height, style)

internal fun shortcutArtwork(context: Context, store: LifeStore, width: Int, height: Int, style: Int = widgetDesign(store)): Bitmap =
    WidgetArtwork.shortcut(context, store, width, height, style)
