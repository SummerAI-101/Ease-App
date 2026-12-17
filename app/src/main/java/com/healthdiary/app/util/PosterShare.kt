package com.healthdiary.app.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.util.Log
import androidx.core.content.FileProvider
import java.io.File

/**
 * 海报分享：把渲染好的位图写入 cacheDir/posters 并用 FileProvider 共享，
 * 调起系统分享面板（ACTION_SEND）。只做分享，不写入系统相册。
 */
object PosterShare {

    /** 分享位图；失败返回 false（调用方可给 UI 提示），成功 true */
    fun share(context: Context, bitmap: Bitmap, namePrefix: String): Boolean {
        val file = writeToCache(context, bitmap, namePrefix) ?: return false
        return shareCached(context, file)
    }

    /**
     * 把已经落盘的位图分享出去（只做 FileProvider + chooser）。
     *
     * 拆出来的理由：[share] 把「PNG 压缩写盘」和「startActivity」捆在一起，
     * 而压缩是大头（小票量级的图有几十 MB），压在主线程上会卡。
     * 需要「IO 里写文件 → 主线程只发 Intent」的调用方（消费小票导出）走这个。
     */
    fun shareCached(context: Context, file: File): Boolean {
        return try {
            val uri = FileProvider.getUriForFile(
                context, "${context.packageName}.fileprovider", file
            )
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(send, "分享海报")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
            true
        } catch (t: Throwable) {
            Log.e("EasePoster", "分享失败", t)
            false
        }
    }

    /**
     * 压缩成 PNG 写进 `cacheDir/posters`（`file_paths.xml` 里已配好这个目录）。
     *
     * ⚠️ **耗时操作，必须在 IO 线程调用。**
     */
    fun writeToCache(context: Context, bitmap: Bitmap, namePrefix: String): File? {
        return try {
            val dir = File(context.cacheDir, "posters").apply { mkdirs() }
            val file = File(dir, "${namePrefix}_${DateUtils.nowMillis()}.png")
            file.outputStream().use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
            file
        } catch (t: Throwable) {
            Log.e("EasePoster", "海报写入缓存失败", t)
            null
        }
    }
}
