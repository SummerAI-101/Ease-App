package com.healthdiary.app.ui.expenses

import androidx.compose.runtime.*
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.ExpenseCurrency
import com.healthdiary.app.data.entity.ExpenseCategoryEntity
import com.healthdiary.app.data.entity.ExpenseEntryEntity
import com.healthdiary.app.data.entity.FoodRecordEntity
import com.healthdiary.app.ui.components.EaseToast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Adapter only: linked expenses use the exact same editor as manual ledger entries. */
@Composable
internal fun FoodExpenseEditSheet(container: AppContainer, food: FoodRecordEntity,
    state: ExpensesUiState, categories: List<ExpenseCategoryEntity>,
    onCreateCategory: (Boolean) -> Unit, onEditCategory: (ExpenseCategoryEntity) -> Unit,
    detailsOnly: Boolean = false,
    onSaved: (String, Boolean) -> Unit = { _, _ -> }, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val initial = remember(food) { ExpenseEntryEntity(date = food.date, amount = food.price ?: 0.0,
        category = food.expenseCategory, note = food.foodName, createdAt = food.createdAt, currency = "CNY") }
    ExpenseEditDialog(title = "编辑开销", start = "1900-01-01", end = "2100-12-31", initial = initial,
        initialCurrency = state.currency, categories = categories, detailsOnly = detailsOnly,
        onCurrencyChange = { currency -> scope.launch { container.settingsStore.setExpenseCurrency(currency) } },
        exchangeRateState = state.exchangeRate,
        onRefreshExchangeRate = { scope.launch { container.expenseExchangeRates.refresh(force = true) } },
        onCreateCategory = onCreateCategory, onEditCategory = onEditCategory,
        onConfirm = { amount, date, category, note, income, currency, done ->
            scope.launch {
                try {
                    container.repository.saveLinkedFoodExpense(food.id, initial.copy(amount = amount,
                        date = date, category = category, note = note, isIncome = if (income) 1 else 0,
                        currency = currency.name))
                    done(true)
                    onSaved(date, income)
                    EaseToast.showSuccess("已保存")
                } catch (cancelled: CancellationException) { throw cancelled }
                catch (error: Throwable) { done(false); EaseToast.showError(error.message ?: "保存失败 · 请重试") }
            }
        }, onDismiss = onDismiss)
}
