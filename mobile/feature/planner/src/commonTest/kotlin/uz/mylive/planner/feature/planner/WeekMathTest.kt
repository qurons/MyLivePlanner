package uz.mylive.planner.feature.planner

import kotlinx.datetime.LocalDate
import uz.mylive.planner.core.database.TaskEntity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WeekMathTest {
    private fun task(id: String, due: String?, quadrant: String = "Q2", status: String = "TODO") =
        TaskEntity(id = id, title = id, dueDate = due, quadrant = quadrant, status = status, updatedAt = 0)

    @Test
    fun weekStartsOnMonday() {
        assertEquals(LocalDate(2026, 12, 14), isoWeekStart(LocalDate(2026, 12, 18))) // Friday
        assertEquals(LocalDate(2026, 12, 14), isoWeekStart(LocalDate(2026, 12, 14))) // Monday
        assertEquals(LocalDate(2026, 12, 14), isoWeekStart(LocalDate(2026, 12, 20))) // Sunday
        assertEquals(LocalDate(2026, 12, 28), isoWeekStart(LocalDate(2027, 1, 1)))   // across the year
    }

    @Test
    fun q2RatioCountsOnlyThisWeeksPlannedTasks() {
        val week = LocalDate(2026, 12, 14)
        val tasks = listOf(
            task("mon", "2026-12-14"),
            task("sun", "2026-12-20", quadrant = "Q1"),
            task("cancelled", "2026-12-16", quadrant = "Q1", status = "CANCELLED"),
            task("done", "2026-12-15", status = "DONE"),
            task("lastWeek", "2026-12-13", quadrant = "Q1"),
            task("nextWeek", "2026-12-21", quadrant = "Q3"),
            task("undated", null, quadrant = "Q4"),
        )
        assertEquals(listOf("mon", "sun", "cancelled", "done"), tasksInWeek(tasks, week).map { it.id })
        assertEquals(66, weeklyQ2RatioPercent(tasks, week)) // 2 of 3 (mon, done) are Q2
    }

    @Test
    fun emptyWeekHasNoRatio() {
        assertNull(weeklyQ2RatioPercent(listOf(task("undated", null)), LocalDate(2026, 12, 14)))
    }
}
