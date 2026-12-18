package uz.mylive.planner.core.sync

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import uz.mylive.planner.core.database.OutboxEntity
import uz.mylive.planner.core.database.PlannerDatabase
import uz.mylive.planner.core.database.WeeklyReviewEntity
import uz.mylive.planner.core.database.createInMemoryPlannerDatabase
import uz.mylive.planner.core.network.SyncChangeDto
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class MoneyAndReviewApplierTest {

    private fun applier(db: PlannerDatabase) =
        SyncChangeApplier(db.goalDao(), db.taskDao(), db.habitDao(), db.financeDao(), db.outboxDao(), db.weeklyReviewDao(), nowMs = { 5_000L })

    private fun change(seq: Long, entity: String, id: String, payload: String, op: String = "UPSERT") =
        SyncChangeDto(seq, entity, id, op, Json.parseToJsonElement(payload).jsonObject)

    @Test
    fun serverMoneyIsStoredAsExactMinorUnits() = runTest {
        val db = createInMemoryPlannerDatabase()
        applier(db).apply(listOf(
            change(1, "account", "a1", """{"id":"a1","name":"Karta","currency":"USD","balance":1234567.89}"""),
            change(2, "transaction", "t1", """{"id":"t1","accountId":"a1","type":"EXPENSE","amount":0.10,"currency":"USD","occurredAt":1000}"""),
            change(3, "transaction", "t2", """{"id":"t2","accountId":"a1","type":"EXPENSE","amount":"45000.00","currency":"UZS","occurredAt":1000}"""),
        ))
        assertEquals(123_456_789L, db.financeDao().getAccount("a1")?.balanceMinor)
        assertEquals(10L, db.financeDao().getTransaction("t1")?.amountMinor)
        assertEquals(4_500_000L, db.financeDao().getTransaction("t2")?.amountMinor)
        db.close()
    }

    @Test
    fun weeklyReviewLandsOnTheWeeksRowAndTakesTheServerId() = runTest {
        val db = createInMemoryPlannerDatabase()
        // This device wrote the week under its own id; the server kept another device's row.
        db.weeklyReviewDao().upsert(WeeklyReviewEntity(weekStart = "2026-12-14", id = "local", lesson = "old", updatedAt = 1))
        applier(db).apply(listOf(
            change(1, "weekly_review", "server", """{"id":"server","weekStart":"2026-12-14","lesson":"Dam olish muhim","physical":true}"""),
        ))
        val row = assertNotNull(db.weeklyReviewDao().getByWeek("2026-12-14"))
        assertEquals("server", row.id)
        assertEquals("Dam olish muhim", row.lesson)
        assertEquals(true, row.physical)
        db.close()
    }

    @Test
    fun unsentLocalReviewIsNotOverwrittenEvenUnderAnotherId() = runTest {
        val db = createInMemoryPlannerDatabase()
        db.weeklyReviewDao().upsert(WeeklyReviewEntity(weekStart = "2026-12-14", id = "local", lesson = "mine", updatedAt = 1))
        db.outboxDao().enqueue(OutboxEntity("c1", "weekly_review", "local", "UPSERT", "{}", 1))
        val applied = applier(db).apply(listOf(
            change(1, "weekly_review", "server", """{"id":"server","weekStart":"2026-12-14","lesson":"theirs"}"""),
        ))
        assertEquals(0, applied)
        assertEquals("mine", db.weeklyReviewDao().getByWeek("2026-12-14")?.lesson)
        db.close()
    }
}
