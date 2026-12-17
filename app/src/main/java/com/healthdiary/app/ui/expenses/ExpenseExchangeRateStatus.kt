package com.healthdiary.app.ui.expenses

import com.healthdiary.app.ui.components.EaseActivityDots
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import com.healthdiary.app.ui.components.EaseIcon as Icon
import com.healthdiary.app.ui.icons.EaseIcons
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.data.*
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.components.EaseAlertDialog
import com.healthdiary.app.ui.components.EaseText as Text

internal val LocalExpenseExchangeRate = staticCompositionLocalOf<ExpenseExchangeRate?> { null }
internal val LocalExpenseExchangeState = staticCompositionLocalOf { ExchangeRateState() }

@Composable
internal fun ExchangeRateDetailsDialog(state: ExchangeRateState, onRefresh: () -> Unit, onDismiss: () -> Unit) {
    EaseAlertDialog(onDismissRequest = onDismiss,
        title = { Text("参考汇率", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val rate = state.rate
            if (rate == null) Text(if (state.loading) "正在更新汇率…" else state.error ?: "尚未获取汇率", fontSize = 12.sp)
            else {
                ExpenseCurrency.entries.filter { it != ExpenseCurrency.CNY }.forEach { currency ->
                    val quote = rate.yuanValue(currency)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("1${currency.unit}", Modifier.weight(1f), fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(if (quote == null) "待更新" else
                            "¥ ${quote.setScale(6, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()}",
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Text("${rate.date} · Frankfurter${if (state.error != null) " · 缓存" else ""}",
                    fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .65f))
            }
        }
    }, confirmButton = { TextButton(onClick = onRefresh, enabled = !state.loading) {
        if (state.loading) EaseActivityDots(Modifier.size(12.dp))
        else Icon(EaseIcons.Loop, null, Modifier.size(12.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(5.dp))
        Text(if (state.loading) "更新中" else "刷新汇率", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    } }, dismissButton = { TextButton(onClick = onDismiss) {
        Text("关闭", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    } })
}

@Composable
internal fun ExpenseExchangeRateStatus(state: ExchangeRateState, onRefresh: () -> Unit,
    modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Text(if (state.loading) "汇率更新中" else "汇率详情", modifier.clickable { open = true }.padding(4.dp),
        fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (open) ExchangeRateDetailsDialog(state, onRefresh, { open = false })
}

@Composable
internal fun ExpenseConversionUnavailable(title: String, currency: ExpenseCurrency, state: ExchangeRateState,
    onBack: () -> Unit, onCurrencyChange: (ExpenseCurrency) -> Unit, onRefresh: () -> Unit,
    onDetails: () -> Unit, onAdd: () -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        SubTopBar(title, onBack, actions = { ExpenseCurrencyToggle(currency, onCurrencyChange,
            exchangeState = state, onRefresh = onRefresh) })
        Text(if (state.loading) "正在获取汇率…" else "汇率暂不可用，可按记录币种查看明细。", Modifier.padding(20.dp),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        com.healthdiary.app.ui.components.EasePrimaryButton("记一笔", onAdd, Modifier.padding(horizontal = 20.dp))
        TextButton(onClick = onDetails, modifier = Modifier.padding(horizontal = 12.dp)) { Text("全部明细") }
        TextButton(onClick = onRefresh, enabled = !state.loading, modifier = Modifier.padding(horizontal = 12.dp)) { Text("重试") }
    }
}
