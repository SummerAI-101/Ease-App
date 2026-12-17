package com.healthdiary.app.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.components.EaseIcon
import com.healthdiary.app.ui.icons.EaseIcons

private data class FramePalette(val primary: Color, val secondary: Color, val highlight: Color)

private fun framePalette(skin: MemberSkin, dark: Boolean): FramePalette = when (skin) {
    MemberSkin.XIAOYI -> if (dark) {
        FramePalette(Color(0xFF8AAEFF), Color(0xFF6B93F0), Color(0xFFE6F0FF))
    } else {
        FramePalette(Color(0xFF4B74F5), Color(0xFF7CA7FF), Color(0xFFEAF2FF))
    }
}

@Composable
internal fun SkinAvatar(
    avatar: ImageBitmap?,
    diameter: Dp,
    modifier: Modifier = Modifier,
    framed: Boolean = true
) {
    val activeSkin = LocalMemberSkin.current ?: MemberSkin.XIAOYI
    val colors = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val palette = framePalette(activeSkin, dark)
    val photo = diameter * .77f

    Box(modifier.size(diameter), contentAlignment = Alignment.Center) {
        val centerModifier = if (framed) Modifier.absoluteOffset(y = diameter * .085f) else Modifier
        val emptyBg = Brush.radialGradient(
            colors = listOf(
                lerp(colors.surfaceVariant, palette.primary, if (dark) .22f else .14f),
                colors.surfaceVariant
            )
        )
        Box(
            centerModifier
                .size(photo)
                .clip(CircleShape)
                .background(emptyBg),
            contentAlignment = Alignment.Center
        ) {
            if (avatar != null) {
                Image(
                    avatar,
                    "头像",
                    contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.High,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                EaseIcon(
                    EaseIcons.Person,
                    "头像",
                    Modifier.size(photo * .52f),
                    tint = palette.primary.copy(alpha = if (dark) .85f else .75f)
                )
            }
        }
        if (framed) {
            Canvas(Modifier.matchParentSize()) {
                val d = size.minDimension
                val at = Offset(.50f * d, .585f * d)
                val ringR = .396f * d

                // Soft luminous outer aura
                drawCircle(
                    color = palette.primary.copy(alpha = if (dark) .20f else .13f),
                    radius = ringR + .024f * d,
                    center = at,
                    style = Stroke(.032f * d)
                )
                // Crisp inner gap ring separating photo from colored bezel
                drawCircle(
                    color = colors.surface,
                    radius = .386f * d,
                    center = at,
                    style = Stroke(.046f * d)
                )
                // Main metallic/pastel sweep bezel
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            palette.primary,
                            palette.highlight,
                            palette.secondary,
                            palette.primary,
                            palette.secondary.copy(alpha = .85f),
                            palette.primary
                        ),
                        center = at
                    ),
                    radius = ringR,
                    center = at,
                    style = Stroke(.030f * d)
                )
                // Subtle delicate outer hairline
                drawCircle(
                    color = palette.highlight.copy(alpha = if (dark) .35f else .55f),
                    radius = ringR + .016f * d,
                    center = at,
                    style = Stroke(.008f * d)
                )
                // Balanced four-point sparkle opposite the peeking character (bottom-left arc)
                val angleRad = Math.toRadians(136.0)
                val sx = at.x + (kotlin.math.cos(angleRad) * ringR).toFloat()
                val sy = at.y + (kotlin.math.sin(angleRad) * ringR).toFloat()
                val starR = .052f * d
                val star = Path().apply {
                    moveTo(sx, sy - starR)
                    quadraticTo(sx, sy, sx + starR * .86f, sy)
                    quadraticTo(sx, sy, sx, sy + starR)
                    quadraticTo(sx, sy, sx - starR * .86f, sy)
                    quadraticTo(sx, sy, sx, sy - starR)
                    close()
                }
                drawCircle(colors.surface, radius = starR * .95f, center = Offset(sx, sy))
                drawPath(star, palette.primary)
            }
            val peekW = if (activeSkin == MemberSkin.XIAOYI) diameter * .385f else diameter * .34f
            val peekH = if (activeSkin == MemberSkin.XIAOYI) diameter * .288f else diameter * .275f
            Image(
                painter = painterResource(activeSkin.peek),
                contentDescription = null,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .absoluteOffset(diameter * .135f, diameter * .004f)
                    .size(peekW, peekH)
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(.5f, .92f)
                        rotationZ = 16f
                    },
                alignment = Alignment.BottomCenter,
                contentScale = ContentScale.Fit
            )
        }
    }
}

@Composable
internal fun SkinPanorama(
    skin: MemberSkin,
    modifier: Modifier,
    fadeEdges: Boolean,
    focus: Float = 0f,
    shift: Offset = Offset.Zero
) {
    val picture = when {
        fadeEdges -> skin.greeting
        LocalDarkTheme.current -> skin.twilight
        else -> skin.dawn
    }
    Box(modifier, contentAlignment = Alignment.CenterEnd) {
        Image(
            painterResource(picture), null,
            contentScale = ContentScale.Fit,
            alignment = Alignment.CenterEnd,
            modifier = Modifier.padding(end = if (fadeEdges) 5.dp else 18.dp)
                .fillMaxHeight(if (fadeEdges) .96f else .92f)
                .graphicsLayer {
                    transformOrigin = TransformOrigin(.6f, .9f)
                    scaleX = 1f + .055f * focus
                    scaleY = scaleX
                    translationX = shift.x * .25f
                    translationY = shift.y * .09f
                    if (fadeEdges) compositingStrategy = CompositingStrategy.Offscreen
                }.drawWithContent {
                    drawContent()
                    if (fadeEdges) drawRect(Brush.verticalGradient(
                        0f to Color.Black, .96f to Color.Black, 1f to Color.Transparent
                    ), blendMode = BlendMode.DstIn)
                }
        )
    }
}
