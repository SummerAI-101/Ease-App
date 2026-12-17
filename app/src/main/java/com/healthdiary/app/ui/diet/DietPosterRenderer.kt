package com.healthdiary.app.ui.diet

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import com.healthdiary.app.util.DateUtils
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Capture the Compose preview and save a single share image to the gallery. */
object DietPosterRenderer {

    /** 保存出来的图宽。和分享卡片一致：1080px 够微信朋友圈，又不至于几十兆 */
    const val OUT_WIDTH = 1080
    private const val TILE_HEIGHT = 2048
    private const val MAX_OUTPUT_PIXELS = 16_000_000.0

    /** Rasterize in strips to stay within GPU readback limits and encode one continuous bitmap. */
    internal suspend fun capture(
        source: GraphicsLayer, tile: GraphicsLayer, density: Density, direction: LayoutDirection
    ): Bitmap {
        val size = source.size
        require(size.width > 0 && size.height > 0)
        val ratio = size.height.toDouble() / size.width
        val width = minOf(OUT_WIDTH, sqrt(MAX_OUTPUT_PIXELS / ratio).toInt()).coerceAtLeast(1)
        val height = (width * ratio).roundToInt().coerceAtLeast(1)
        val zoom = width.toFloat() / size.width
        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(output)
            for (top in 0 until height step TILE_HEIGHT) {
                tile.record(density, direction, IntSize(width, minOf(TILE_HEIGHT, height - top))) {
                    translate(top = -top.toFloat()) {
                        scale(zoom, zoom, pivot = androidx.compose.ui.geometry.Offset.Zero) {
                            drawLayer(source)
                        }
                    }
                }
                val captured = tile.toImageBitmap().asAndroidBitmap()
                val readable = if (captured.config == Bitmap.Config.HARDWARE) {
                    checkNotNull(captured.copy(Bitmap.Config.ARGB_8888, false))
                } else captured
                try {
                    canvas.drawBitmap(readable, 0f, top.toFloat(), null)
                } finally {
                    readable.recycle()
                    if (captured !== readable) captured.recycle()
                }
            }
            return output
        } catch (failure: Throwable) {
            output.recycle()
            throw failure
        }
    }

    /**
     * 保存到相册。**返回 true 只代表系统真的写成功了** ——
     * 失败一律 false，调用方据此提示，不能提前说「已保存」。
     *
     * ⚠️ 这个函数**只在用户按了「保存到相册」时才会被调用**。
     * 进预览页、切背景、按系统分享都不写相册（分享走 `PosterShare`，只写 cacheDir）。
     *
     * 存进 `Pictures/Ease`：API 29+ 走 MediaStore 不要权限；26~28 写公共目录并补一次媒体扫描。
     * 文件名带日期与时刻，**不覆盖相册里已有的任何图**（含用户原来那张系统截图）。
     */
    fun saveToGallery(ctx: Context, bmp: Bitmap, date: String): Boolean {
        // ⚠️ 块体 + `return`，不能写成 `= try { … }` 表达式体：
        // 里面那条「目录建不出来」的 `return false` 在表达式体函数里是编译错误。
        return try {
            val name = "Ease饮食海报-${DateUtils.display(date)}-${stamp()}.png"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, name)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Ease")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = ctx.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
                var saved = false
                try {
                    val written = resolver.openOutputStream(uri)?.use {
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
                    } == true
                    if (written) {
                        val ready = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
                        saved = resolver.update(uri, ready, null, null) > 0
                    }
                    saved
                } finally {
                    if (!saved) resolver.delete(uri, null, null)
                }
            } else {
                @Suppress("DEPRECATION")
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Ease"
                )
                if (!dir.exists() && !dir.mkdirs()) return false
                val file = File(dir, name)
                val written = FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                if (!written) {
                    file.delete()
                    return false
                }
                MediaScannerConnection.scanFile(ctx, arrayOf(file.absolutePath), arrayOf("image/png"), null)
                true
            }
        } catch (t: Throwable) {
            Log.e("EaseDietPoster", "写入相册失败", t)
            false
        }
    }

    /** 文件名里的时刻。同一秒内重复保存也只写一张（调用方另有去抖） */
    private fun stamp(): String =
        java.text.SimpleDateFormat("HHmmss", java.util.Locale.CHINA).format(java.util.Date())
}
