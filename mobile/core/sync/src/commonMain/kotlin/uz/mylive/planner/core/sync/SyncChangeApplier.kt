package uz.mylive.planner.core.sync

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import uz.mylive.planner.core.database.AccountEntity
import uz.mylive.planner.core.database.FinanceDao
import uz.mylive.planner.core.database.GoalDao
import uz.mylive.planner.core.database.GoalEntity
import uz.mylive.planner.core.database.HabitDao
import uz.mylive.planner.core.database.HabitEntity
import uz.mylive.planner.core.database.OutboxDao
import uz.mylive.planner.core.database.TaskDao
import uz.mylive.planner.core.database.TaskEntity
import uz.mylive.planner.core.database.TransactionEntity
import uz.mylive.planner.core.database.WeeklyReviewDao
import uz.mylive.planner.core.database.WeeklyReviewEntity
import uz.mylive.planner.core.common.MinorUnits
import uz.mylive.planner.core.network.SyncChangeDto

/**
 * Applies pulled server changes to the local database (SDD 8, server change path).
 *
 * - A payload may be partial: fields it carries overwrite local values, absent fields are kept.
 * - DELETE soft-deletes the local row (a tombstone).
 * - Rows with local edits still waiting in the outbox are left alone, so an unsent offline edit is
 *   not overwritten; the server sees that edit on the next push.
 * - Re-applying the same change is harmless, so a crash before the cursor is saved is safe.
 */
class SyncChangeApplier(
    private val goalDao: GoalDao,
    private val taskDao: TaskDao,
    private val habitDao: HabitDao,
    private val financeDao: FinanceDao,
    private val outboxDao: OutboxDao,
    private val weeklyReviewDao: WeeklyReviewDao? = null,
    private val nowMs: () -> Long = { kotlin.time.Clock.System.now().toEpochMilliseconds() },
    /** The device's calendar date for an instant, as yyyy-MM-dd; decides whether a habit is done today. */
    private val localDate: (Long) -> String = ::localIsoDate
) {

    internal suspend fun localWeeklyReviewId(c: SyncChangeDto): String? {
        val weekStart = c.payload.str("weekStart", null) ?: return null
        return weeklyReviewDao?.getByWeek(weekStart)?.id
    }

    /** Returns how many changes were written locally. */
    suspend fun apply(changes: List<SyncChangeDto>): Int {
        if (changes.isEmpty()) return 0
        val pendingLocal = outboxDao.pendingEntityIds().toSet()
        var applied = 0
        for (change in changes) {
            if (change.entityId in pendingLocal) continue
            if (change.entity.lowercase() == "weekly_review" && weeklyReviewHasPendingEdit(change, pendingLocal)) continue
            if (applyOne(change)) applied++
        }
        return applied
    }

    private suspend fun applyOne(c: SyncChangeDto): Boolean {
        val now = nowMs()
        val p = c.payload
        val delete = c.op.uppercase() == "DELETE"
        when (c.entity.lowercase()) {
            "goal" -> if (delete) goalDao.softDelete(c.entityId, now) else {
                val old = goalDao.getById(c.entityId)
                goalDao.upsert(
                    GoalEntity(
                        id = c.entityId,
                        parentId = p.str("parentId", old?.parentId),
                        level = p.str("level", old?.level) ?: "YEARLY",
                        areaCode = p.str("areaCode", old?.areaCode) ?: "CAREER",
                        title = p.str("title", old?.title) ?: "",
                        why = p.str("why", old?.why),
                        metricType = p.str("metricType", old?.metricType) ?: "PERCENT",
                        startValue = p.dbl("startValue", old?.startValue ?: 0.0),
                        targetValue = p.dbl("targetValue", old?.targetValue ?: 100.0),
                        currentValue = p.dbl("currentValue", old?.currentValue ?: 0.0),
                        progress = p.dbl("progress", old?.progress ?: 0.0),
                        status = p.str("status", old?.status) ?: "ACTIVE",
                        dueDate = p.str("dueDate", old?.dueDate),
                        updatedAt = now,
                        deletedAt = null
                    )
                )
            }
            "task" -> if (delete) taskDao.softDelete(c.entityId, now) else {
                val old = taskDao.getById(c.entityId)
                taskDao.upsert(
                    TaskEntity(
                        id = c.entityId,
                        goalId = p.str("goalId", old?.goalId),
                        title = p.str("title", old?.title) ?: "",
                        dueDate = p.str("dueDate", old?.dueDate),
                        startTime = p.str("startTime", old?.startTime),
                        durationMin = p.int("durationMin", old?.durationMin ?: 30),
                        quadrant = p.str("quadrant", old?.quadrant) ?: "Q2",
                        status = p.str("status", old?.status) ?: "TODO",
                        isBigRock = p.bool("isBigRock", old?.isBigRock ?: false),
                        isMit = p.bool("isMit", old?.isMit ?: false),
                        updatedAt = now,
                        deletedAt = null
                    )
                )
            }
            "habit" -> if (delete) habitDao.softDelete(c.entityId, now) else {
                val old = habitDao.getById(c.entityId)
                habitDao.upsert(
                    HabitEntity(
                        id = c.entityId,
                        goalId = p.str("goalId", old?.goalId),
                        title = p.str("title", old?.title) ?: "",
                        identityStatement = p.str("identityStatement", old?.identityStatement),
                        minimalVersion = p.str("minimalVersion", old?.minimalVersion),
                        cueTime = p.str("cueTime", old?.cueTime),
                        cuePlace = p.str("cuePlace", old?.cuePlace),
                        streakCurrent = p.int("streakCurrent", old?.streakCurrent ?: 0),
                        streakBest = p.int("streakBest", old?.streakBest ?: 0),
                        // The server sends the last day the habit was done; "today" is the device's day.
                        doneToday = if (p.containsKey("lastDoneDate")) {
                            p.str("lastDoneDate", null) == localDate(now)
                        } else old?.doneToday ?: false,
                        updatedAt = now,
                        deletedAt = null
                    )
                )
            }
            "account" -> if (delete) financeDao.softDeleteAccount(c.entityId, now) else {
                val old = financeDao.getAccount(c.entityId)
                financeDao.upsertAccount(
                    AccountEntity(
                        id = c.entityId,
                        type = p.str("type", old?.type) ?: "CASH",
                        name = p.str("name", old?.name) ?: "",
                        currency = p.str("currency", old?.currency) ?: "USD",
                        balanceMinor = p.minor("balance", old?.balanceMinor ?: 0L),
                        updatedAt = now,
                        deletedAt = null
                    )
                )
            }
            "transaction" -> if (delete) financeDao.softDeleteTransaction(c.entityId, now) else {
                val old = financeDao.getTransaction(c.entityId)
                val accountId = p.str("accountId", old?.accountId) ?: return false
                financeDao.upsertTransaction(
                    TransactionEntity(
                        id = c.entityId,
                        accountId = accountId,
                        type = p.str("type", old?.type) ?: "EXPENSE",
                        amountMinor = p.minor("amount", old?.amountMinor ?: 0L),
                        currency = p.str("currency", old?.currency) ?: "USD",
                        categoryName = p.str("categoryName", old?.categoryName) ?: "",
                        note = p.str("note", old?.note),
                        occurredAt = p.long("occurredAt", old?.occurredAt ?: now),
                        updatedAt = now,
                        deletedAt = null
                    )
                )
            }
            "weekly_review" -> {
                val dao = weeklyReviewDao ?: return false
                if (delete) dao.softDelete(c.entityId, now) else {
                    val weekStart = p.str("weekStart", null) ?: dao.getById(c.entityId)?.weekStart ?: return false
                    val old = dao.getByWeek(weekStart)
                    dao.upsert(
                        WeeklyReviewEntity(
                            weekStart = weekStart,
                            id = c.entityId, // the server's id wins, so later edits address its row
                            lesson = p.str("lesson", old?.lesson) ?: "",
                            influenceStep = p.str("influenceStep", old?.influenceStep) ?: "",
                            physical = p.bool("physical", old?.physical ?: false),
                            mental = p.bool("mental", old?.mental ?: false),
                            social = p.bool("social", old?.social ?: false),
                            spiritual = p.bool("spiritual", old?.spiritual ?: false),
                            updatedAt = now,
                            deletedAt = null
                        )
                    )
                }
            }
            else -> return false // unknown entity from a newer server: skip, keep syncing
        }
        return true
    }
}

/**
 * Two devices can write the same week under different ids, and the server keeps one of them. The
 * local row for that week may carry the other id, so the usual by-id check would miss its unsent edit.
 */
private suspend fun SyncChangeApplier.weeklyReviewHasPendingEdit(c: SyncChangeDto, pendingLocal: Set<String>): Boolean =
    localWeeklyReviewId(c)?.let { it in pendingLocal } ?: false

private fun JsonObject.has(key: String) = containsKey(key)

/** Exact money: the payload's decimal text, never a Double. */
private fun JsonObject.minor(key: String, fallback: Long): Long =
    (this[key] as? JsonPrimitive)?.contentOrNull?.let { MinorUnits.parse(it) } ?: fallback

private fun JsonObject.str(key: String, fallback: String?): String? {
    if (!has(key)) return fallback
    val v = this[key]
    return if (v == null || v is JsonNull) null else (v as? JsonPrimitive)?.contentOrNull ?: v.toString()
}

private fun JsonObject.dbl(key: String, fallback: Double): Double =
    (this[key] as? JsonPrimitive)?.let { it.doubleOrNull ?: it.contentOrNull?.toDoubleOrNull() } ?: fallback

private fun JsonObject.int(key: String, fallback: Int): Int =
    (this[key] as? JsonPrimitive)?.let { it.intOrNull ?: it.contentOrNull?.toDoubleOrNull()?.toInt() } ?: fallback

private fun JsonObject.long(key: String, fallback: Long): Long =
    (this[key] as? JsonPrimitive)?.contentOrNull?.toDoubleOrNull()?.toLong() ?: fallback

private fun JsonObject.bool(key: String, fallback: Boolean): Boolean =
    (this[key] as? JsonPrimitive)?.booleanOrNull ?: fallback
