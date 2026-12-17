package com.healthdiary.app.ui.plan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.healthdiary.app.R
import com.healthdiary.app.ui.components.DesignSegments
import com.healthdiary.app.ui.components.EaseText
import com.healthdiary.app.util.DateUtils
import java.time.LocalDate

internal enum class WeightTrendRange(val label: Int, private val days: Long?) {
    WEEK(R.string.weight_trend_week, 7),
    MONTH(R.string.weight_trend_month, 30),
    ALL(R.string.weight_trend_all, null);

    fun startDate(today: LocalDate): String? = days?.let { today.minusDays(it - 1).toString() }
}

@Composable
internal fun WeightTrendRangePicker(
    range: WeightTrendRange,
    onSelect: (WeightTrendRange) -> Unit,
    firstDate: String?,
    lastDate: String?
) {
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        DesignSegments(
            labels = WeightTrendRange.entries.map { stringResource(it.label) },
            selected = range.ordinal,
            onSelect = { onSelect(WeightTrendRange.entries[it]) }
        )
        if (firstDate != null && lastDate != null) {
            val interval = when {
                firstDate == lastDate -> DateUtils.display(firstDate)
                firstDate.take(4) != lastDate.take(4) -> "$firstDate – $lastDate"
                else -> "${DateUtils.display(firstDate)} – ${DateUtils.display(lastDate)}"
            }
            EaseText(interval, Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, translate = false)
        }
    }
}
