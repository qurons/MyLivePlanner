package uz.mylive.planner.feature.finance

import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import uz.mylive.planner.core.network.BudgetDto
import uz.mylive.planner.core.network.CategoryDto
import uz.mylive.planner.core.network.FinanceSummaryDto
import uz.mylive.planner.core.network.RemoteTransactionDto
import uz.mylive.planner.core.network.SavingsGoalDto
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FinanceRemoteTest {

    @Test
    fun budgetSpentCountsOnlyThisCategorysExpensesInBaseCurrency() {
        val items = buildBudgetItems(
            budgets = listOf(BudgetDto("b1", "food", "2026-12", 1_000_000_00L), BudgetDto("b2", "taxi", "2026-12", 300_000_00L)),
            categories = listOf(CategoryDto("food", "Oziq-ovqat"), CategoryDto("taxi", "Transport")),
            monthTransactions = listOf(
                RemoteTransactionDto("t1", "EXPENSE", 10_00L, amountBaseMinor = 127_000_00L, currency = "USD", categoryId = "food"),
                RemoteTransactionDto("t2", "EXPENSE", 50_000_00L, amountBaseMinor = 50_000_00L, categoryId = "food"),
                RemoteTransactionDto("t3", "INCOME", 900_000_00L, amountBaseMinor = 900_000_00L, categoryId = "food"),
                RemoteTransactionDto("t4", "EXPENSE", 20_000_00L, amountBaseMinor = 20_000_00L, categoryId = null),
                // Not converted: never added as if it were soʻm.
                RemoteTransactionDto("t5", "EXPENSE", 5_00L, amountBaseMinor = null, currency = "USD", categoryId = "food"),
            ),
        )
        assertEquals(listOf(
            CategoryBudgetItem("Oziq-ovqat", 177_000_00L, 1_000_000_00L, "UZS"),
            CategoryBudgetItem("Transport", 0L, 300_000_00L, "UZS"),
        ), items)
    }

    @Test
    fun monthlyRequiredSpreadsTheRestOverTheMonthsLeft() {
        val today = LocalDate(2026, 12, 18)
        val goal = SavingsGoalDto("s1", "Zaxira", targetMinor = 30_000_000_00L, currentMinor = 12_000_000_00L, dueDate = "2027-12-18")
        assertEquals(1_500_000_00L, monthlyRequired(goal, today)) // 18 mln over 12 months
        assertEquals(18_000_000_00L, monthlyRequired(goal.copy(dueDate = "2026-12-01"), today)) // overdue: all now
        assertEquals(333_334_00L, monthlyRequired(goal.copy(targetMinor = 13_000_000_00L, dueDate = "2027-03-18"), today)) // rounded up
        assertNull(monthlyRequired(goal.copy(dueDate = null), today))
        assertNull(monthlyRequired(goal.copy(currentMinor = 30_000_000_00L), today))
    }

    @Test
    fun serverMoneyIsReadExactlyFromJsonNumbers() {
        val json = Json { ignoreUnknownKeys = true }
        val tx = json.decodeFromString<RemoteTransactionDto>(
            """{"id":"t","type":"EXPENSE","amount":0.10,"amountBase":1285.07,"currency":"USD"}"""
        )
        assertEquals(10L, tx.amountMinor)
        assertEquals(1_285_07L, tx.amountBaseMinor)
        val summary = json.decodeFromString<FinanceSummaryDto>(
            """{"currency":"UZS","totalIncome":0,"totalExpense":45000.00,"totalBalance":1.25E+7,"monthlyBudgetLimit":0,"monthlyBudgetRemaining":0,"dailySafeSpend":0}"""
        )
        assertEquals(45_000_00L, summary.expenseMinor)
        assertEquals(12_500_000_00L, summary.balanceMinor)
    }
}
