package uz.mylive.planner.feature.finance

import kotlinx.datetime.LocalDate
import uz.mylive.planner.core.network.BudgetDto
import uz.mylive.planner.core.network.CategoryDto
import uz.mylive.planner.core.network.RemoteTransactionDto
import uz.mylive.planner.core.network.SavingsGoalDto
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FinanceRemoteTest {

    @Test
    fun budgetSpentCountsOnlyThisCategorysExpensesInBaseCurrency() {
        val items = buildBudgetItems(
            budgets = listOf(BudgetDto("b1", "food", "2026-12", 1_000_000.0), BudgetDto("b2", "taxi", "2026-12", 300_000.0)),
            categories = listOf(CategoryDto("food", "Oziq-ovqat"), CategoryDto("taxi", "Transport")),
            monthTransactions = listOf(
                RemoteTransactionDto("t1", "EXPENSE", 10.0, amountBase = 127_000.0, categoryId = "food"), // paid in USD
                RemoteTransactionDto("t2", "EXPENSE", 50_000.0, categoryId = "food"),
                RemoteTransactionDto("t3", "INCOME", 900_000.0, categoryId = "food"),
                RemoteTransactionDto("t4", "EXPENSE", 20_000.0, categoryId = null),
            ),
        )
        assertEquals(listOf(
            CategoryBudgetItem("Oziq-ovqat", 177_000.0, 1_000_000.0),
            CategoryBudgetItem("Transport", 0.0, 300_000.0),
        ), items)
    }

    @Test
    fun monthlyRequiredSpreadsTheRestOverTheMonthsLeft() {
        val today = LocalDate(2026, 12, 18)
        val goal = SavingsGoalDto("s1", "Zaxira", targetAmount = 30_000_000.0, currentAmount = 12_000_000.0, dueDate = "2027-12-18")
        assertEquals(1_500_000.0, monthlyRequired(goal, today)) // 18 mln over 12 months
        assertEquals(18_000_000.0, monthlyRequired(goal.copy(dueDate = "2026-12-01"), today)) // overdue: all now
        assertNull(monthlyRequired(goal.copy(dueDate = null), today))
        assertNull(monthlyRequired(goal.copy(currentAmount = 30_000_000.0), today))
    }
}
