package com.healthdiary.app.ui.water

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.*
import com.healthdiary.app.R
import com.healthdiary.app.data.entity.DefaultDrinkShortcutName
import com.healthdiary.app.ui.components.*
import kotlin.math.*

data class WaterPourEvent(val name: String, val amountMl: Int, val date: String, val sequence: Long = System.nanoTime())

private fun bottleRect(name: String): Pair<IntOffset, IntSize>? = when (DrinkVisuals.kindOf(name)) {
    DrinkKind.COLA -> IntOffset(231, 12) to IntSize(274, 866)
    DrinkKind.TEA -> IntOffset(751, 30) to IntSize(275, 846)
    DrinkKind.WATER -> if (name.trim() == DefaultDrinkShortcutName) IntOffset(1277, 12) to IntSize(271, 866) else null
    else -> null
}

@Composable
fun DrinkBottleArt(name: String, modifier: Modifier = Modifier) {
    val preset = drinkPreset(name)
    val photo by rememberDrinkPhoto(name)
    if (photo != null) {
        androidx.compose.foundation.Image(photo!!.image, name, modifier, contentScale = androidx.compose.ui.layout.ContentScale.Fit)
        return
    }
    val source = if (preset == null) bottleRect(name) else null
    if (source == null) {
        com.healthdiary.app.ui.components.EaseIcon(DrinkVisuals.icon(name), name, modifier, tint = DrinkVisuals.color(name))
        return
    }
    val atlas = ImageBitmap.imageResource(R.drawable.drink_bottles_v170)
    val (origin, dimensions) = source
    Canvas(modifier.semantics { contentDescription = name }) {
        val height = size.height
        val width = height * dimensions.width / dimensions.height
        drawImage(atlas, origin, dimensions, IntOffset(((size.width-width)/2).roundToInt(), 0), IntSize(width.roundToInt().coerceAtLeast(1), height.roundToInt().coerceAtLeast(1)), filterQuality = FilterQuality.Low)
    }
}

/** The bottle rests beside the cup, lifts, uncaps, pours a broad stream, then returns. */
@Composable
fun WaterPourScene(total: Int, goal: Int, date: String, event: WaterPourEvent?, idleName: String) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(event) {
        progress.snapTo(0f)
        if (event != null) { progress.animateTo(1f, tween(2200, easing = LinearEasing)) }
    }
    val name = event?.name ?: idleName
    WaterPourIllustration(total, goal, date, name, event != null,
        phase = { if (event != null) progress.value else 0f })
}

/** One renderer for the live clock and static QA frames; state is read only while drawing. */
@Composable
internal fun WaterPourIllustration(total: Int, goal: Int, date: String, name: String, pouring: Boolean, phase: () -> Float) {
    val preset = drinkPreset(name)
    val photo by rememberDrinkPhoto(name)
    val kind = DrinkVisuals.kindOf(name)
    val tint = preset?.let { Color(it.liquidArgb) } ?: DrinkVisuals.color(name)
    // A recognized product never falls back to another brand, even during decoding.
    val source = if (preset == null) bottleRect(name) else null
    val legacy = if (source != null) {
        val atlas = ImageBitmap.imageResource(R.drawable.drink_bottles_v170)
        val (origin, dimensions) = source
        remember(atlas, origin, dimensions) { DrinkPhoto(atlas, origin, dimensions) }
    } else null
    val art = photo ?: legacy
    val capFraction = preset?.capFraction ?: if (legacy != null) { if (kind == DrinkKind.TEA) .078f else .067f } else 0f
    val stream = remember { Path() }
    Box(Modifier.fillMaxWidth().height(190.dp).semantics {
        contentDescription = "$name 倒入动画" + if (pouring) "，抬起并倒入杯中" else "，放在杯子旁"
    }) {
        WaterCup(total, goal, Modifier.align(Alignment.BottomStart), height = 130.dp, levelIdentity = date, liquidColor = tint)
        Canvas(Modifier.fillMaxSize().graphicsLayer()) {
            drawDrinkPourFrame(art, capFraction, preset?.openingFraction ?: capFraction,
                preset?.cup == true, tint, phase(), total, goal, pouring, stream,
                openingX = preset?.openingX ?: .5f)
        }
    }
}

/** The real photo, its opening and the stream all use the same rotation transform. */
internal fun DrawScope.drawDrinkPourFrame(art: DrinkPhoto?, capFraction: Float, openingFraction: Float,
    cup: Boolean, tint: Color, p: Float, total: Int, goal: Int, pouring: Boolean, stream: Path,
    openingX: Float) {
            val heightDp = if (cup) 80f else 112f
            val bottleH = heightDp.dp.toPx()
            val dimensions = art?.size ?: IntSize(50, 76)
            val bottleW = bottleH * dimensions.width / dimensions.height
            val pose = WaterPourGeometry.pose(p, size.width / density, bottleW / density,
                if (art != null) heightDp*(.5f-openingFraction) else 38f,
                bottleW / density * (openingX-.5f), heightDp / 2,
                tiltDegrees = if (cup) -66f else -98f,
                raisedCenterFraction = if (cup) .58f else .70f)
            val lift = pose.lift
            val angle = pose.angle
            val cx = pose.center.x.dp.toPx()
            val cy = pose.center.y.dp.toPx()
            val mouth = Offset(pose.mouth.x.dp.toPx(), pose.mouth.y.dp.toPx())
            drawOval(Color.Black.copy(alpha = .10f*(1f-lift)), Offset(cx-25.dp.toPx(), 183.dp.toPx()), Size(50.dp.toPx(), 6.dp.toPx()))
            rotate(angle,Offset(cx,cy)) {
                if (art != null) {
                    drawDrinkContainer(art,capFraction,Offset(cx,cy),bottleH,lift)
                } else {
                    drawRoundRect(tint.copy(alpha=.18f),Offset(cx-25.dp.toPx(),cy-38.dp.toPx()),Size(50.dp.toPx(),76.dp.toPx()),androidx.compose.ui.geometry.CornerRadius(8.dp.toPx()))
                    drawOval(tint,Offset(cx-22.dp.toPx(),cy-41.dp.toPx()),Size(44.dp.toPx(),10.dp.toPx()))
                    drawArc(tint, -90f,180f,false,Offset(cx+12.dp.toPx(),cy-21.dp.toPx()),Size(30.dp.toPx(),42.dp.toPx()),style=Stroke(4.dp.toPx()))
                }
            }
            // Draw the liquid in front of the lip so moving its origin upward remains visible.
            if (pouring && p in .36f.. .70f) {
                val landing = WaterPourGeometry.landing(size.width / density, total, goal)
                val end = Offset(landing.x.dp.toPx(), landing.y.dp.toPx())
                val tail = ((p-.64f)/.06f).coerceIn(0f,1f)
                val head = ((p-.36f)/.065f).coerceIn(0f,1f)
                stream.reset()
                stream.apply {
                    for (step in 0..24) {
                        val point = WaterPourGeometry.stream(pose.mouth, landing, tail+(head-tail)*step/24f)
                        if (step==0) moveTo(point.x.dp.toPx(),point.y.dp.toPx())
                        else lineTo(point.x.dp.toPx(), point.y.dp.toPx())
                    }
                }
                val flow = sin(((p-.36f)/.34f)*PI).toFloat().coerceAtLeast(0f)
                val flowWidth = (if (cup) 10f else 9.5f) * flow.pow(.35f)
                if (head>tail && flowWidth>.01f) {
                // A faint edge keeps milk-white and pale milk-green liquid visible on light themes.
                val pale=tint.luminance()>.75f
                drawPath(stream,lerp(tint,Color(0xFF655F55),if(pale) .40f else .24f).copy(alpha=if(pale) .30f else .20f),
                    style=Stroke((flowWidth+if(pale) 1.2f else .8f).dp.toPx(),cap=StrokeCap.Round))
                drawPath(stream, Brush.linearGradient(listOf(tint.copy(alpha=.92f),tint.copy(alpha=.72f)), mouth,end),
                    style=Stroke(flowWidth.dp.toPx(),cap=StrokeCap.Round))
                drawPath(stream,Color.White.copy(alpha=.24f),style=Stroke((flowWidth*.22f).dp.toPx(),cap=StrokeCap.Round))
                }
                if (head>=1f && tail<1f) repeat(5) { index ->
                    val t = (p*9+index*.143f)%1
                    drawCircle(tint.copy(alpha=(1-t)*.75f), (2f+index%3).dp.toPx(), Offset(end.x+(index-3)*5.dp.toPx()*t,end.y-sin(t*PI).toFloat()*14.dp.toPx()))
                }
            }
}

/** The source below the upper-lid seam stays intact, including the fixed second layer. */
internal fun DrawScope.drawDrinkContainer(art: DrinkPhoto, capFraction: Float, center: Offset, height: Float, lift: Float) {
    val dimensions=art.size
    val origin=art.origin
    val width=height*dimensions.width/dimensions.height
    val cap=(dimensions.height*capFraction).roundToInt()
    val bodyTop=if(lift>.05f) cap else 0
    val destinationTop=(center.y-height/2).roundToInt()
    val destinationBottom=(center.y+height/2).roundToInt()
    val bodyDestinationTop=destinationTop+(height*bodyTop/dimensions.height).roundToInt()
    drawImage(art.image,IntOffset(origin.x,origin.y+bodyTop),IntSize(dimensions.width,dimensions.height-bodyTop),
        IntOffset((center.x-width/2).roundToInt(),bodyDestinationTop),
        IntSize(width.roundToInt().coerceAtLeast(1),(destinationBottom-bodyDestinationTop).coerceAtLeast(1)),filterQuality=FilterQuality.Low)
    if(cap>0 && lift>.05f && lift<.95f) drawImage(art.image,origin,IntSize(dimensions.width,cap),
        IntOffset((center.x-width/2+lift*12.dp.toPx()).roundToInt(),(center.y-height/2-lift*18.dp.toPx()).roundToInt()),
        IntSize(width.roundToInt().coerceAtLeast(1),(height*cap/dimensions.height).roundToInt().coerceAtLeast(1)),
        alpha=1f-lift,filterQuality=FilterQuality.Low)
}
