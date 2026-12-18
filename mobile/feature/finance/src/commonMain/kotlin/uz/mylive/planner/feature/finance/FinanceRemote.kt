package uz.mylive.planner.feature.finance

import kotlinx.datetime.LocalDate
import kotlinx.datetime.monthsUntil
import uz.mylive.planner.core.network.BudgetDto
import uz.mylive.planner.core.network.CategoryDto
import uz.mylive.planner.core.network.RemoteTransactionDto
import uz.mylive.planner.core.network.SavingsGoalDto

/** Spent per budget = this month's expenses in that category, in the base currency. */
fun buildBudgetItems(
    budgets: List<BudgetDto>,
    categories: List<CategoryDto>,
    monthTransactions: List<RemoteTransactionDto>,
): List<CategoryBudgetItem> {
    val names = categories.associate { it.id to it.name }
    val spentByCategory = monthTransactions
        .filter { it.type == "EXPENSE" && it.categoryId != null }
        .groupBy { it.categoryId!! }
        .mapValues { (_, txs) -> txs.sumOf { it.amountBase ?: it.amount } }
    return budgets.map { b ->
        CategoryBudgetItem(
            category = names[b.categoryId] ?: "—",
            spent = spentByCategory[b.categoryId] ?: 0.0,
            limit = b.limitAmount,
        )
    }
}

/**
 * What must be saved each month to reach the target by the due date. No due date, or already
 * reached, gives null (nothing to show); a past or current-month due date asks for the whole rest.
 */
fun monthlyRequired(goal: SavingsGoalDto, today: LocalDate): Double? {
    val left = goal.targetAmount - goal.currentAmount
    if (left <= 0.0) return null
    val due = goal.dueDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
    val months = today.monthsUntil(due).coerceAtLeast(1)
    return kotlin.math.ceil(left / months)
}

fun buildSavingsItems(goals: List<SavingsGoalDto>, today: LocalDate): List<SavingsGoalItem> =
    goals.map { SavingsGoalItem(it.title, it.currentAmount, it.targetAmount, monthlyRequired(it, today)) }
