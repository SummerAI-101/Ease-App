package com.healthdiary.app.ui.diet

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.data.entity.FoodRecordEntity
import com.healthdiary.app.ui.components.ShareText as ArtText
import com.healthdiary.app.util.Format
import com.healthdiary.app.util.MealType
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val NotebookInk = Color(0xFF6A4D41)
private val NotebookMuted = Color(0xFF9C887E)
private val NotebookGoalGray = Color(0xFFC2B8B0)

@Composable
internal fun NotebookFoodPoster(
    date: String,
    foods: List<FoodRecordEntity>,
    dates: Boolean,
    meals: Boolean,
    calories: Boolean,
    grams: Boolean,
    prices: Boolean,
    goal: Float?,
    title: String,
    caption: String,
    notes: Map<Long, String>,
    names: PosterLayout.NameStyle,
    arcAbove: Boolean,
    arcCurve: Float,
    arrangement: Int,
    decorations: Boolean
) {
    val totalKcal = foods.sumOf { it.kcal.toDouble() }.toFloat()
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = DietPosterPageHeight)
            .drawBehind { notebookPaper(decorations) }
            .padding(start = 24.dp, end = 16.dp, top = 16.dp, bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Refined header: airy, restrained date + calorie ratio on left; bubble "ease" + dynamic diary pill on right
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                val dateText = if (dates) runCatching {
                    LocalDate.parse(date).format(DateTimeFormatter.ofPattern("yyyy年M月d日"))
                }.getOrDefault(date) else ""
                val heading = listOfNotNull(
                    dateText.takeIf { it.isNotEmpty() },
                    "热量".takeIf { calories }
                )
                if (heading.isNotEmpty()) {
                    ArtText(
                        heading.joinToString(" "),
                        color = NotebookInk.copy(alpha = .88f),
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.2.sp
                    )
                }
                if (calories && foods.isNotEmpty()) {
                    val positiveGoal = goal?.takeIf { it.isFinite() && it > 0 }
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        ArtText(
                            Format.kcal(totalKcal),
                            color = NotebookInk,
                            fontSize = 22.sp,
                            lineHeight = 25.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            modifier = Modifier.alignByBaseline()
                        )
                        if (positiveGoal != null) {
                            ArtText(
                                "/",
                                color = NotebookGoalGray.copy(alpha = .75f),
                                fontSize = 18.sp,
                                lineHeight = 22.sp,
                                fontWeight = FontWeight.Light,
                                modifier = Modifier.alignByBaseline().padding(horizontal = 2.dp)
                            )
                            ArtText(
                                Format.kcal(positiveGoal),
                                color = NotebookGoalGray,
                                fontSize = 19.sp,
                                lineHeight = 23.sp,
                                fontWeight = FontWeight.Normal,
                                maxLines = 1,
                                modifier = Modifier.alignByBaseline()
                            )
                        }
                        ArtText(
                            "kcal",
                            color = NotebookGoalGray,
                            fontSize = 9.5.sp,
                            lineHeight = 12.sp,
                            fontFamily = FontFamily.Cursive,
                            modifier = Modifier.alignByBaseline().padding(start = 2.dp)
                        )
                    }
                }
            }
            NotebookWordmark(foods, totalKcal, goal, title)
        }

        if (foods.isEmpty()) {
            Box(Modifier.fillMaxWidth().height(165.dp), contentAlignment = Alignment.Center) {
                ArtText("暂无可分享的食物", color = NotebookMuted, fontSize = 12.sp)
            }
        }

        if (arrangement == 3) {
            foods.forEachIndexed { index, food ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NotebookDishPhoto(food, calories, index, 94.dp, 82.dp)
                    Column(Modifier.weight(1f)) {
                        NotebookDishCaption(food, meals, grams, prices, names, arcAbove, arcCurve, notes[food.id])
                    }
                }
            }
        } else {
            foods.chunked(2).forEachIndexed { row, pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEachIndexed { col, food ->
                        val stagger = if (arrangement == 1 && col == 1) 12.dp else 0.dp
                        Column(
                            Modifier.weight(1f).padding(top = stagger),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            NotebookDishPhoto(food, calories, row * 2 + col, 140.dp, 122.dp)
                            Spacer(Modifier.height(4.dp))
                            NotebookDishCaption(food, meals, grams, prices, names, arcAbove, arcCurve, notes[food.id])
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        if (caption.isNotBlank()) {
            ArtText(
                caption,
                color = NotebookInk,
                fontSize = 12.sp,
                lineHeight = 19.sp,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
            )
        }
    }
}

/**
 * 动态生成当日食记徽标文案（根据当天饮食组成、总热量与目标、营养倾向自然变化，不千篇一律）：
 */
private fun dynamicDiaryMood(foods: List<FoodRecordEntity>, totalKcal: Float, goal: Float?): String {
    if (foods.isEmpty()) return "今日待开饭"
    val names = foods.map { it.foodName }
    val totalProtein = foods.sumOf { it.protein.toDouble() }
    val totalCarb = foods.sumOf { it.carb.toDouble() }
    val positiveGoal = goal?.takeIf { it.isFinite() && it > 0f }
    val ratio = positiveGoal?.let { totalKcal / it }
    val distinctMeals = foods.map { it.mealType }.distinct().size
    val hasSweet = names.any { n -> listOf("奶茶", "蛋糕", "甜", "冰淇淋", "饼干", "巧克力", "布丁", "面包", "蛋挞").any(n::contains) }
    val hasCoffee = names.any { n -> listOf("咖啡", "拿铁", "美式", "澳白", "摩卡", "卡布奇诺").any(n::contains) }
    val hasSoup = names.any { n -> listOf("汤", "粥", "炖", "火锅", "麻辣烫", "砂锅", "粉", "面").any(n::contains) }
    val hasLight = names.any { n -> listOf("沙拉", "鸡胸", "轻食", "燕麦", "西兰花", "水煮", "蒸", "牛油果", "酸奶").any(n::contains) }
    val hasSeafood = names.any { n -> listOf("虾", "鱼", "海鲜", "三文鱼", "贝", "蟹", "鱿鱼").any(n::contains) }
    val hasSnackOnly = foods.all { it.mealType == MealType.SNACK }

    return when {
        hasSnackOnly -> "馋嘴小食记"
        hasSweet && hasCoffee -> "咖啡甜点时光"
        hasSweet && ratio != null && ratio > 1.05f -> "小小放纵日"
        ratio != null && ratio > 1.08f -> "小吃家日记"
        ratio != null && ratio in 0.80f..1.03f && totalProtein >= 65.0 -> "自律充能日记"
        ratio != null && ratio < 0.72f && hasLight -> "清爽轻食日记"
        totalProtein >= 75.0 -> "高蛋白干饭记"
        hasSeafood && distinctMeals >= 2 -> "鲜味餐桌日记"
        hasSoup && distinctMeals >= 2 -> "暖胃烟火日记"
        hasSweet -> "甜蜜食光记"
        hasCoffee -> "慢享咖啡日记"
        hasLight -> "轻盈好味日记"
        totalCarb >= 180.0 -> "碳水快乐日记"
        foods.size == 1 -> "精致一人食"
        distinctMeals >= 3 -> "三餐四季日记"
        else -> "好好吃饭日记"
    }
}

/**
 * Top-right APP wordmark + tilted dynamic diary badge:
 * - White-filled bubbly lowercase "ease" with warm-brown thick outline + soft shadow
 * - Tilted warm beige pill directly beneath with minimalist drawn smiley + dynamic diary mood
 */
@Composable
private fun NotebookWordmark(foods: List<FoodRecordEntity>, totalKcal: Float, goal: Float?, title: String) {
    val dynamicTag = dynamicDiaryMood(foods, totalKcal, goal)
    Column(
        Modifier.widthIn(max = 126.dp),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        EaseBubbleStickerWordmark(Modifier.size(width = 58.dp, height = 21.dp))
        Row(
            Modifier
                .graphicsLayer { rotationZ = 2.4f }
                .background(Color(0xFFEAE1D5), RoundedCornerShape(13.dp))
                .padding(horizontal = 9.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CuteSmileyMark(Modifier.size(12.dp))
            ArtText(
                title.ifBlank { dynamicTag },
                color = NotebookInk,
                fontSize = 10.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Cute white-filled, thick warm-brown outlined bubbly "ease" wordmark matching reference sticker logo. */
@Composable
private fun EaseBubbleStickerWordmark(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val text = "ease"
        val baselineY = size.height * 0.84f
        val x = size.width - 2.dp.toPx()

        val strokePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 17.5.sp.toPx()
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.SANS_SERIF, android.graphics.Typeface.BOLD)
            textAlign = android.graphics.Paint.Align.RIGHT
            letterSpacing = 0.02f
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = 3.4.dp.toPx()
            strokeJoin = android.graphics.Paint.Join.ROUND
            strokeCap = android.graphics.Paint.Cap.ROUND
            color = android.graphics.Color.argb(34, 106, 77, 65)
        }
        drawContext.canvas.nativeCanvas.drawText(text, x, baselineY + 1.dp.toPx(), strokePaint)

        strokePaint.color = android.graphics.Color.rgb(106, 77, 65)
        drawContext.canvas.nativeCanvas.drawText(text, x, baselineY, strokePaint)

        val fillPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            textSize = strokePaint.textSize
            typeface = strokePaint.typeface
            textAlign = android.graphics.Paint.Align.RIGHT
            letterSpacing = strokePaint.letterSpacing
            style = android.graphics.Paint.Style.FILL
            color = android.graphics.Color.rgb(255, 253, 250)
        }
        drawContext.canvas.nativeCanvas.drawText(text, x, baselineY, fillPaint)
    }
}

/** Minimalist cute two-dot + curved smile icon inside the diary pill. */
@Composable
private fun CuteSmileyMark(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val ink = Color(0xFF937F74)
        val r = 1.05.dp.toPx()
        drawCircle(ink, r, Offset(size.width * 0.30f, size.height * 0.36f))
        drawCircle(ink, r, Offset(size.width * 0.70f, size.height * 0.36f))
        val smile = Path().apply {
            moveTo(size.width * 0.22f, size.height * 0.58f)
            quadraticTo(size.width * 0.50f, size.height * 0.88f, size.width * 0.78f, size.height * 0.58f)
        }
        drawPath(
            smile,
            ink,
            style = Stroke(width = 1.25.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
private fun NotebookDishPhoto(
    food: FoodRecordEntity,
    calories: Boolean,
    index: Int,
    width: Dp,
    height: Dp
) {
    Box(Modifier.width(width).height(height), contentAlignment = Alignment.Center) {
        DishSlot(food, width - 16.dp, height - 10.dp, null)
        if (calories) {
            ArtText(
                "${Format.kcal(food.kcal)}kcal",
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = height * .22f)
                    .graphicsLayer { rotationZ = if (index % 2 == 0) -2f else 2f }
                    .drawBehind { softNotebookTag() }
                    .padding(start = 15.dp, end = 9.dp, top = 4.dp, bottom = 4.5.dp),
                color = NotebookInk.copy(alpha = .92f),
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Normal,
                letterSpacing = 0.2.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun NotebookDishCaption(
    food: FoodRecordEntity,
    meals: Boolean,
    grams: Boolean,
    prices: Boolean,
    names: PosterLayout.NameStyle,
    above: Boolean,
    curve: Float,
    note: String?
) {
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        if (names == PosterLayout.NameStyle.PLAIN) {
            ArtText(
                food.foodName,
                color = NotebookInk,
                fontSize = 14.5.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.35.sp,
                textAlign = TextAlign.Center
            )
        } else {
            if (names == PosterLayout.NameStyle.ARROW) {
                FoodPointer("food-${food.id}", NotebookMuted, Modifier.size(19.dp, 10.dp), towardLeft = true)
            }
            FoodCaption(food, NotebookInk, names, above, curve)
        }
        val details = listOfNotNull(
            MealType.label(food.mealType).takeIf { meals },
            "${Format.grams(food.grams)} g".takeIf { grams },
            food.price?.takeIf { prices }?.let { "¥${Format.money(it)}" }
        )
        if (details.isNotEmpty()) {
            ArtText(
                details.joinToString(" · "),
                color = NotebookMuted,
                fontSize = 8.5.sp,
                textAlign = TextAlign.Center
            )
        }
        if (!note.isNullOrBlank()) {
            ArtText(
                note,
                color = NotebookMuted,
                fontSize = 10.sp,
                lineHeight = 14.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

private fun DrawScope.notebookPaper(decorations: Boolean) {
    drawRect(Brush.verticalGradient(listOf(Color(0xFFFAF7F2), Color(0xFFF6F1EA), Color(0xFFFAF7F2))))
    if (!decorations) return

    repeat(150) { i ->
        val x = ((i * 197L + 41) % 997) / 997f * size.width
        val y = ((i * 311L + 19) % 991) / 991f * size.height
        drawLine(Color(0x097A6352), Offset(x, y), Offset(x + 2.5.dp.toPx(), y + 0.5.dp.toPx()), 0.4.dp.toPx())
    }

    val holeRing = Color(0xFFD7CEC6)
    val holeFill = Color(0xFFF2EDE6)
    val lineColor = Color(0xFFD7CEC6).copy(alpha = .40f)
    val step = 30.dp.toPx()
    val dashed = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx()))
    var y = 84.dp.toPx()
    while (y < size.height - 12.dp.toPx()) {
        val holeCenter = Offset(11.dp.toPx(), y - 4.dp.toPx())
        drawCircle(holeFill, 4.5.dp.toPx(), holeCenter)
        drawCircle(holeRing.copy(alpha = .60f), 4.5.dp.toPx(), holeCenter, style = Stroke(0.55.dp.toPx()))
        drawLine(
            lineColor,
            Offset(22.dp.toPx(), y),
            Offset(size.width - 14.dp.toPx(), y),
            strokeWidth = 0.55.dp.toPx(),
            pathEffect = dashed
        )
        y += step
    }
}

/**
 * Soft, organic peach-cream rounded luggage tag (matching reference image's gentle hand-cut feel,
 * with smooth curved left shoulder, soft diffuse shadow, and NO harsh rigid dark border).
 */
private fun DrawScope.softNotebookTag() {
    val w = size.width
    val h = size.height
    val r = h * 0.44f
    val rightR = 6.dp.toPx()
    val shape = Path().apply {
        moveTo(r * 0.72f, 0f)
        lineTo(w - rightR, 0f)
        quadraticTo(w, 0f, w, rightR)
        lineTo(w, h - rightR)
        quadraticTo(w, h, w - rightR, h)
        lineTo(r * 0.72f, h)
        cubicTo(r * 0.18f, h, 0f, h * 0.74f, 0f, h * 0.5f)
        cubicTo(0f, h * 0.26f, r * 0.18f, 0f, r * 0.72f, 0f)
        close()
    }
    // Soft ambient paper shadow
    drawPath(Path().apply { addPath(shape, Offset(0f, 1.5.dp.toPx())) }, Color(0x146A4D41))
    drawPath(Path().apply { addPath(shape, Offset(0f, 0.6.dp.toPx())) }, Color(0x0D6A4D41))
    // Soft warm peach-cream fill (no harsh outline!)
    drawPath(shape, Color(0xFFFCEEE3))
    // Delicate warm pinhole dot on the left
    drawCircle(Color(0xFFAB8B7C), 1.45.dp.toPx(), Offset(7.5.dp.toPx(), h * 0.5f))
}
