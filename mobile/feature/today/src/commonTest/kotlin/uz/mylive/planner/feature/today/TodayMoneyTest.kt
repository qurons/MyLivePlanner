package uz.mylive.planner.feature.today

import uz.mylive.planner.core.network.FinanceSummaryDto
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TodayMoneyTest {

    @Test
    fun noRecordsShowsTheEmptyStateNotSampleNumbers() {
        assertNull(todayMoneyView(TodayUiState()))
    }

    @Test
    fun spentComesFromRecordsAndAllowedOnlyFromABudget() {
        val noBudget = FinanceSummaryDto(currency = "UZS", budgetLimitMinor = 0L, dailySafeSpendMinor = 0L)
        val view = todayMoneyView(TodayUiState(primaryCurrency = "UZS", financeSummary = noBudget))!!
        assertEquals("0 soʻm", view.spent)
        assertNull(view.allowed)
        assertEquals(true, view.budgetMissing)

        val withBudget = FinanceSummaryDto(currency = "UZS", budgetLimitMinor = 3_000_000_00L, dailySafeSpendMinor = 85_000_00L)
        val spending = todayMoneyView(
            TodayUiState(todaySpentTotals = mapOf("UZS" to 45_000_00L, "USD" to 3_50L), primaryCurrency = "UZS", financeSummary = withBudget)
        )!!
        assertEquals("45 000 soʻm · \$3.50", spending.spent)
        assertEquals("85 000 soʻm", spending.allowed)
    }

    @Test
    fun offlineLeavesAllowedUnknownWithoutClaimingNoBudget() {
        val view = todayMoneyView(TodayUiState(primaryCurrency = "USD"))!!
        assertEquals("\$0", view.spent)
        assertNull(view.allowed)
        assertEquals(false, view.budgetMissing)
    }
}
