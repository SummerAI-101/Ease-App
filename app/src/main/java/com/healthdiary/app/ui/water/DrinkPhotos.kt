package com.healthdiary.app.ui.water

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal data class DrinkPhoto(val image: ImageBitmap, val origin: IntOffset, val size: IntSize)

/** Shared thumbnails and pour sprites. Decode once off the UI thread; keep all ten in memory. */
internal object DrinkPhotos {
    private val cache = object : LruCache<String, DrinkPhoto>(12 * 1024 * 1024) {
        override fun sizeOf(key: String, value: DrinkPhoto) = value.image.width * value.image.height * 4
    }
    private val decodeLock = Mutex()
    fun peek(asset: String) = cache.get(asset)

    suspend fun load(context: Context, preset: DrinkPreset): DrinkPhoto? = withContext(Dispatchers.IO) {
        cache.get(preset.asset) ?: decodeLock.withLock {
            cache.get(preset.asset) ?: runCatching {
                val bitmap = context.assets.open("drinks/${preset.asset}.webp").use {
                    BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 4 })
                } ?: return@withLock null
                val pixels = IntArray(bitmap.width * bitmap.height)
                bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                var left = bitmap.width; var top = bitmap.height; var right = -1; var bottom = -1
                pixels.forEachIndexed { i, color ->
                    if ((color ushr 24) > 128) {
                        val x = i % bitmap.width; val y = i / bitmap.width
                        left = minOf(left, x); top = minOf(top, y)
                        right = maxOf(right, x); bottom = maxOf(bottom, y)
                    }
                }
                if (right < left) { left = 0; top = 0; right = bitmap.width - 1; bottom = bitmap.height - 1 }
                left = (left - 1).coerceAtLeast(0); top = (top - 1).coerceAtLeast(0)
                right = (right + 1).coerceAtMost(bitmap.width - 1); bottom = (bottom + 1).coerceAtMost(bitmap.height - 1)
                bitmap.prepareToDraw()
                DrinkPhoto(bitmap.asImageBitmap(), IntOffset(left, top), IntSize(right-left+1, bottom-top+1))
            }.getOrNull()?.also { cache.put(preset.asset, it) }
        }
    }
}

@Composable
internal fun rememberDrinkPhoto(name: String): State<DrinkPhoto?> {
    val preset = drinkPreset(name)
    val context = LocalContext.current
    // Key the state itself: switching drinks must never show the previous photo while decoding.
    val state = remember(preset?.asset) { mutableStateOf(preset?.let { DrinkPhotos.peek(it.asset) }) }
    LaunchedEffect(preset?.asset) { state.value = preset?.let { DrinkPhotos.load(context, it) } }
    return state
}
