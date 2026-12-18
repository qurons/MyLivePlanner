package uz.mylive.planner.core.sync

import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import uz.mylive.planner.core.common.UuidV7
import uz.mylive.planner.core.database.HabitEntity

/** The calendar date (yyyy-MM-dd) of [epochMs] in the device time zone. */
fun localIsoDate(epochMs: Long, zone: TimeZone = TimeZone.currentSystemDefault()): String =
    kotlin.time.Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(zone).date.toString()

/** Fields of a new habit as the server's habit UPSERT takes them. Streaks are the server's to compute. */
fun habitUpsertPayload(habit: HabitEntity): String = buildJsonObject {
    put("id", habit.id)
    put("title", habit.title)
    habit.goalId?.let { put("goalId", it) }
    habit.identityStatement?.let { put("identityStatement", it) }
    habit.minimalVersion?.let { put("minimalVersion", it) }
    habit.cueTime?.let { put("cueTime", it) }
    habit.cuePlace?.let { put("cuePlace", it) }
}.toString()

/**
 * A daily check-in (AUD-006): marks [date] done or not done for the habit. The server keeps one log
 * per habit and day, recomputes the streaks and sends the habit back with its lastDoneDate.
 */
fun habitCheckinPayload(habitId: String, date: String, done: Boolean): String = buildJsonObject {
    put("id", habitId)
    put("checkinDate", date)
    put("checkinDone", done)
}.toString()

suspend fun SyncEngine.enqueueHabitCreated(habit: HabitEntity, nowMs: Long) =
    enqueueChange(UuidV7.generate(nowMs), "habit", habit.id, "UPSERT", habitUpsertPayload(habit), nowMs)

suspend fun SyncEngine.enqueueHabitCheckin(habitId: String, done: Boolean, nowMs: Long, date: String = localIsoDate(nowMs)) =
    enqueueChange(UuidV7.generate(nowMs), "habit", habitId, "UPSERT", habitCheckinPayload(habitId, date, done), nowMs)
