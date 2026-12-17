package com.healthdiary.app.ui.profile

import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.healthdiary.app.R
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.icons.EaseIcons

@Composable
internal fun XiaoyiCareCard(enabled: Boolean?, notificationsAllowed: Boolean, onToggle: (Boolean) -> Unit, onAllowNotifications: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(20.dp), color = colors.primaryContainer.copy(alpha = .55f)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(42.dp).background(colors.primaryContainer, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                    Icon(EaseIcons.CareMessage, null, tint = colors.primary, modifier = Modifier.size(22.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("主动关心", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(if (enabled == false) R.string.care_off_intro else R.string.care_chat_intro),
                        style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                Switch(checked = enabled == true, onCheckedChange = onToggle, enabled = enabled != null,
                    modifier = Modifier.semantics { contentDescription = "主动关心开关" })
            }
            if (enabled == true && !notificationsAllowed) {
                TextButton(onClick = onAllowNotifications) {
                    Text(stringResource(R.string.care_allow_notifications))
                }
            }
        }
    }
}
