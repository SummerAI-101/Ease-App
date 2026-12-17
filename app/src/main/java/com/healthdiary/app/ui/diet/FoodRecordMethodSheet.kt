package com.healthdiary.app.ui.diet

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import com.healthdiary.app.ui.icons.EaseGlyph
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.ui.components.*
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.MealType

@Composable
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
internal fun FoodRecordMethodSheet(meal: String, date: String, onCamera: () -> Unit, onText: () -> Unit, onDismiss: () -> Unit) {
    AppBottomSheet(onDismiss = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
            SheetHeader("添加记录", onDismiss)
            Text("${if (date == DateUtils.today()) "今天" else date} · ${MealType.label(meal)}",
                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 20.dp))
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MethodCard(EaseIcons.PhotoCamera, "拍照记录", "识别照片里的食物", onCamera)
                MethodCard(EaseIcons.EditNote, "文字记录", "搜索食物并添加", onText)
            }
        }
    }
}

@Composable
private fun MethodCard(icon: EaseGlyph, title: String, description: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).clip(RoundedCornerShape(14.dp))
            .background(lerp(colors.surface, colors.primary, .06f))
            .clickable(role = Role.Button, onClick = onClick).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp))
            .background(colors.primary.copy(alpha = .10f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(22.dp), tint = colors.primary)
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(description, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        }
        Icon(EaseIcons.KeyboardArrowRight, null, Modifier.size(17.dp), tint = colors.primary)
    }
}
