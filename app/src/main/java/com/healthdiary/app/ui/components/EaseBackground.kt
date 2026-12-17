package com.healthdiary.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.healthdiary.app.ui.theme.BgTexture
import com.healthdiary.app.ui.theme.LocalEaseTokens
import com.healthdiary.app.ui.theme.PaperGrainInk
import com.healthdiary.app.ui.theme.rememberBgTextureBrush

/** Shared backdrop for the built-in themes. */
@Composable
fun EaseBackground(
    grainOverride: BgTexture? = null,
    modifier: Modifier = Modifier
) {
    val tokens = LocalEaseTokens.current
    val base = tokens.bgGradient
    val glows = tokens.glows
    // 主题自带哪一种纸；用户显式选过就听用户的
    val texture = grainOverride ?: tokens.grain
    val grainAlpha = if (grainOverride != null && texture.isPaper) .45f else tokens.grainAlpha
    val dark = com.healthdiary.app.ui.theme.LocalDarkTheme.current
    // ⚠️ 画刷内部是一张 256×256 的位图，**不能每帧重建**，所以必须走 remember 缓存。
    // 基色给的是不透明的暖棕 [PaperGrainInk]：不透明度由外面的 grainAlpha 统一控制，
    // 写进色值里是无效的（绘制器会把低于 78% 的 alpha 一律抬到 78%）。
    val grainBrush = rememberBgTextureBrush(texture, PaperGrainInk)

    Box(
        modifier
            .fillMaxSize()
            .drawBehind {
                // 三档同色的渐变（纸感）在这里画出来就是一块平底，
                // 也走同一条绘制路径，不用为「平的」单开分支
                drawRect(Brush.verticalGradient(base))
                if (texture.isPaper && !dark) drawRect(texture.paperColor)

                glows.forEach { g ->
                    // ⚠️ 每团光都**画到透明**（不是画一个纯色圆）：柔光的边缘必须是化开的，
                    // 硬边会在卡片底下露出一圈圆弧
                    val r = size.width * g.radius
                    val c = Offset(size.width * g.centerX, size.height * g.centerY)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(g.color, Color.Transparent),
                            center = c,
                            radius = r
                        ),
                        radius = r,
                        center = c
                    )
                }

                if (grainBrush != null && grainAlpha > 0f) {
                    // 整体压淡由这一句负责。**不要把 alpha 写进色值**，见上面的说明
                    drawRect(brush = grainBrush, alpha = grainAlpha)
                }
            }
    )
}
