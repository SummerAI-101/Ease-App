package com.healthdiary.app.ui.fonts

import com.healthdiary.app.ui.components.EaseText as Text

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Visual treatments are explicit; a category is not a mode button. */
enum class ChoiceAppearance { TEXT, UNDERLINE, COMPACT }

@Composable
fun FontChoice(label: String, selected: Boolean, family: androidx.compose.ui.text.font.FontFamily? = null,
    appearance: ChoiceAppearance = ChoiceAppearance.COMPACT, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val ink by animateColorAsState(if (selected) colors.primary else colors.onSurface, tween(180), label = "choiceInk")
    // The full 48dp region remains interactive while the visible capsule is smaller.
    Box(Modifier.selectable(selected, role = Role.RadioButton, onClick = onClick)
        .heightIn(min = 48.dp).widthIn(min = 48.dp).padding(horizontal = 6.dp, vertical = 6.dp),
        contentAlignment = androidx.compose.ui.Alignment.Center) {
        Column(Modifier.clip(RoundedCornerShape(16.dp))
            .background(if (selected && appearance == ChoiceAppearance.COMPACT) colors.primary.copy(alpha = .10f) else Color.Transparent)
            .padding(horizontal = if (appearance == ChoiceAppearance.COMPACT) 10.dp else 8.dp, vertical = 4.dp),
            horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
            com.healthdiary.app.ui.components.EaseCompactText(label, color = ink, fontFamily = family,
                fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.SemiBold else androidx.compose.ui.text.font.FontWeight.Normal,
                style = MaterialTheme.typography.labelLarge)
            if (appearance == ChoiceAppearance.UNDERLINE) Box(Modifier.padding(top = 4.dp).size(18.dp, 2.dp)
                .background(if (selected) colors.primary else Color.Transparent, RoundedCornerShape(1.dp)))
        }
    }
}

@Composable
fun FontPreviewButton(enabled: Boolean = true) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .97f else 1f, tween(160), label = "fontPreviewPress")
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var feedback by remember { mutableStateOf(false) }
    var feedbackJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    Column {
        Button(onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            feedbackJob?.cancel()
            feedbackJob = scope.launch { feedback = true; delay(1000); feedback = false }
        }, enabled = enabled, interactionSource = interaction,
            modifier = Modifier.graphicsLayer { scaleX = scale; scaleY = scale }) {
            Text("开始记录")
        }
        if (feedback) Text("预览效果", style = MaterialTheme.typography.labelSmall)
    }
}
