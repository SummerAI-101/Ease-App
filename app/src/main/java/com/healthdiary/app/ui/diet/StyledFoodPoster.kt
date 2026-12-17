package com.healthdiary.app.ui.diet

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.data.entity.FoodRecordEntity
import com.healthdiary.app.data.fonts.BundledFonts
import com.healthdiary.app.ui.collage.EditablePosterText as ArtText
import com.healthdiary.app.ui.collage.LocalPosterFoodId
import com.healthdiary.app.ui.collage.editablePosterRule

/** Each template owns its heading, paper and visual language for every arrangement. */
@Composable
internal fun StyledFoodPoster(date: String, foods: List<FoodRecordEntity>,
    style: PosterStyle, dates: Boolean, calories: Boolean, grams: Boolean, prices: Boolean,
    title: String, caption: String, names: PosterLayout.NameStyle, arcAbove: Boolean, curve: Float,
    arrangement: Int, decorations: Boolean, notes: Map<Long, String>) {
    val menu = style == PosterStyle.MENU
    val bento = style == PosterStyle.WHITE
    val ink = if (menu) Color(0xFF345540) else Color(0xFF302D28)
    val accent = if (menu) ink else if (bento) Color(0xFF69714D) else Color(0xFFAF4931)
    val soft = ink.copy(alpha = .66f)
    val blocks = listOf(Color(0xFFEDE6CF), Color(0xFFDFE7D7), Color(0xFFF1DDD0), Color(0xFFE0E7E9))

    @Composable fun label(food: FoodRecordEntity) {
        Column(Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (dates) ArtText(when (food.mealType) {
                "breakfast" -> "早餐"; "lunch" -> "午餐"; "dinner" -> "晚餐"; else -> "加餐"
            }, fontSize = 8.sp, letterSpacing = 1.sp, color = accent)
            CompositionLocalProvider(LocalPosterFoodId provides "food-${food.id}") {
                FoodCaption(food, ink, names, arcAbove, curve)
                notes[food.id]?.takeIf { it.isNotBlank() }?.let {
                    ArtText(it, fontSize = 10.sp, lineHeight = 15.sp, color = soft, fontFamily = if (menu) BundledFonts.milk else FontFamily.Default)
                }
                val info = listOfNotNull(if (calories) "${food.kcal.toInt()} kcal" else null,
                    if (grams) "${food.grams.toInt()} g" else null,
                    if (prices) food.price?.let { "¥%.2f".format(it) } else null)
                if (info.isNotEmpty()) ArtText(info.joinToString(" · "), fontSize = 8.sp, color = soft)
            }
        }
    }
    @Composable fun photo(food: FoodRecordEntity, width: Dp, height: Dp, modifier: Modifier = Modifier) {
        Box(modifier.size(width, height), contentAlignment = Alignment.Center) {
            DishSlot(food, width - 6.dp, height - 6.dp, null)
            if (names == PosterLayout.NameStyle.ARROW) FoodPointer("food-${food.id}", accent.copy(alpha = .7f),
                Modifier.size(25.dp, 19.dp).align(Alignment.BottomEnd), towardLeft = true)
        }
    }
    @Composable fun tile(food: FoodRecordEntity, modifier: Modifier = Modifier) {
        Column(modifier.then(if (bento) Modifier.padding(10.dp) else Modifier),
            verticalArrangement = Arrangement.spacedBy(5.dp)) {
            BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                photo(food, maxWidth, maxWidth * .86f)
            }
            label(food)
        }
    }
    Column(Modifier.fillMaxWidth().heightIn(min = DietPosterPageHeight)
        .drawBehind { drawStyledFoodPaper(style, decorations) }.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        when {
            menu -> {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    ArtText("EASE KITCHEN", fontSize = 8.sp, letterSpacing = 2.sp, color = soft)
                    if (dates) ArtText(date.drop(5).replace('-', '.'), fontSize = 9.sp, color = accent)
                }
                ArtText(title.ifBlank { "今日手写食单" }, fontSize = 29.sp, lineHeight = 38.sp, fontFamily = BundledFonts.milk, color = ink)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    ArtText("TODAY’S MENU", fontSize = 9.sp, letterSpacing = 2.sp, color = accent)
                    ArtText("好好吃饭 · 慢慢生活", fontSize = 8.sp, color = soft)
                }
                Box(Modifier.fillMaxWidth().height(1.dp).editablePosterRule(accent.copy(alpha = .5f)))
            }
            bento -> {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    ArtText("DAILY BENTO", fontSize = 8.sp, letterSpacing = 2.sp, color = accent)
                    if (dates) ArtText(date.drop(5).replace('-', '/'), fontSize = 9.sp, color = soft)
                }
                ArtText(title.ifBlank { "把日子装进餐盘" }, fontSize = 25.sp, lineHeight = 33.sp, fontWeight = FontWeight.SemiBold, color = ink)
                if (decorations) Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    blocks.forEach { color -> Box(Modifier.size(20.dp, 5.dp).editablePosterRule(color)) }
                }
            }
            else -> {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    ArtText("THE TABLE JOURNAL", fontSize = 8.sp, letterSpacing = 1.5.sp, color = accent)
                    if (dates) ArtText(date.replace('-', '.'), fontSize = 8.sp, color = accent)
                }
                ArtText(title.ifBlank { "EAT\nWELL." }, fontSize = 49.sp, lineHeight = 49.sp,
                    fontWeight = FontWeight.Black, fontFamily = FontFamily.SansSerif, color = accent)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    ArtText("日常餐桌 / 食物特辑", fontSize = 10.sp, color = ink)
                    ArtText("VOL. ${date.takeLast(2)}", fontSize = 8.sp, color = soft)
                }
                Box(Modifier.fillMaxWidth().height(1.dp).editablePosterRule(accent))
            }
        }
        if (foods.isEmpty()) ArtText("暂无可分享的食物", fontSize = 12.sp, color = soft, modifier = Modifier.padding(vertical = 60.dp))
        if (arrangement == 3) {
            CompactFoodList(foods, accent, names == PosterLayout.NameStyle.ARROW) { food -> label(food) }
        } else {
            foods.chunked(2).forEachIndexed { row, items ->
                val firstIndex = row * 2
                if (bento) {
                    Layout(
                        contents = listOf(
                            {
                                items.indices.forEach { col ->
                                    val color = blocks[(firstIndex + col) % blocks.size]
                                    Box(Modifier.clip(RoundedCornerShape(16.dp)).editablePosterRule(color))
                                }
                            },
                            {
                                items.forEachIndexed { col, food ->
                                    val inset = if (arrangement == 1 && col == 1) 10.dp else 0.dp
                                    tile(food, Modifier.padding(top = inset))
                                }
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) { (backgrounds, tiles), constraints ->
                        val gap = 12.dp.roundToPx().coerceAtMost(constraints.maxWidth)
                        val width = (constraints.maxWidth - gap) / 2
                        // The taller label sets both panels' height, including wrapped notes.
                        val tileSizes = tiles.map { it.measure(Constraints.fixedWidth(width)) }
                        val height = tileSizes.maxOf { it.height }
                        val panels = backgrounds.map { it.measure(Constraints.fixed(width, height)) }
                        layout(constraints.maxWidth, height) {
                            panels.forEachIndexed { col, panel -> panel.placeRelative(col * (width + gap), 0) }
                            tileSizes.forEachIndexed { col, tile -> tile.placeRelative(col * (width + gap), 0) }
                        }
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items.forEachIndexed { col, food ->
                            val inset = if (arrangement == 1 && col == 1) 10.dp else 0.dp
                            tile(food, Modifier.weight(1f).padding(top = inset))
                        }
                        if (items.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        if (caption.isNotBlank()) ArtText(caption, fontSize = 12.sp, lineHeight = 19.sp, color = ink,
            fontFamily = if (menu) BundledFonts.milk else FontFamily.Default, modifier = Modifier.padding(vertical = 4.dp))
        Box(Modifier.fillMaxWidth().height(.5.dp).editablePosterRule(accent.copy(alpha = .3f)))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            ArtText("${foods.size} 样好味道", fontSize = 9.sp, color = soft)
            ArtText(if (calories) "${foods.sumOf { it.kcal.toDouble() }.toInt()} kcal / 已选食物" else "EASE / FOOD ARCHIVE", fontSize = 9.sp, color = accent)
        }
        if (menu) ArtText("用一餐，收藏今天。", fontSize = 12.sp, fontFamily = BundledFonts.milk, color = accent,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 5.dp))
    }
}

internal fun DrawScope.drawStyledFoodPaper(style: PosterStyle, decorations: Boolean = true) {
    val menu = style == PosterStyle.MENU
    val bento = style == PosterStyle.WHITE
    drawRect(if (menu) Color(0xFFF5F0E3) else if (bento) Color(0xFFFCFBF6) else Color(0xFFF8EEE2))
    if (menu && decorations) {
        drawLine(Color(0xFF7E9575).copy(alpha = .4f), Offset(9.dp.toPx(), 0f), Offset(9.dp.toPx(), size.height), .5.dp.toPx())
        drawLine(Color(0xFF7E9575).copy(alpha = .4f), Offset(size.width - 9.dp.toPx(), 0f), Offset(size.width - 9.dp.toPx(), size.height), .5.dp.toPx())
    }
    if (decorations && style == PosterStyle.MAGAZINE) {
        val red = Color(0xFFAF4931).copy(alpha = .23f)
        val step = 5.dp.toPx()
        for (row in 0..5) for (column in 0..8) {
            drawCircle(red, (1f - row * .075f).dp.toPx(),
                center = Offset(size.width - (10.dp.toPx() + column * step), 29.dp.toPx() + row * step))
        }
    }
}
