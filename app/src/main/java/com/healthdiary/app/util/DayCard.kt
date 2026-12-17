package com.healthdiary.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.healthdiary.app.data.CutoutPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 拍照识别确认时生成的“识别贴纸”：与拍照贴纸用同一渲染（StickerArt.renderSticker），
 * 样式完全一致——透明底食物主体 + 柔和阴影 + 名称与热量。
 * 存到 filesDir/stickers/daycard_cut_<date>_<时间戳>.png，供饮食记录缩略 / 餐食日记 / 今日拼贴选用。
 * **一次识别一个文件**：同名会被 StickerArt.savePng 直接截断覆盖，所以文件名必须唯一。
 *
 * 抠图走 [Cutout] 统一入口（本地模型优先，配置了云端时依次尝试）；
 * 全部途径都失败时返回 null，由调用方回退原图缩略。
 */
object DayCard {

    /** 返回贴纸 PNG 路径；抠图失败等异常返回 null（由调用方回退原图缩略） */
    suspend fun renderCutoutSticker(
        context: Context,
        date: String,
        name: String,
        totalKcal: Float,
        jpegBytes: ByteArray?,
        cutoutPrefs: CutoutPrefs
    ): String? = withContext(Dispatchers.IO) {
        try {
            val bmp = jpegBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) } ?: return@withContext null
            val cutout = Cutout.run(context, bmp, cutoutPrefs)?.bitmap
                ?: run { bmp.recycle(); return@withContext null }
            bmp.recycle()
            // **识别贴纸不要文字**：食物 + 白边本身就是一张完整的贴纸。
            // 菜名和热量在饮食记录、日历格旁边都已经有了；印在图上会把食物挤小一截，
            // 而这张图最常出现在 128px 的日历缩略图里，那点字缩完只剩一团灰。
            val sticker = StickerArt.renderThumb(cutout)
            cutout.recycle()
            // 文件名必须带时间戳：同一天可以识别多次，只带 date 会让第二次识别覆盖第一个文件，
            // 而当天所有 food_record.imagePath 都指向这个路径 → 餐食日记里旧贴纸被集体换掉。
            StickerArt.savePng(
                context, sticker, "stickers",
                "daycard_cut_${date}_${System.currentTimeMillis()}.png"
            )
        } catch (_: Exception) {
            null
        }
    }
}
