package uz.mylive.planner.feature.finance

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class FinanceParserTest {

    @Test
    fun parsesUzbekNaturalFinanceInputs() {
        val taxi = FinanceStore.parseUzbekFinanceText("taksi 25 ming")
        assertNotNull(taxi)
        assertEquals(25_000.0, taxi.first)
        assertEquals("EXPENSE", taxi.second)

        val salary = FinanceStore.parseUzbekFinanceText("maosh 5 mln")
        assertNotNull(salary)
        assertEquals(5_000_000.0, salary.first)
        assertEquals("INCOME", salary.second)
    }
}
