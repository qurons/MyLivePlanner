package uz.mylive.planner.core.common

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CommonUtilsTest {

    @Test
    fun formatsUzsWithSpaces() {
        assertEquals("1 250 000 soʻm", MoneyFormatter.formatMinor(125_000_000L, "UZS"))
        assertEquals("-45 000 soʻm", MoneyFormatter.formatMinor(-4_500_000L, "UZS"))
        assertEquals("\$120", MoneyFormatter.formatMinor(12_000L, "USD"))
    }

    @Test
    fun generatesValidUuidV7() {
        val id = UuidV7.generate(1_700_000_000_000L)
        assertEquals(36, id.length)
        assertEquals('7', id[14])
        assertTrue(id[19] in setOf('8', '9', 'a', 'b'))
    }
}
