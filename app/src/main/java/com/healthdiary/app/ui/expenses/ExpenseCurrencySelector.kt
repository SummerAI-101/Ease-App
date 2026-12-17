package com.healthdiary.app.ui.expenses

import com.healthdiary.app.ui.components.EaseToolbarButton

import androidx.compose.material3.IconButton
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.healthdiary.app.data.ExpenseCurrency
import com.healthdiary.app.ui.components.EaseIcon as Icon
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.data.ExchangeRateState
import com.healthdiary.app.ui.components.EaseText as Text

internal val LocalExpenseCurrency = staticCompositionLocalOf { ExpenseCurrency.CNY }

@Composable
internal fun ExpenseCurrencyToggle(
    currency: ExpenseCurrency,
    onSelect: (ExpenseCurrency) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    exchangeState: ExchangeRateState = LocalExpenseExchangeState.current,
    onRefresh: () -> Unit = {}
) {
    var expanded by remember { mutableStateOf(false) }
    var details by remember { mutableStateOf(false) }
    Box {
        EaseToolbarButton(EaseIcons.Loop, "切换显示币种", { expanded = true }, enabled = enabled,
            modifier = modifier.semantics { stateDescription = "显示${currency.label}" })
        com.healthdiary.app.ui.components.EaseGlassDropdownMenu(expanded, { expanded = false }) {
            Text("显示币种", Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ExpenseCurrency.entries.forEach { option ->
                CurrencyOption(option, currency == option) { expanded = false; onSelect(option) }
            }
            HorizontalDivider(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .4f))
            Surface(onClick = { expanded = false; details = true }, color = androidx.compose.ui.graphics.Color.Transparent,
                modifier = Modifier.width(138.dp)) {
                Text("汇率详情", Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .75f))
            }
        }
    }
    if (details) ExchangeRateDetailsDialog(exchangeState, onRefresh, { details = false })
}

@Composable
internal fun CurrencyOption(currency: ExpenseCurrency, selected: Boolean, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = Modifier.width(138.dp).padding(horizontal = 6.dp, vertical = 1.dp),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = .10f) else androidx.compose.ui.graphics.Color.Transparent) {
        Row(Modifier.heightIn(min = 36.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(currency.symbol, Modifier.width(29.dp), fontSize = 11.sp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .7f))
            Text(currency.label, fontSize = 12.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface)
        }
    }
}
