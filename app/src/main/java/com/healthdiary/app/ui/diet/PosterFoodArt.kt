package com.healthdiary.app.ui.diet

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import com.healthdiary.app.data.entity.FoodRecordEntity
import com.healthdiary.app.ui.components.ShareText
import androidx.core.content.res.ResourcesCompat
import com.healthdiary.app.R
import com.healthdiary.app.ui.collage.*
import kotlin.math.cos

@Composable
internal fun FoodCaption(food: FoodRecordEntity, ink: Color, style: PosterLayout.NameStyle, above: Boolean, curve: Float) {
    when (style) {
        PosterLayout.NameStyle.PLAIN -> ShareText(food.foodName, color = ink,
            fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp)
        PosterLayout.NameStyle.ARROW -> FoodArtName(food.foodName, "food-${food.id}", ink)
        PosterLayout.NameStyle.ARC -> FoodArtName(food.foodName, "food-${food.id}", ink,
            shape = if (above) 1 else 2, curve = curve)
    }
}

/** One editable artwork per food name; shape changes always affect the whole name. */
@Composable
internal fun FoodArtName(text: String, foodId: String, color: Color, modifier: Modifier = Modifier, shape: Int = 0, curve: Float = .55f) {
    val context=LocalContext.current
    val density=LocalDensity.current
    val font=com.healthdiary.app.data.fonts.BundledFonts.shareBodyId
    val marker=remember(context,font) { com.healthdiary.app.data.fonts.BundledFonts.typeface(context,font) }
    val capture=LocalPosterCapture.current
    val id=remember(foodId) { "food-art-"+java.util.UUID.randomUUID() }
    DisposableEffect(capture,id) { onDispose { capture?.nodes?.remove(id) } }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val width=with(density) { maxWidth.toPx() }
        val item=remember(text,width,density.density,density.fontScale,shape,curve,color,font) {
            CollageItem(id,ItemType.TEXT).apply {
                fontId=font; fontSize=13f*density.fontScale; fontFamilyIndex=0; linkedId=foodId
                textColor=color.toArgb().toLong() and 0xffffffffL
                textShape=shape; arcRadius=if(shape==0) 0f else width*(1.6f-curve)
                val paint=collageTextPaint(this,density.density,marker)
                this.text=buildList {
                    var remaining=text
                    while(remaining.isNotEmpty()) {
                        var count=paint.breakText(remaining,true,width*.80f,null).coerceAtLeast(1)
                        if (count < remaining.length && Character.isHighSurrogate(remaining[count - 1])) {
                            count = if (count > 1) count - 1 else 2
                        }
                        add(remaining.take(count));remaining=remaining.drop(count)
                    }
                }.joinToString("\n")
            }
        }
        val height=textBounds(item,collageTextPaint(item,density.density,marker)).second+with(density){8.dp.toPx()}
        Canvas(Modifier.fillMaxWidth().height(with(density){height.toDp()})
            .semantics { contentDescription=(if(shape==1) "向上拱弧形字：" else if(shape==2) "向下弯弧形字：" else "手写艺术字：")+text }
            .onGloballyPositioned { coordinates ->
                val point=coordinates.positionInWindow()
                capture?.nodes?.set(id,item.snapshotCopy().apply { offsetX=point.x+width/2;offsetY=point.y+height/2 })
            }) {
            drawIntoCanvas { canvas ->
                canvas.nativeCanvas.save();canvas.nativeCanvas.translate(width/2,height/2)
                drawCollageText(canvas.nativeCanvas,item,collageTextPaint(item,density.density,marker))
                canvas.nativeCanvas.restore()
            }
        }
    }
}

/** Small curling leader from the caption toward its food. No enclosing ring. */
@Composable
internal fun FoodPointer(foodId: String, color: Color, modifier: Modifier = Modifier, towardLeft: Boolean = true, sparkle: Boolean = false) {
    val capture=LocalPosterCapture.current
    val id=remember { "food-pointer-"+java.util.UUID.randomUUID() }
    DisposableEffect(capture,id) { onDispose { capture?.nodes?.remove(id) } }
    Canvas(modifier.semantics { contentDescription=if(sparkle) "手绘小星光" else "手绘指向食物" }.onGloballyPositioned { coordinates ->
        val point=coordinates.positionInWindow()
        capture?.nodes?.set(id,CollageItem(id,ItemType.SHAPE).apply {
            shapeKind=if(sparkle) "foodSparkle" else if(towardLeft) "foodCurlLeft" else "foodCurlRight"; linkedId=foodId; textColor=color.toArgb().toLong() and 0xffffffffL
            offsetX=point.x+coordinates.size.width/2f; offsetY=point.y+coordinates.size.height/2f
            artWidth=coordinates.size.width.toFloat(); artHeight=coordinates.size.height.toFloat()
        })
    }) {
        val item=CollageItem(id,ItemType.SHAPE).apply {
            shapeKind=if(sparkle) "foodSparkle" else if(towardLeft) "foodCurlLeft" else "foodCurlRight"; textColor=color.toArgb().toLong() and 0xffffffffL
            artWidth=size.width; artHeight=size.height
        }
        drawIntoCanvas { drawCollageShape(it.nativeCanvas,item,size.width/2,size.height/2) }
    }
}
