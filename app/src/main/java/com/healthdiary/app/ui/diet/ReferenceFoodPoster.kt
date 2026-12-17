package com.healthdiary.app.ui.diet

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.data.entity.FoodRecordEntity
import com.healthdiary.app.ui.collage.EditablePosterText as ArtText
import com.healthdiary.app.ui.collage.LocalPosterFoodId
import com.healthdiary.app.ui.collage.editablePosterRule
import com.healthdiary.app.data.fonts.BundledFonts

/** Content remains editable through the same capture tree used by the free canvas. */
@Composable
internal fun ReferenceFoodPoster(date: String, foods: List<FoodRecordEntity>,
    style: PosterStyle, dates: Boolean, calories: Boolean, grams: Boolean, prices: Boolean,
    title: String, caption: String, names: PosterLayout.NameStyle, arcAbove: Boolean, arcCurve: Float,
    arrangement: Int, decorations: Boolean, notes: Map<Long, String>) {
    val ink = Color(0xFF514537)
    val accent = if (style == PosterStyle.CREAM) Color(0xFF416B69) else Color(0xFF8A5331)
    val polaroid = style == PosterStyle.CREAM
    val heading = title.ifBlank { if (polaroid) "餐桌相簿" else "饮食日记" }
    @Composable fun description(food: FoodRecordEntity) {
        Column(Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(3.dp)) {
            if (dates) ArtText(when (food.mealType) { "breakfast" -> "早餐"; "lunch" -> "午餐"; "dinner" -> "晚餐"; else -> "加餐" },
                fontSize = 8.sp, color = accent)
            CompositionLocalProvider(LocalPosterFoodId provides "food-${food.id}") {
                FoodCaption(food, ink, names, arcAbove, arcCurve)
                notes[food.id]?.takeIf { it.isNotBlank() }?.let {
                    ArtText(it, fontSize = 10.sp, lineHeight = 15.sp, color = ink.copy(alpha = .8f), fontFamily = BundledFonts.milk)
                }
                val metadata = listOfNotNull(if (calories) "${food.kcal.toInt()} kcal" else null,
                    if (grams) "${food.grams.toInt()} g" else null, if (prices) food.price?.let { "¥%.2f".format(it) } else null)
                if (metadata.isNotEmpty()) ArtText(metadata.joinToString(" · "), fontSize = 8.sp, color = ink.copy(alpha = .65f))
            }
        }
    }
    @Composable fun picture(food: FoodRecordEntity, width: androidx.compose.ui.unit.Dp, index: Int) {
        val angle = if (index % 2 == 0) -3f else 3f
        Box(Modifier.width(width).graphicsLayer { rotationZ = angle }
            .then(if (polaroid) Modifier.background(Color.White).padding(6.dp).padding(bottom = 15.dp) else Modifier),
            contentAlignment = Alignment.Center) {
            if (polaroid) Box(Modifier.size(width - 12.dp).background(if (index % 2 == 0) Color(0xFFE9E9DD) else Color(0xFFE5EBD9)))
            DishSlot(food, width - 12.dp, width - 12.dp,
                if (style == PosterStyle.JOURNAL && decorations) Color(0xFFBAA486) else null)
            if (decorations && style == PosterStyle.JOURNAL) Canvas(
                Modifier.align(Alignment.TopEnd).offset(x = (-8).dp, y = 6.dp).size(26.dp, 30.dp)
            ) {
                // A small botanical sketch sits at the corner instead of a floating tape block.
                val leaf = Color(0xFF87917A).copy(alpha = .75f)
                val stem = androidx.compose.ui.graphics.Path().apply {
                    moveTo(size.width * .25f, size.height * .9f)
                    quadraticTo(size.width * .65f, size.height * .55f, size.width * .55f, size.height * .12f)
                }
                drawPath(stem, leaf, style = Stroke(.8.dp.toPx()))
                listOf(.34f to false, .54f to true, .72f to false).forEach { (y, right) ->
                    val x = size.width * .5f
                    val tip = x + size.width * if (right) .35f else -.32f
                    val path = androidx.compose.ui.graphics.Path().apply {
                        moveTo(x, size.height * y)
                        quadraticTo(tip, size.height * (y - .03f), tip, size.height * (y - .20f))
                        quadraticTo(x, size.height * (y - .18f), x, size.height * y)
                    }
                    drawPath(path, leaf, style = Stroke(.7.dp.toPx()))
                }
            }
            if (decorations && polaroid) Box(Modifier.align(Alignment.TopCenter).offset(y = (-9).dp)
                .size(38.dp, 12.dp).graphicsLayer { rotationZ = -angle * 2 }.background(Color(0xB5C6B486)))
        }
    }
    Column(Modifier.fillMaxWidth().heightIn(min = DietPosterPageHeight)
        .drawBehind { drawReferenceFoodPaper(style, decorations) }
        .padding(if (style == PosterStyle.JOURNAL) PaddingValues(start = 31.dp, end = 19.dp, top = 24.dp, bottom = 22.dp)
            else PaddingValues(20.dp)), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            ArtText(if (polaroid) "A PAGE OF TODAY" else "MY FOOD SCRAPBOOK", fontSize = 8.sp,
                letterSpacing = 1.sp, color = accent)
            if (dates) ArtText(date.drop(5).replace('-', '.'), fontSize = 10.sp, color = ink)
        }
        ArtText(heading, fontSize = 28.sp, lineHeight = 35.sp,
            fontFamily = BundledFonts.milk, fontWeight = FontWeight.Medium, color = accent)
        if (decorations && polaroid) {
            Box(Modifier.fillMaxWidth().height(.5.dp).editablePosterRule(ink.copy(alpha = .18f)))
        }
        if (foods.isEmpty()) Box(Modifier.fillMaxWidth().height(240.dp), contentAlignment = Alignment.Center) {
            ArtText("暂无可分享的食物", fontSize = 12.sp, color = ink)
        }
        if (arrangement == 3) {
            CompactFoodList(foods, accent, names == PosterLayout.NameStyle.ARROW) { food -> description(food) }
        } else {
            foods.chunked(2).forEachIndexed { row, entries ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    entries.forEachIndexed { col, food ->
                        val index = row * 2 + col
                        val stagger = if (arrangement == 1 && col == 1) 10.dp else 0.dp
                        Column(Modifier.weight(1f).padding(top = stagger), horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            picture(food, 124.dp, index)
                            if (names == PosterLayout.NameStyle.ARROW) FoodPointer("food-${food.id}", accent,
                                Modifier.size(22.dp, 14.dp), towardLeft = col == 0)
                            description(food)
                        }
                    }
                    if (entries.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        if (caption.isNotBlank()) ArtText(caption, fontSize = 12.sp, lineHeight = 19.sp, fontFamily = BundledFonts.milk,
            color = ink, modifier = Modifier.padding(vertical = 5.dp))
        if (calories) {
            Box(Modifier.fillMaxWidth().height(.5.dp).editablePosterRule(accent.copy(alpha = .3f)))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                ArtText("${foods.size} 样好味道", fontSize = 9.sp, color = ink)
                ArtText("${foods.sumOf { it.kcal.toDouble() }.toInt()} kcal / 已选食物", fontSize = 9.sp, color = accent)
            }
        }
        ArtText("EASE  /  FOOD ARCHIVE", fontSize = 8.sp, color = accent,
            modifier = Modifier.fillMaxWidth().padding(top = 5.dp), textAlign = TextAlign.Center)
    }
}

internal fun DrawScope.drawReferenceFoodPaper(style: PosterStyle, decorations: Boolean = true) {
    val journal = style == PosterStyle.JOURNAL
    val background = if (journal) Color(0xFF7D8975) else Color(0xFFE2EEEA)
    drawRect(background)
    val margin = if (journal) 10.dp.toPx() else 0f
    val paper = Color(0xFFFFFBEE)
    if (journal) {
        val edge = androidx.compose.ui.graphics.Path().apply {
            moveTo(margin, 0f); lineTo(size.width - margin, 0f)
            var y = 0f
            while (y < size.height) { lineTo(size.width - margin + if ((y / 13).toInt() % 2 == 0) 2f else -2f, y); y += 13f }
            lineTo(size.width - margin, size.height); lineTo(margin, size.height)
            while (y > 0f) { lineTo(margin + if ((y / 11).toInt() % 2 == 0) 2f else -2f, y); y -= 11f }
            close()
        }
        drawPath(edge, paper)
        drawLine(Color(0x3375634C), Offset(23.dp.toPx(), 0f), Offset(23.dp.toPx(), size.height), .7.dp.toPx())
        if (decorations) repeat((size.height / 78.dp.toPx()).toInt()) { i ->
            val y = 40.dp.toPx() + i * 78.dp.toPx()
            drawCircle(Color(0xFF41453B), 3.dp.toPx(), Offset(15.dp.toPx(), y))
            drawLine(Color(0xFFADACA3), Offset(4.dp.toPx(), y), Offset(18.dp.toPx(), y), 2.dp.toPx())
        }
    }
    if (!decorations) return
    // Fixed sparse fibres avoid random allocation and busy texture at preview scale.
    repeat(220) { i ->
        val x = ((i * 173L + 37) % 997) / 997f * size.width
        val y = ((i * 271L + 13) % 991) / 991f * size.height
        drawLine(Color(0x09746240), Offset(x, y), Offset(x + 3.dp.toPx(), y + .5.dp.toPx()), .4.dp.toPx())
    }
    if (!journal) {
        val color = Color(0xFF688887).copy(alpha = .28f)
        val corner = 12.dp.toPx()
        val length = 11.dp.toPx()
        val stroke = 1.dp.toPx()
        for ((x, direction) in listOf(corner to 1f, (size.width - corner) to -1f)) {
            drawLine(color, Offset(x, corner), Offset(x + direction * length, corner), stroke)
            drawLine(color, Offset(x, corner), Offset(x, corner + length), stroke)
        }
    }
}
