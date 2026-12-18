package uz.mylive.planner.core.common

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MinorUnitsTest {
    @Test
    fun parsesDecimalsExactly() {
        assertEquals(12_500_000L, MinorUnits.parse("125000"))
        assertEquals(12_500_050L, MinorUnits.parse("125000.5"))
        assertEquals(12_500_000L, MinorUnits.parse("125000.00"))
        assertEquals(-7L, MinorUnits.parse("-0.07"))
        assertEquals(12_500_000L, MinorUnits.parse("1.25E+5"))
        assertEquals(1_050L, MinorUnits.parse("10,5"))
        assertEquals(30L, MinorUnits.parse("0.3"))
    }

    @Test
    fun roundsHalfAwayFromZeroPastTwoDigits() {
        assertEquals(8L, MinorUnits.parse("0.075"))
        assertEquals(0L, MinorUnits.parse("0.004"))
        assertEquals(1L, MinorUnits.parse("0.005"))
        assertEquals(-1L, MinorUnits.parse("-0.005"))
        assertEquals(0L, MinorUnits.parse("0.0004"))
    }

    @Test
    fun rejectsGarbage() {
        assertNull(MinorUnits.parse(""))
        assertNull(MinorUnits.parse("."))
        assertNull(MinorUnits.parse("12a"))
        assertNull(MinorUnits.parse("99999999999999999999"))
    }

    @Test
    fun sumsAreExactWhereDoublesDrift() {
        // 0.1 + 0.2 != 0.3 in Double; in minor units it is.
        val sum = listOf("0.1", "0.2").sumOf { MinorUnits.parse(it)!! }
        assertEquals(MinorUnits.parse("0.3"), sum)
        assertEquals("0.30", MinorUnits.toDecimalString(sum))
        assertEquals("-12.05", MinorUnits.toDecimalString(-1_205L))
    }

    @Test
    fun groupsByCurrencyWithoutMixing() {
        data class Row(val c: String, val m: Long)
        val totals = listOf(Row("UZS", 100_00), Row("usd", 5_00), Row("UZS", 50_00)).sumMinorByCurrency({ it.c }, { it.m })
        assertEquals(mapOf("UZS" to 150_00L, "USD" to 5_00L), totals)
        assertEquals("150 soʻm · \$5", MoneyFormatter.formatTotals(totals))
    }

    @Test
    fun formatsCentsOnlyWhenPresent() {
        assertEquals("\$120.50", MoneyFormatter.formatMinor(12_050L, "USD"))
        assertEquals("1 001 soʻm", MoneyFormatter.formatMinor(100_050L, "UZS"))
        assertEquals("—", MoneyFormatter.formatTotals(emptyMap()))
    }
}
