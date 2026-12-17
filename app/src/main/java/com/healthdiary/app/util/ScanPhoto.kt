package com.healthdiary.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.ByteArrayInputStream
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private const val MAX_DIM = 900           // 送 AI 识别图的长边上限（更小更快，识别仍够用）
private const val MAX_DIM_FINE = 1600     // 精细识别：多菜/小碟/标签字小时用，代价是更慢更贵
internal const val CUTOUT_MASTER_DIM = 2400
private const val THUMB_DIM = 360         // 存到 filesDir 的缩略图长边
private const val JPEG_QUALITY_AI = 82
private const val JPEG_QUALITY_FINE = 88  // 精细模式同时也提画质，否则放大分辨率收益有限
private const val JPEG_QUALITY_THUMB = 80

/** Sharp master for cutout; independently compressed JPEG for AI; a small transient preview file. */
data class PreparedPhoto(
    val preview: ImageBitmap,
    val jpegBytes: ByteArray,
    val thumbPath: String            // Transient thumbnail; never a fallback for the saved sticker.
)

/**
 * Decode an oriented master up to 2400px once. Only the AI upload is reduced to
 * 900/1600px; segmentation and PNG export retain the photographed detail.
 */
object ScanPhoto {

    /**
     * 读取 URI（拍照 FileProvider / 相册内容 URI 均可）并准备识别用图片。
     * @param fineDetail true = 精细识别（长边 1600 / 画质 88）。
     *        识别准确率对分辨率很敏感——多菜、小碟、包装标签字小时，900 会明显掉点；
     *        代价是上传更大、模型更慢，所以做成用户可选的开关而不是默认。
     * @return null 表示解码失败（URI 无效或格式不支持）
     */
    suspend fun prepare(context: Context, uri: Uri, fineDetail: Boolean = false,
                        onDecoded: suspend (ImageBitmap) -> Unit = {}): PreparedPhoto? =
        withContext(Dispatchers.IO) {
            try {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: return@withContext null
                val maxDim = if (fineDetail) MAX_DIM_FINE else MAX_DIM
                // Keep a sharp master for segmentation and export. Upload size is independent.
                val decoded = decodeSampled(bytes, CUTOUT_MASTER_DIM) ?: return@withContext null
                val bmp = orient(decoded, bytes)
                onDecoded(bmp.asImageBitmap())
                val upload = resizeDown(bmp, maxDim)
                val jpeg = try { encodeJpeg(upload, if (fineDetail) JPEG_QUALITY_FINE else JPEG_QUALITY_AI) }
                    finally { if (upload !== bmp) upload.recycle() }
                val thumbPath = writeThumb(context, bmp)
                PreparedPhoto(preview = bmp.asImageBitmap(), jpegBytes = jpeg, thumbPath = thumbPath)
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
        }

    suspend fun prepareDocumentJpeg(context: Context, uri: Uri, maxDimension: Int = CUTOUT_MASTER_DIM): ByteArray? =
        withContext(Dispatchers.IO) {
            val limit = 24 * 1024 * 1024
            val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var size = input.read(buffer)
                while (size != -1) {
                    require(output.size() + size <= limit) { "照片超过 24 MB，请裁剪后重试" }
                    output.write(buffer, 0, size)
                    size = input.read(buffer)
                }
                output.toByteArray()
            } ?: return@withContext null
            val decoded = decodeSampled(bytes, maxDimension) ?: return@withContext null
            val oriented = orient(decoded, bytes)
            try { encodeJpeg(oriented, JPEG_QUALITY_FINE) } finally { oriented.recycle() }
        }

    private fun decodeSampled(bytes: ByteArray, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        // Do not undershoot the target (e.g. a 2500px photo must not become 1250px).
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxDim) sample *= 2
        val bmp = BitmapFactory.decodeByteArray(
            bytes, 0, bytes.size,
            BitmapFactory.Options().apply { inSampleSize = sample }
        ) ?: return null

        val scaled = resizeDown(bmp, maxDim)
        if (scaled !== bmp) bmp.recycle()
        return scaled
    }

    private fun resizeDown(bmp: Bitmap, maxDim: Int): Bitmap {
        val w = bmp.width; val h = bmp.height
        val scale = min(1f, maxDim.toFloat() / max(w, h))
        return if (scale < 1f) {
            Bitmap.createScaledBitmap(bmp, (w * scale).roundToInt(), (h * scale).roundToInt(), true)
        } else {
            bmp
        }
    }

    private fun orient(src: Bitmap, bytes: ByteArray): Bitmap {
        val orientation = runCatching { ExifInterface(ByteArrayInputStream(bytes))
            .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }.getOrDefault(1)
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.setScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { matrix.setRotate(90f); matrix.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> { matrix.setRotate(270f); matrix.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(270f)
            else -> return src
        }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true).also { if (it !== src) src.recycle() }
    }

    private fun encodeJpeg(bmp: Bitmap, quality: Int): ByteArray {
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, quality, out)
        return out.toByteArray()
    }

    private fun writeThumb(context: Context, src: Bitmap): String {
        val dir = File(context.filesDir, "foodscan_thumbs").apply { mkdirs() }
        val file = File(dir, "scan_${System.currentTimeMillis()}.jpg")

        val w = src.width
        val h = src.height
        val scale = min(1f, THUMB_DIM.toFloat() / max(w, h))
        val thumb = if (scale < 1f) {
            Bitmap.createScaledBitmap(src, (w * scale).roundToInt(), (h * scale).roundToInt(), true)
        } else {
            src
        }
        file.outputStream().use { fos ->
            thumb.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY_THUMB, fos)
        }
        if (thumb !== src) thumb.recycle()
        return file.absolutePath
    }
}
