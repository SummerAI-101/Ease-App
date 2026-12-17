package com.healthdiary.app.ui.diet

import com.healthdiary.app.ui.components.EaseIcon as Icon
import com.healthdiary.app.ui.icons.EaseIcons
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.healthdiary.app.ui.icons.EaseGlyph
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.EaseText as Text

/** Window-anchored sheet: its position is independent of the preview and scroll offset. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StickerToolsSheet(onDismiss: () -> Unit, onEdit: () -> Unit, onRetry: () -> Unit) {
    AppBottomSheet(onDismiss = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, bottom = 24.dp)) {
            Text("贴纸", Modifier.padding(bottom = 20.dp), style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                StickerTool("编辑贴纸", "调整保留区域", EaseIcons.Edit,
                    Color(0xFFEEF1FF), Color(0xFFE4E9FF), Color(0xFF6174B7), onEdit, Modifier.weight(1f))
                StickerTool("重新处理", "重新生成贴纸", EaseIcons.Refresh,
                    Color(0xFFFFF1F3), Color(0xFFF4E5F1), Color(0xFFA57296), onRetry, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StickerTool(title: String, caption: String, icon: EaseGlyph,
    top: Color, bottom: Color, accent: Color, onClick: () -> Unit, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(26.dp))
        .background(Brush.verticalGradient(listOf(top, bottom))).clickable(onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(52.dp).clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = .85f)),
            contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(25.dp), tint = accent)
        }
        Text(title, color = Color(0xFF373B50), style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold)
        Text(caption, color = accent, style = MaterialTheme.typography.labelSmall)
    }
}
