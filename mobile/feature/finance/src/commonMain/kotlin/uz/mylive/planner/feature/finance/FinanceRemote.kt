package uz.mylive.planner.feature.finance

import kotlinx.datetime.LocalDate
import kotlinx.datetime.monthsUntil
import uz.mylive.planner.core.network.BudgetDto
import uz.mylive.planner.core.network.CategoryDto
import uz.mylive.planner.core.network.RemoteTransactionDto
import uz.mylive.planner.core.network.SavingsGoalDto

/**
 * Spent per budget = this month's expenses in that category, in the base currency (the server's
 * converted `amountBase`). A transaction without a converted amount is left out rather than added
 * in a foreign currency.
 */
fun buildBudgetItems(
    budgets: List<BudgetDto>,
    categories: List<CategoryDto>,
    monthTransactions: List<RemoteTransactionDto>,
): List<CategoryBudgetItem> {
    val names = categories.associate { it.id to it.name }
    val spentByCategory = monthTransactions
        .filter { it.type == "EXPENSE" && it.categoryId != null && it.amountBaseMinor != null }
        .groupBy { it.categoryId!! }
        .mapValues { (_, txs) -> txs.sumOf { it.amountBaseMinor!! } }
    return budgets.map { b ->
        CategoryBudgetItem(
            category = names[b.categoryId] ?: "—",
            spentMinor = spentByCategory[b.categoryId] ?: 0L,
            limitMinor = b.limitMinor,
            currency = b.currency,
        )
    }
}

/**
 * What must be saved each month to reach the target by the due date, in minor units, rounded up
 * to a whole unit. No due date, or already reached, gives null (nothing to show); a past or
 * current-month due date asks for the whole rest.
 */
fun monthlyRequired(goal: SavingsGoalDto, today: LocalDate): Long? {
    val left = goal.targetMinor - goal.currentMinor
    if (left <= 0L) return null
    val due = goal.dueDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
    val months = today.monthsUntil(due).coerceAtLeast(1).toLong()
    val perMonth = (left + months - 1) / months
    val unit = 100L
    return (perMonth + unit - 1) / unit * unit
}

fun buildSavingsItems(goals: List<SavingsGoalDto>, today: LocalDate): List<SavingsGoalItem> =
    goals.map { SavingsGoalItem(it.title, it.currentMinor, it.targetMinor, it.currency, monthlyRequired(it, today)) }
