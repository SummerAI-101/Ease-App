package com.healthdiary.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.healthdiary.app.R

internal enum class WallpaperPreset(val title: String, private val key: String, private val artwork: Int) {
    GLASSHOUSE("晨光花房", "morning", R.drawable.wallpaper_glasshouse),
    COLLAGE("薄荷拼贴", "dunes", R.drawable.wallpaper_mint_collage),
    MOON_ISLE("月夜浮岛", "twilight", R.drawable.wallpaper_moon_isle),
    TIDAL_GLASS("潮汐玻璃", "tide", R.drawable.wallpaper_tidal_glass);

    val selection: String get() = "preset://$key"

    fun decode(context: Context, preview: Boolean): Bitmap? =
        BitmapFactory.decodeResource(context.resources, artwork, BitmapFactory.Options().apply {
            inSampleSize = if (preview) 2 else 1
            inScaled = false
        })

    companion object {
        fun forSelection(value: String): WallpaperPreset? = entries.firstOrNull { it.selection == value }
    }
}
