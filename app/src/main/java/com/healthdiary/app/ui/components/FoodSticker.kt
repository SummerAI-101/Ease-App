package com.healthdiary.app.ui.components

import com.healthdiary.app.ui.icons.EaseIcons

import android.content.Context
import android.util.LruCache
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.healthdiary.app.HealthDiaryApp
import com.healthdiary.app.util.FoodStickers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// A fast fling can introduce many images at once. Keep image decoding bounded.
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
private val stickerDispatcher = Dispatchers.IO.limitedParallelism(2)

/** 优先显示照片或专属贴纸，缺图时显示食物分类图标。 */
@Composable
fun FoodSticker(
    path: String?,
    seed: Long,
    maxWidth: Dp,
    maxHeight: Dp,
    modifier: Modifier = Modifier,
    tallMaxHeight: Dp = maxHeight,
    foodName: String? = null,
    category: String? = null
) {
    val fallbackAsset = remember(foodName) { FoodStickers.explicitAsset(foodName) }
    val iconSize = minOf(maxWidth, maxHeight, 36.dp)
    if (path.isNullOrBlank() && fallbackAsset == null) {
        FoodStickerCategoryIcon(foodName, category, iconSize, modifier)
        return
    }

    val density = LocalDensity.current
    val context = LocalContext.current
    val dim = with(density) {
        (maxOf(maxWidth, maxHeight, tallMaxHeight).toPx() * 2f).toInt()
    }.coerceIn(128, 640)
    var ready by remember(path, fallbackAsset, dim, maxWidth, maxHeight, tallMaxHeight, density.density) {
        mutableStateOf(StickerImageCache.cachedRender(path, fallbackAsset, dim,
            maxWidth.value, maxHeight.value, tallMaxHeight.value, density.density))
    }
    var unavailable by remember(path, fallbackAsset, dim) { mutableStateOf(false) }

    LaunchedEffect(path, fallbackAsset, dim, maxWidth, maxHeight, tallMaxHeight, density.density) {
        // Rows returning into view can draw a cached image in their first frame.
        if (ready != null) return@LaunchedEffect
        // 解码分辨率跟着显示尺寸走：日历格里 64px 够了，食物本大图要 320px。
        // 统一按 720px 解的话，一屏月历 42 格就是 42 张 720px 位图，白白吃内存。
        ready = withContext(stickerDispatcher) {
            val loaded = loadFoodStickerSubject(context, path, fallbackAsset, dim)
                ?: return@withContext null
            StickerImageCache.render(
                subject = loaded.bitmap,
                isCutout = loaded.isCutout,
                availWidthDp = maxWidth.value,
                availHeightDp = maxHeight.value,
                tallAvailHeightDp = tallMaxHeight.value,
                density = density.density
            )
        }
        unavailable = ready == null
    }

    val rendered = ready
    if (rendered == null && unavailable) {
        FoodStickerCategoryIcon(foodName, category, iconSize, modifier)
    }
    rendered?.let { r ->
        Box(modifier.size(r.width, r.height)) {
            Image(
                bitmap = r.image,
                contentDescription = foodName?.let { "$it 示意图" },
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(r.width, r.height)
                    // 同一条记录角度固定：seed 传的是记录 id，所以刷新、翻页、重进
                    // 都是同一个角度。用随机数会让列表每重组一次就抖一下。
                    .graphicsLayer { rotationZ = stickerAngle(seed) }
            )
        }
    }
}

@Composable
private fun FoodStickerCategoryIcon(foodName: String?, category: String?, size: Dp, modifier: Modifier) {
    if (foodName.isNullOrBlank() && category.isNullOrBlank()) return
    val knownCategory = category?.takeIf { it.isNotBlank() }
    val app = LocalContext.current.applicationContext as? HealthDiaryApp
    var matchedCategory by remember(foodName, app) { mutableStateOf<String?>(null) }
    if (knownCategory == null && !foodName.isNullOrBlank() && app?.packageTrusted == true) {
        LaunchedEffect(foodName, app) {
            val container = app.container
            matchedCategory = container.repository.foodDao.findByName(foodName)?.category
                ?: container.nutritionDb.lookup(foodName)?.category
        }
    }
    val displayedCategory = knownCategory ?: matchedCategory ?: "其他"
    IconBadge(
        icon = FoodCategoryVisuals.icon(displayedCategory),
        accent = FoodCategoryVisuals.color(displayedCategory),
        modifier = modifier,
        size = size,
        corner = size / 3,
        iconSize = size * .56f
    )
}

/**
 * 同上，但图已经在内存里（拍照识别确认页顶部那张预览，还没落盘成记录）。
 *
 * [seed] 一般传 0：预览还没有「记录编号」可言，正着摆最像"刚抠好的贴纸"。
 */
@Composable
fun FoodStickerFromBitmap(
    bitmap: Bitmap?,
    seed: Long,
    maxWidth: Dp,
    maxHeight: Dp,
    modifier: Modifier = Modifier,
    tallMaxHeight: Dp = maxHeight,
    isCutout: Boolean = true
) {
    if (bitmap == null) {
        FoodStickerPlaceholder(modifier)
        return
    }
    val density = LocalDensity.current
    val key = remember(bitmap) { "bmp@${System.identityHashCode(bitmap)}" }
    var ready by remember(key) { mutableStateOf<StickerRender?>(null) }

    LaunchedEffect(key, maxWidth, maxHeight, tallMaxHeight, isCutout, density.density) {
        ready = null
        ready = withContext(stickerDispatcher) {
            val subject = StickerImageCache.subjectOfBitmap(key, bitmap) ?: return@withContext null
            StickerImageCache.render(
                subject = subject,
                isCutout = isCutout,
                availWidthDp = maxWidth.value,
                availHeightDp = maxHeight.value,
                tallAvailHeightDp = tallMaxHeight.value,
                density = density.density
            )
        }
    }

    ready?.let { r ->
        Box(modifier.size(r.width, r.height)) {
            Image(
                bitmap = r.image,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(r.width, r.height)
                    .graphicsLayer { rotationZ = stickerAngle(seed) }
            )
        }
    }
}

/**
 * 「这条记录没有图」的样子：一颗**无背景**的淡色线性餐具图标。
 *
 * 刻意不给它铺底板 —— 底板会让它看起来像"另一张贴纸"，而它想表达的是「这里没有图」。
 */
@Composable
fun FoodStickerPlaceholder(modifier: Modifier = Modifier, size: Dp = 24.dp) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Icon(
            EaseIcons.Restaurant,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(size)
        )
    }
}

// ----------------------------------------------------------------------
// 角度
// ----------------------------------------------------------------------

/**
 * 轻微旋转的候选角度。
 *
 * 刻意全是小角度、且**不对称**（负的比正的多一点）：对称集合看起来像"程序生成的花纹"，
 * 不对称的才像随手贴上去的。
 */
private val STICKER_ANGLES = floatArrayOf(-4f, -2f, 0f, 2f, 3f)

/** 由记录编号取固定角度。同一个 [seed] 永远得到同一个角度 */
fun stickerAngle(seed: Long): Float {
    val n = STICKER_ANGLES.size
    val i = ((seed % n) + n) % n
    return STICKER_ANGLES[i.toInt()]
}

// ----------------------------------------------------------------------
// 形态判定
// ----------------------------------------------------------------------

/**
 * 路径是不是抠图贴纸。
 *
 * 判据是**扩展名**而不是"文件存不存在"：抠图链路（`StickerArt.savePng`、
 * `StickerScreen.saveStickerFile`、`DayCard.renderCutoutSticker`）一律写透明 PNG；
 * 唯一会写进 `food_record.imagePath` 的非抠图，是 `ScanPhoto.writeThumb` 的原图缩略，
 * 一律 `.jpg`。不用改任何数据结构就能把两者分开。
 */
fun isCutout(path: String): Boolean = path.endsWith(".png", ignoreCase = true)

/**
 * 给 Canvas 手绘链路（日历导出）用的：取一张**已裁掉透明留白**的贴纸位图。
 *
 * 导出那条路拿不到 Composable，只能自己 `drawBitmap`。以前它直接把原图塞进一个正方形
 * 目标矩形（`drawBitmap(bmp, null, RectF(bx, by, bx+sw, by+sw), null)`）——
 * 四边透明留白一起被拉伸，食物因此缩在中间一小块。这里给它同一份裁剪结果，
 * 由调用方按真实比例算目标矩形。
 *
 * **必须在 IO 线程调用**。
 */
fun foodStickerTrimmed(
    context: Context,
    path: String?,
    foodName: String?,
    maxDim: Int
): Bitmap? = loadFoodStickerSubject(context, path, FoodStickers.explicitAsset(foodName), maxDim)?.bitmap

private data class FoodStickerSubject(val bitmap: Bitmap, val isCutout: Boolean)

/** 页面和导出共用照片与专用贴纸。须在 IO 线程调用。 */
private fun loadFoodStickerSubject(
    context: Context,
    path: String?,
    asset: String?,
    maxDim: Int
): FoodStickerSubject? {
    if (!path.isNullOrBlank()) {
        StickerImageCache.subject(path, maxDim)?.let { return FoodStickerSubject(it, isCutout(path)) }
    }
    return asset?.let { StickerImageCache.subjectFromAsset(context, it, maxDim) }
        ?.let { FoodStickerSubject(it, true) }
}

internal fun savedCollageFoodSticker(context: Context, foodName: String, dim: Int): Bitmap =
    StickerImageCache.visualSubject(context, foodName, null, dim)

/** 渲染好的贴纸：一张位图 + 它该占的尺寸 */
private class StickerRender(val image: ImageBitmap, val width: Dp, val height: Dp)

/** 缓存裁好的原图和按显示规格缩放后的贴纸。 */
private object StickerImageCache {

    // 按字节逐个淘汰，避免旧缓存满额时全部清空，滚动一屏就重新解码整批图片。
    private val cacheBytes = (Runtime.getRuntime().maxMemory() / 16)
        .coerceIn(4L * 1024 * 1024, 24L * 1024 * 1024).toInt()
    private fun bitmapCache() = object : LruCache<String, Bitmap>(cacheBytes) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }

    /** 细长主体的判定阈值（高 / 宽）。杯子瓶子在 1.35 以上，餐盘菜碟远低于它 */
    private const val TALL_RATIO = 1.35f

    /** 相片样式的白边与圆角 */
    private const val PHOTO_BORDER_DP = 3f
    private const val PHOTO_RADIUS_DP = 6f

    private val subjects = bitmapCache()
    private val composites = bitmapCache()

    /** Memory lookups only: safe during composition, without decoding or drawing. */
    fun cachedRender(path: String?, asset: String?, dim: Int, width: Float, height: Float,
        tallHeight: Float, density: Float): StickerRender? {
        val photo = path?.let { subjects.get("$it@$dim") }
        // A cached fallback must never replace a real photo that has not loaded yet.
        if (!path.isNullOrBlank() && photo == null) return null
        val subject = photo ?: asset?.let { subjects.get("asset:$it@$dim") } ?: return null
        return render(subject, if (photo != null) isCutout(path!!) else true,
            width, height, tallHeight, density, cachedOnly = true)
    }

    /** 取一张**已裁掉透明留白**的主体图。必须在 IO 线程调用 */
    fun subject(path: String, dim: Int): Bitmap? {
        if (path.isBlank()) return null
        val key = "$path@$dim"
        subjects.get(key)?.let { return it }
        val raw = decode(path, dim) ?: return null
        val trimmed = trimTransparent(raw)
        subjects.put(key, trimmed)
        return trimmed
    }

    /**
     * 同上，但源图是打包进 assets 的内置插画。
     *
     * 和文件那条路的唯一区别是**从哪读**：读进来之后的裁剪、缩放、缓存完全共用一套 ——
     * 所以内置插画和用户拍出来的贴纸在页面上是同一个视觉规格，不是两种东西。
     *
     * 资源不存在时返回 null（调用方回退到无图占位），**不抛异常**：
     * 素材被误删不该让整个饮食页崩掉。**必须在 IO 线程调用**。
     */
    fun subjectFromAsset(context: Context, assetPath: String, dim: Int): Bitmap? {
        val key = "asset:$assetPath@$dim"
        subjects.get(key)?.let { return it }
        // 两种后缀都试：打包进 assets 的是透明 WebP，
        // 但设计同学往 assets 里直接丢一张 PNG 也应该能用，不该逼人先转格式。
        val raw = openAsset(context, assetPath, dim)
            ?: openAsset(context, swapImageExt(assetPath), dim)
            ?: return null

        // ⚠️ **内置素材不做 [trimTransparent]**。
        // 内置素材已经是成品：四周的透明留白在离线流水线里按 alpha>0
        // 精确裁过一遍了，这里再裁一次是多余的；而阈值 4 的裁剪会把 alpha 1~3 的
        // 半透明边缘一起切掉 —— 那正是「自动裁剪把食物边缘削掉」的成因。
        // **用户拍的照片才走裁剪**（那条路的抠图不保证边界干净）。
        subjects.put(key, raw)
        return raw
    }

    fun visualSubject(context: Context, foodName: String?, category: String?, dim: Int): Bitmap {
        val key = "visual:${FoodStickers.visualKey(foodName, category)}@$dim"
        subjects.get(key)?.let { return it }
        val parts = FoodStickers.visualParts(foodName, category)
        val single = parts.singleOrNull()?.asset?.let { subjectFromAsset(context, it, dim) }
        val bitmap = single ?: renderFoodVisual(parts, dim) { subjectFromAsset(context, it, dim) }
        subjects.put(key, bitmap)
        return bitmap
    }

    /** 同上，但源图已经在内存里（识别页预览）。 */
    fun subjectOfBitmap(key: String, bitmap: Bitmap): Bitmap? {
        subjects.get(key)?.let { return it }
        val trimmed = trimTransparent(bitmap)
        subjects.put(key, trimmed)
        return trimmed
    }

    /**
     * 将主体缩放为展示用位图。
     *
     * 尺寸全部按 dp 算，只在最后转成像素做实际绘制 —— 这样「最大 72×64dp」这条
     * 在任何屏幕密度下都是同一个视觉大小。
     */
    fun render(
        subject: Bitmap,
        isCutout: Boolean,
        availWidthDp: Float,
        availHeightDp: Float,
        tallAvailHeightDp: Float,
        density: Float,
        cachedOnly: Boolean = false
    ): StickerRender? {
        val sw = subject.width
        val sh = subject.height
        if (sw <= 0 || sh <= 0) return null

        val ck = "$subject@$sw x$sh|$isCutout|$availWidthDp|$availHeightDp|$tallAvailHeightDp|$density"
        composites.get(ck)?.let {
            return StickerRender(it.asImageBitmap(), pxToDp(it.width, density), pxToDp(it.height, density))
        }
        if (cachedOnly) return null

        // 细长的（杯子、瓶子）放宽高度上限，否则在 64dp 里只剩一小截
        val capHeightDp =
            if (isCutout && sh.toFloat() / sw >= TALL_RATIO) tallAvailHeightDp else availHeightDp

        val scaleDpPerPx = min(availWidthDp / sw, capHeightDp / sh)

        val wPx = max(1, (sw * scaleDpPerPx * density).roundToInt())
        val hPx = max(1, (sh * scaleDpPerPx * density).roundToInt())

        val out = Bitmap.createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(out)
        val dst = RectF(0f, 0f, wPx.toFloat(), hPx.toFloat())
        if (isCutout) {
            canvas.drawBitmap(subject, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))
        } else {
            val radiusPx = PHOTO_RADIUS_DP * density
            val borderPx = (PHOTO_BORDER_DP * density).coerceAtMost(min(wPx, hPx) / 4f)
            canvas.drawRoundRect(dst, radiusPx, radiusPx, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
            })
            val path = android.graphics.Path().apply {
                addRoundRect(dst, radiusPx, radiusPx, android.graphics.Path.Direction.CW)
            }
            canvas.save()
            canvas.clipPath(path)
            val photoDst = RectF(
                dst.left + borderPx, dst.top + borderPx,
                dst.right - borderPx, dst.bottom - borderPx
            )
            canvas.drawBitmap(subject, null, photoDst, null)
            canvas.restore()
        }

        // Schedule the first texture upload while still on the decoding worker, before a row becomes visible.
        out.prepareToDraw()
        composites.put(ck, out)
        return StickerRender(out.asImageBitmap(), pxToDp(out.width, density), pxToDp(out.height, density))
    }

    private fun pxToDp(px: Int, density: Float): Dp = (px / density).dp

    private fun decode(path: String, maxDim: Int): Bitmap? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        var sample = 1
        while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) sample *= 2
        BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
    } catch (_: Exception) {
        null
    }
}

/** 图片后缀互换：`.webp` ↔ `.png`。用于 [StickerImageCache.subjectFromAsset] 的后备尝试 */
private fun swapImageExt(path: String): String = when {
    path.endsWith(".webp", ignoreCase = true) -> path.dropLast(5) + ".png"
    path.endsWith(".png", ignoreCase = true) -> path.dropLast(4) + ".webp"
    else -> path
}

/**
 * 从 assets 解码一张图。资源不存在/坏图返回 null，**不抛异常** ——
 * 素材被误删不该让整个饮食页崩掉。必须在 IO 线程调用。
 */
private fun openAsset(context: Context, assetPath: String, dim: Int): Bitmap? = try {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.assets.open(assetPath).use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
        null
    } else {
        var sample = 1
        while (bounds.outWidth / sample > dim || bounds.outHeight / sample > dim) sample *= 2
        context.assets.open(assetPath).use {
            BitmapFactory.decodeStream(
                it, null,
                BitmapFactory.Options().apply { inSampleSize = sample }
            )
        }
    }
} catch (_: Exception) {
    null
}

/**
 * 吃水线：alpha 低于它的像素算全透明，不参与有效边界。
 *
 * 不能取 0：抠图边缘和贴纸自带的那层"分离影"都有 alpha 极低的残留像素，
 * 取 0 会把它们算进边界，等于没裁。取 4 既能吃掉噪点，又不会切掉真正的半透明边缘。
 */
private const val ALPHA_KEEP = 4

/**
 * 裁掉四周的透明留白，返回**有效边界**内的那张。已经贴边就原样返回。
 *
 * 这是"贴纸看起来是个大灰块"的真正病根：`StickerArt` 为了保证白边不被画布裁掉，
 * 在食物四周各留了十几个基准像素；细长的瓶子、竖着的奶茶杯左右更是大片空白。
 * 不裁的话，`ContentScale.Fit` 会连空白一起等比缩放 —— 食物就只剩容器中间一点点。
 */
private fun trimTransparent(src: Bitmap): Bitmap {
    val w = src.width
    val h = src.height
    if (w <= 0 || h <= 0) return src

    val px = IntArray(w * h)
    src.getPixels(px, 0, w, 0, 0, w, h)

    var minX = w
    var minY = h
    var maxX = -1
    var maxY = -1
    var i = 0
    for (y in 0 until h) {
        for (x in 0 until w) {
            if ((px[i] ushr 24) >= ALPHA_KEEP) {
                if (x < minX) minX = x
                if (x > maxX) maxX = x
                if (y < minY) minY = y
                if (y > maxY) maxY = y
            }
            i++
        }
    }
    if (maxX < 0) return src
    if (minX == 0 && minY == 0 && maxX == w - 1 && maxY == h - 1) return src
    return Bitmap.createBitmap(src, minX, minY, maxX - minX + 1, maxY - minY + 1)
}
