package com.healthdiary.app.ui.components

import com.healthdiary.app.ui.components.EaseText as Text

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle

/** A single text layout gives numbers and units a real shared baseline, including fallback runs. */
@Composable
fun MetricValue(value: String, unit: String, modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.titleLarge,
    color: Color = MaterialTheme.colorScheme.onSurface) {
    val unitStyle = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(buildAnnotatedString {
        append(value)
        if (unit.isNotBlank()) withStyle(unitStyle.toSpanStyle()) { append(" $unit") }
    }, modifier = modifier, style = style, color = color)
}
