package uz.mylive.planner.feature.today

import uz.mylive.planner.core.common.MoneyFormatter

/** What the Today money card shows; every figure comes from real records (AUD-009). */
data class TodayMoneyView(
    val spent: String,
    /** The server's daily safe spend, or null when it cannot be known (offline, or no budget set). */
    val allowed: String?,
    /** True when the server answered and no budget is set for the month. */
    val budgetMissing: Boolean,
)

/** Null means there is nothing to show yet: no accounts and nothing spent today. */
fun todayMoneyView(state: TodayUiState): TodayMoneyView? {
    val currency = state.primaryCurrency
    if (currency == null && state.todaySpentTotals.isEmpty()) return null
    val spent = if (state.todaySpentTotals.isEmpty()) MoneyFormatter.formatMinor(0L, currency ?: "UZS")
        else MoneyFormatter.formatTotals(state.todaySpentTotals)
    val summary = state.financeSummary
    val hasBudget = summary != null && summary.budgetLimitMinor > 0L
    return TodayMoneyView(
        spent = spent,
        allowed = if (hasBudget) MoneyFormatter.formatMinor(summary!!.dailySafeSpendMinor, summary.currency) else null,
        budgetMissing = summary != null && !hasBudget,
    )
}
