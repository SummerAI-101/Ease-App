package com.healthdiary.app.ui.collage

import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap

/** Warmed while the source poster remains visible, then reused by the editor's first frame. */
object PosterImageCache {
    private val cache=object: LruCache<String,ImageBitmap>(32*1024*1024) {
        override fun sizeOf(key: String,value: ImageBitmap)=value.width*value.height*4
    }
    fun get(path: String): ImageBitmap?=cache.get(path)
    fun put(path: String,image: ImageBitmap) { cache.put(path,image) }
}
