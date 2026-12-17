package com.healthdiary.app.ui.sticker

import com.healthdiary.app.ui.components.EaseActivityDots
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.lerp
import com.healthdiary.app.ui.icons.EaseGlyph
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.components.EaseIcon as Icon
import com.healthdiary.app.ui.components.EasePrimaryButton
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.icons.EaseIcons

@Composable
internal fun DailyStickerPreview(
    bitmap: ImageBitmap?,
    loading: Boolean,
    saving: Boolean,
    onAdjust: () -> Unit,
    onRetake: () -> Unit,
    onReplace: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val canvasShape = RoundedCornerShape(24.dp)
    val board = lerp(colors.surface, colors.primaryContainer, .30f)
    val dot = colors.onPrimaryContainer.copy(alpha = .10f)
    Column(
        modifier.fillMaxWidth().navigationBarsPadding().padding(start = 18.dp, end = 18.dp, top = 7.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            Modifier.weight(1f).fillMaxWidth().clip(canvasShape).background(board)
                .border(1.dp, colors.outlineVariant.copy(alpha = .60f), canvasShape),
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.matchParentSize()) {
                val gap = 16.dp.toPx()
                val columns = (size.width / gap).toInt()
                val rows = (size.height / gap).toInt()
                val startX = (size.width - (columns - 1) * gap) / 2
                val startY = (size.height - (rows - 1) * gap) / 2
                for (row in 0 until rows) {
                    for (column in 0 until columns) {
                        drawCircle(dot, radius = .85.dp.toPx(), center = Offset(startX + column * gap, startY + row * gap))
                    }
                }
            }
            when {
                loading -> Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    EaseActivityDots(Modifier.size(28.dp))
                    Text("正在生成贴纸…", style = MaterialTheme.typography.labelMedium)
                }
                bitmap != null -> Image(
                    bitmap, contentDescription = "贴纸预览", contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth(.82f).fillMaxHeight(.84f)
                )
                else -> Column(
                    Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(EaseIcons.Image, null, Modifier.size(28.dp), tint = colors.onSurfaceVariant)
                    Text("没找到清晰的主体", style = MaterialTheme.typography.titleSmall)
                    Text("可以调整轮廓 或换一张照片", textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StickerPreviewTool("调整轮廓", EaseIcons.Edit, !loading && !saving, Modifier.weight(1f), onAdjust)
            StickerPreviewTool("重拍", EaseIcons.PhotoCamera, !saving, Modifier.weight(1f), onRetake)
            StickerPreviewTool("换图", EaseIcons.PhotoLibrary, !saving, Modifier.weight(1f), onReplace)
        }
        EasePrimaryButton(
            if (saving) "正在保存…" else "放进今天的笔记", onSave,
            modifier = Modifier.fillMaxWidth(), enabled = bitmap != null && !loading && !saving
        )
    }
}

@Composable
private fun StickerPreviewTool(
    label: String,
    icon: EaseGlyph,
    enabled: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    val ink = colors.onSurfaceVariant.copy(alpha = if (enabled) 1f else .45f)
    Column(
        modifier.heightIn(min = 56.dp).clip(shape).background(colors.surface)
            .border(1.dp, colors.outlineVariant.copy(alpha = .60f), shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
    ) {
        Icon(icon, null, Modifier.size(18.dp), tint = ink)
        Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium,
            color = ink, textAlign = TextAlign.Center)
    }
}
