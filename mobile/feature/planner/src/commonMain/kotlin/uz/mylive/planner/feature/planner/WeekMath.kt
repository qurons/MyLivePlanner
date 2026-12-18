package uz.mylive.planner.feature.planner

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import uz.mylive.planner.core.database.TaskEntity

/** The Monday of [day]'s ISO week; weekly plans and reviews are keyed by it. */
fun isoWeekStart(day: LocalDate): LocalDate =
    day.minus(day.dayOfWeek.ordinal - DayOfWeek.MONDAY.ordinal, DateTimeUnit.DAY)

/** Tasks due inside the week that starts on [weekStart] (Monday to Sunday). */
fun tasksInWeek(tasks: List<TaskEntity>, weekStart: LocalDate): List<TaskEntity> {
    val end = weekStart.plus(7, DateTimeUnit.DAY)
    return tasks.filter { t ->
        val due = t.dueDate?.let { runCatching { LocalDate.parse(it.take(10)) }.getOrNull() } ?: return@filter false
        due >= weekStart && due < end
    }
}

/**
 * Share of this week's planned tasks that sit in quadrant II (AUD-012). Only tasks due this week
 * count; cancelled ones are left out. Null when the week has nothing planned, so no number is invented.
 */
fun weeklyQ2RatioPercent(tasks: List<TaskEntity>, weekStart: LocalDate): Int? {
    val planned = tasksInWeek(tasks, weekStart).filter { it.status != "CANCELLED" }
    if (planned.isEmpty()) return null
    return planned.count { it.quadrant == "Q2" } * 100 / planned.size
}
