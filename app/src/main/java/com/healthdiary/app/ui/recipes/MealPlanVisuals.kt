package com.healthdiary.app.ui.recipes

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import com.healthdiary.app.ui.icons.EaseGlyph
import androidx.compose.ui.unit.dp
import com.healthdiary.app.data.mealplan.MealPlan
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.EaseIcon as Icon
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.util.Format
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

internal fun mealPlanWeightEstimate(routineBurn: Float?, dailyIntake: Float, days: Int): String? {
    if (routineBurn == null || !routineBurn.isFinite() || routineBurn <= 0f ||
        !dailyIntake.isFinite() || dailyIntake <= 0f || days <= 0) return null
    // The energy difference is a rough equivalent in jin, using 7,700 kcal per kg.
    val halfJin = ((routineBurn - dailyIntake) * days * 4f / 7700f).roundToInt()
    if (halfJin == 0) return "接近维持"
    val change = Format.num(abs(halfJin) / 2f, 1).removeSuffix(".0")
    return if (halfJin > 0) "估减 $change 斤" else "估增 $change 斤"
}

@Composable
internal fun MealPlanBanner(
    plan: MealPlan,
    modifier: Modifier = Modifier,
    weightEstimate: String? = null,
    onClick: (() -> Unit)? = null
) {
    val title = plan.name.replace(Regex("·\\d+天$"), "")
    val shadow = when (plan.category) {
        "运动" -> Color(0xFF182B43)
        "外食" -> Color(0xFF26352B)
        "时令" -> Color(0xFF382B20)
        else -> Color(0xFF202E32)
    }
    Box(modifier.heightIn(min = 152.dp).aspectRatio(2.38f).clip(RoundedCornerShape(20.dp))
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)) {
        PlanCover(plan, modifier = Modifier.matchParentSize())
        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
            0f to shadow.copy(alpha = .91f), .55f to shadow.copy(alpha = .66f), 1f to shadow.copy(alpha = .08f))))
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(
            0f to Color.Transparent, 1f to shadow.copy(alpha = .25f))))
        Column(Modifier.fillMaxSize().padding(horizontal = 15.dp, vertical = 13.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(.94f))
            Text(plan.summary, Modifier.fillMaxWidth(.83f).padding(top = 4.dp),
                style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = .94f),
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.weight(1f))
            Row(Modifier.padding(top = 7.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                BannerMetric(EaseIcons.Schedule, "${plan.daysCount} 天", Color(0xFFDCE8FC), Color(0xFF234777))
                BannerMetric(EaseIcons.LocalFireDepartment, Format.kcalGrouped(plan.avgDaily.kcal) + " 大卡/天",
                    Color(0xFFFFE8CD), Color(0xFF743B0D))
                weightEstimate?.let { BannerMetric(EaseIcons.Flag, it,
                    Color(0xFFDCEBD8), Color(0xFF2E563D)) }
            }
        }
    }
}

@Composable
private fun BannerMetric(icon: EaseGlyph, label: String, fill: Color, ink: Color) {
    val shape = RoundedCornerShape(8.dp)
    Row(Modifier.background(fill.copy(alpha = .96f), shape).padding(horizontal = 7.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(13.dp), tint = ink)
        Text(label, style = MaterialTheme.typography.labelSmall, color = ink, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private val mealCoverCache = object : LruCache<String, Bitmap>(20 * 1024 * 1024) {
    override fun sizeOf(key: String, value: Bitmap) = value.byteCount
}

/** Thematic landscape art for current recipes, plus covers for previously scheduled plans. */
@Composable
// The producer assigns value; the Compose lint detector misses this setter.
@android.annotation.SuppressLint("ProduceStateDoesNotAssignValue")
private fun PlanCover(plan: MealPlan, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val path = plan.cover.imagePath
    val bitmap by produceState<ImageBitmap?>(mealCoverCache.get(path)?.asImageBitmap(), path) {
        value = withContext(Dispatchers.IO) {
            if (!(path.startsWith("meal_covers/") || path.startsWith("meal_plan_art/")) || ".." in path) {
                return@withContext null
            }
            runCatching {
                val decoded = mealCoverCache.get(path) ?: context.assets.open(path).use {
                    val options = BitmapFactory.Options().apply {
                        if (path.startsWith("meal_plan_art/")) inSampleSize = 2
                    }
                    BitmapFactory.decodeStream(it, null, options) ?: error("封面无法解码")
                }.also { mealCoverCache.put(path, it) }
                decoded.asImageBitmap()
            }.getOrNull()
        }
    }
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
        bitmap?.let { Image(it, contentDescription = "${plan.name}食谱封面", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
    }
}
