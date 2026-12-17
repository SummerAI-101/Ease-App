package com.healthdiary.app.util

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import com.healthdiary.app.ui.expenses.LineCounter
import com.healthdiary.app.ui.expenses.ReceiptData
import com.healthdiary.app.ui.expenses.ReceiptLayout
import com.healthdiary.app.ui.expenses.ReceiptMetrics
import com.healthdiary.app.ui.expenses.estimateReceiptHeightDp
import com.healthdiary.app.ui.expenses.receiptTotalLines
import kotlin.math.ceil
import kotlin.math.min

/** 目标分辨率倍数：360dp 的小票在这个倍数下正好 720px 宽 */
private const val SCALE_MAX = 2f

/** 缩放比例的下限。再小字就看不清了，宁可截断明细 */
private const val SCALE_MIN = 0.5f

/**
 * 单张位图的高度上限。
 *
 * 8000 是用户给的数；留一档余量按 [SAFE_PX] 走，别贴着上限。
 * 高度乘宽度就是内存：720 × 7200 × 4B ≈ 20MB，一次性的，能接受。
 */
private const val SAFE_PX = 7200f

/** 存相册时的目录：`Pictures/HealthDiary`，和「餐食贴纸」「今日拼贴」同一个 */
private const val GALLERY_DIR = "HealthDiary"

/**
 * 渲染方案：用多大密度画、明细最多画几条。
 *
 * @param density 传给 `LocalDensity` 的值。**同时是缩放倍数** —— 360dp × density = 位图宽度(px)
 * @param detailLimit 明细实际画多少条，超出的部分由小票自己补一行「…还有 N 笔」
 */
data class ReceiptPlan(val density: Float, val detailLimit: Int)

/**
 * 决定怎么渲染这张小票。
 *
 * 顺序是：先按「明细全画」估总高 → 高度不够就降缩放 → 降到 [SCALE_MIN] 还超才砍明细。
 * **降缩放优先于砍明细**：图小一点还能看清，少几条明细就是真的少信息了。
 *
 * 纯函数，可以单测（[estimateReceiptHeightDp] 与布局共用 `ReceiptMetrics`，所以估算是准的）。
 */
fun planReceiptRender(
    data: ReceiptData,
    expanded: Boolean,
    counter: LineCounter,
    layout: ReceiptLayout = ReceiptLayout.CLASSIC
): ReceiptPlan {
    var limit = receiptTotalLines(data)

    while (true) {
        val dp = estimateReceiptHeightDp(data, expanded, limit, counter, layout)
        if (dp <= 0f) return ReceiptPlan(SCALE_MAX, limit)

        val density = min(SCALE_MAX, SAFE_PX / dp)
        if (density >= SCALE_MIN) return ReceiptPlan(density, limit)

        // 已压到最小密度仍超：砍掉超出部分对应的明细条数。
        // 至少砍 1 条保证收敛（估高的零头可能小于一行高）。
        if (limit <= 0) {
            // 明细已经一条不剩还超 —— 只可能是分类多到离谱。
            // 这时候不再砍（砍下去小票就没内容了），按最小密度出图并记一笔日志。
            Log.w("EaseReceipt", "小票在最小缩放下仍超过 ${SAFE_PX.toInt()}px，按最小缩放出图")
            return ReceiptPlan(SCALE_MIN, 0)
        }

        // 按「一行」为步长砍（一笔至少占一行）：步长比一行高更细，砍过头的情况更少。
        // 循环里有 coerceAtLeast(1)，所以一定收敛
        val overDp = dp - SAFE_PX / SCALE_MIN
        val cut = ceil(overDp / (SCALE_MIN * ReceiptMetrics.LineH.value)).toInt().coerceAtLeast(1)
        limit = (limit - cut).coerceAtLeast(0)
    }
}

/**
 * 把位图写进系统相册。
 *
 * ⚠️ **耗时操作，必须在 IO 线程调用** —— `bitmap.compress` 是这里最慢的一步，
 * 小票量级的图压缩起来是几十 MB 的活。
 *
 * 和项目里另外两处导出（`StickerScreen.doSave` / `CollageScreen.exportCollage`）的区别：
 * 那两处没有 `IS_PENDING`，写完之前相册里能看到半张图；这里补上了。
 * 写失败会把条目删掉，不在相册里留垃圾。
 *
 * @return 成功 true。文件名形如 `Ease_小票_2026-09.png`
 */
fun saveReceiptToGallery(context: Context, bitmap: Bitmap, filenameTag: String, filePrefix: String = "Ease_小票"): Boolean {
    val resolver = context.contentResolver
    val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    val isQ = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "${filePrefix}_$filenameTag.png")
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        // API 28 及以下这个列会被忽略（老系统走 WRITE_EXTERNAL_STORAGE，落到 Pictures/ 根）
        put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/" + GALLERY_DIR)
        if (isQ) put(MediaStore.Images.Media.IS_PENDING, 1)
    }

    val uri = try {
        resolver.insert(collection, values)
    } catch (t: Throwable) {
        Log.e("EaseReceipt", "相册条目创建失败", t)
        null
    } ?: return false

    val ok = try {
        resolver.openOutputStream(uri)?.use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        } != null
    } catch (t: Throwable) {
        Log.e("EaseReceipt", "小票写相册失败", t)
        false
    }

    if (!ok) {
        // 半张图别留在相册里
        runCatching { resolver.delete(uri, null, null) }
        return false
    }

    if (isQ) {
        runCatching {
            resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
        }
    }
    return true
}
