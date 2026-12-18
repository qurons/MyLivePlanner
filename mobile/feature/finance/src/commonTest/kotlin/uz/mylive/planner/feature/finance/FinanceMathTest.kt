package uz.mylive.planner.feature.finance

import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import uz.mylive.planner.core.database.AccountEntity
import uz.mylive.planner.core.database.TransactionEntity
import kotlin.test.Test
import kotlin.test.assertEquals

class FinanceMathTest {
    private val tz = TimeZone.of("Asia/Tashkent")
    private fun at(y: Int, m: Int, d: Int) = LocalDate(y, m, d).atStartOfDayIn(tz).toEpochMilliseconds()
    private fun tx(id: String, type: String, minor: Long, at: Long, currency: String = "UZS") =
        TransactionEntity(id = id, accountId = "a", type = type, amountMinor = minor, currency = currency, occurredAt = at, updatedAt = at)

    @Test
    fun balancesInDifferentCurrenciesAreNotAddedTogether() {
        val accounts = listOf(
            AccountEntity(id = "1", name = "Naqd", currency = "UZS", balanceMinor = 1_000_000_00L, updatedAt = 0),
            AccountEntity(id = "2", name = "Karta", currency = "USD", balanceMinor = 150_00L, updatedAt = 0),
            AccountEntity(id = "3", name = "Bank", currency = "UZS", balanceMinor = 200_000_00L, updatedAt = 0),
        )
        assertEquals(mapOf("UZS" to 1_200_000_00L, "USD" to 150_00L), balanceTotals(accounts))
    }

    @Test
    fun monthExpenseCountsOnlyThatMonthsExpenses() {
        val range = monthRange(LocalDate(2026, 12, 18), tz)
        val txs = listOf(
            tx("nov", "EXPENSE", 1_000_00L, at(2026, 11, 30) + 23 * 3_600_000L), // 30 Nov 23:00 Tashkent
            tx("dec1", "EXPENSE", 2_000_00L, at(2026, 12, 1)),                 // first moment of December
            tx("dec", "EXPENSE", 3_000_00L, at(2026, 12, 18)),
            tx("usd", "EXPENSE", 5_00L, at(2026, 12, 18), currency = "USD"),
            tx("inc", "INCOME", 9_000_00L, at(2026, 12, 18)),
            tx("jan", "EXPENSE", 4_000_00L, at(2027, 1, 1)),                   // next month starts here
        )
        assertEquals(mapOf("UZS" to 5_000_00L, "USD" to 5_00L), expenseTotals(txs, range))
    }

    @Test
    fun dayRangeIsTheLocalDay() {
        val range = dayRange(LocalDate(2026, 12, 18), tz)
        val txs = listOf(
            tx("before", "EXPENSE", 1_00L, at(2026, 12, 18) - 1),
            tx("in", "EXPENSE", 2_00L, at(2026, 12, 18) + 1),
            tx("after", "EXPENSE", 4_00L, at(2026, 12, 19)),
        )
        assertEquals(mapOf("UZS" to 2_00L), expenseTotals(txs, range))
    }
}
