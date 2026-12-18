package uz.mylive.planner.feature.today

import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals

class SyncTimeFormatJvmTest {
    private fun ms(t: LocalDateTime) = t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Test
    fun sameDayShowsOnlyTime() {
        val now = LocalDateTime.of(2026, 12, 18, 18, 0)
        assertEquals("09:05", formatLocalSyncTime(ms(now.withHour(9).withMinute(5)), ms(now)))
    }

    @Test
    fun otherDayShowsDateAndTime() {
        val now = LocalDateTime.of(2026, 12, 18, 18, 0)
        assertEquals("17.12.2026 23:59", formatLocalSyncTime(ms(LocalDateTime.of(2026, 12, 17, 23, 59)), ms(now)))
    }
}
