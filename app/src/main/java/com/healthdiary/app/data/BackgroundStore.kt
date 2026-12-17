package com.healthdiary.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.File

/**
 * 自定义背景图存储：复制到应用内部目录（原样复制，不压缩不降分辨率），仅保存在本机。
 * 一个实例对应一个背景槽位（默认「全局背景」，可指定文件名创建独立的头像槽位）。
 */
class BackgroundStore(
    private val context: Context,
    private val fileName: String = "bg_custom"
) {

    private val imageFile: File get() = File(context.filesDir, fileName)

    val path: String get() = imageFile.absolutePath
    fun exists(): Boolean = imageFile.exists()

    /** 将相册图片原样复制到内部存储（不做任何压缩/重编码），成功返回 true */
    fun save(uri: Uri): Boolean {
        var temporary: File? = null
        return try {
            val pending = File.createTempFile("$fileName-", ".pending", context.filesDir).also { temporary = it }
            val copied = context.contentResolver.openInputStream(uri)?.use { input ->
                pending.outputStream().use { output -> input.copyTo(output) }
            } ?: return false
            if (copied <= 0) return false
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(pending.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false
            java.nio.file.Files.move(pending.toPath(), imageFile.toPath(),
                java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            true
        } catch (_: Exception) {
            false
        } finally {
            temporary?.delete()
        }
    }

    fun delete() {
        if (imageFile.exists()) imageFile.delete()
    }

    /** 保存裁剪/处理后的位图到该槽位（PNG），成功返回 true（供头像裁剪使用） */
    fun saveBitmap(bmp: Bitmap): Boolean {
        var temporary: File? = null
        return try {
            val pending = File.createTempFile("$fileName-", ".pending", context.filesDir).also { temporary = it }
            if (!pending.outputStream().use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }) return false
            java.nio.file.Files.move(pending.toPath(), imageFile.toPath(),
                java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            true
        } catch (_: Exception) {
            false
        } finally {
            temporary?.delete()
        }
    }

    /** 全分辨率解码背景图（仅在总像素超安全上限时按需缩小以避免 OOM），保留原图画质 */
    fun decode(maxPixels: Long = MAX_PIXELS): Bitmap? {
        if (!imageFile.exists()) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(imageFile.absolutePath, bounds)
            var sample = 1
            while (bounds.outWidth.toLong() * bounds.outHeight / (sample * sample) > maxPixels.coerceAtLeast(1L)) sample *= 2
            BitmapFactory.decodeFile(
                imageFile.absolutePath,
                BitmapFactory.Options().apply { inSampleSize = sample }
            )?.let(::orient)
        } catch (_: Exception) {
            null
        }
    }

    /** 预览用缩略图（限制边长，仅用于设置页小预览） */
    fun decodePreview(maxDim: Int = 480): Bitmap? {
        if (!imageFile.exists()) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(imageFile.absolutePath, bounds)
            var sample = 1
            while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) sample *= 2
            BitmapFactory.decodeFile(
                imageFile.absolutePath,
                BitmapFactory.Options().apply { inSampleSize = sample }
            )?.let(::orient)
        } catch (_: Exception) {
            null
        }
    }

    internal fun decodeSelection(selection: String, preview: Boolean = false): Bitmap? {
        WallpaperPreset.forSelection(selection)?.let { return it.decode(context, preview) }
        return if (selection.isBlank()) null else if (preview) decodePreview() else decode(maxPixels = 3_000_000L)
    }

    private fun orient(bitmap: Bitmap): Bitmap {
        val exif = runCatching { ExifInterface(imageFile.absolutePath) }.getOrNull() ?: return bitmap
        if (exif.rotationDegrees == 0 && !exif.isFlipped) return bitmap
        val matrix = Matrix().apply {
            if (exif.isFlipped) postScale(-1f, 1f)
            postRotate(exif.rotationDegrees.toFloat())
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true).also {
            if (it !== bitmap) bitmap.recycle()
        }
    }

    private companion object {
        // 约 16.7MP（≈4096×4096）：正常手机照片全分辨率解码，超大图仅按需缩小
        const val MAX_PIXELS = 16_700_000L
    }
}
