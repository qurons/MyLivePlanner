package uz.mylive.planner.feature.finance

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class FinanceParserTest {

    @Test
    fun parsesUzbekNaturalFinanceInputsExactly() {
        val taxi = parseUzbekFinanceText("taksi 25 ming")
        assertNotNull(taxi)
        assertEquals(25_000_00L, taxi.first)
        assertEquals("EXPENSE", taxi.second)

        val salary = parseUzbekFinanceText("maosh 5 mln")
        assertNotNull(salary)
        assertEquals(5_000_000_00L, salary.first)
        assertEquals("INCOME", salary.second)

        assertEquals(12_500_00L, parseUzbekFinanceText("kofe 12,5k")?.first)
        assertEquals(1_250_000_00L, parseUzbekFinanceText("1.25 mln ijara")?.first)
        assertNull(parseUzbekFinanceText("0 ming"))
        assertNull(parseUzbekFinanceText("raqamsiz"))
    }
}
