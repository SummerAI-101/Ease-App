package com.healthdiary.app.ui.assessment

import com.healthdiary.app.ui.components.EaseActivityDots
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.healthdiary.app.R
import com.healthdiary.app.ui.components.EaseText as Text

internal fun personaTraitIllustration(kind: String): Int =
    com.healthdiary.app.ui.theme.MemberSkin.XIAOYI.scenes.forTrait(kind)

@Composable
internal fun PersonaPortrait(kind: String, label: String, modifier: Modifier = Modifier) {
    val skin = com.healthdiary.app.ui.theme.LocalMemberSkin.current
        ?: com.healthdiary.app.ui.theme.MemberSkin.XIAOYI
    com.healthdiary.app.ui.theme.MemberSkinSceneArtwork(
        skin,
        skin.scenes.forTrait(kind),
        modifier.semantics { contentDescription = label }
    )
}

@Composable
internal fun PersonaTraitGallery(traits: List<PersonaTrait>) {
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("记录标签", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(end = 16.dp)) {
            items(traits, key = { it.kind }) { trait ->
                var revealed by remember(trait.kind) { mutableStateOf(!trait.private) }
                Column(Modifier.width(244.dp).padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (revealed) {
                        PersonaPortrait(trait.kind, trait.title, Modifier.fillMaxWidth().height(190.dp))
                        Text(trait.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        Text(trait.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (trait.private) TextButton({ revealed = false }) { Text("收起私密标签") }
                    } else {
                        Box(Modifier.fillMaxWidth().height(190.dp).clickable { revealed = true }, contentAlignment = Alignment.Center) {
                            Text("点开查看你的私密标签", style = MaterialTheme.typography.bodyMedium)
                        }
                        Text("仅在这里查看", style = MaterialTheme.typography.titleMedium)
                        Text("不会自动带入分享图", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
internal fun PersonaCard(
    tag: String?,
    note: String?,
    busy: Boolean,
    expanded: Boolean = false,
    traits: List<PersonaTrait> = emptyList()
) {
    Column(Modifier.fillMaxWidth()) {
        if (tag != null) {
            Text(
                tag,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            if (!note.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else if (busy) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                EaseActivityDots(Modifier.size(16.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    "正在根据这段时间的记录生成…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            Text(
                note ?: "记录几天后，这里会生成你的阶段人格标签",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (expanded && traits.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            PersonaTraitGallery(traits)
        }
    }
}
