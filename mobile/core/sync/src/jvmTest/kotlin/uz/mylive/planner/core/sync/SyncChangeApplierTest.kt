package uz.mylive.planner.core.sync

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import uz.mylive.planner.core.database.PlannerDatabase
import uz.mylive.planner.core.database.TaskEntity
import uz.mylive.planner.core.database.createInMemoryPlannerDatabase
import uz.mylive.planner.core.network.PlannerApiClient
import uz.mylive.planner.core.network.SyncChangeDto
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SyncChangeApplierTest {

    private fun applier(db: PlannerDatabase) =
        SyncChangeApplier(db.goalDao(), db.taskDao(), db.habitDao(), db.financeDao(), db.outboxDao(), nowMs = { 5_000L })

    private fun change(seq: Long, entity: String, id: String, op: String, payload: String) =
        SyncChangeDto(seq, entity, id, op, Json.parseToJsonElement(payload).jsonObject)

    @Test
    fun createsUpdatesAndDeletesFromServerChanges() = runTest {
        val db = createInMemoryPlannerDatabase()
        val a = applier(db)

        a.apply(listOf(
            change(1, "goal", "g1", "UPSERT", """{"id":"g1","title":"Run a marathon","level":"YEARLY","progress":12.5,"parentId":null}"""),
            change(2, "task", "t1", "UPSERT", """{"id":"t1","title":"Buy shoes","goalId":"g1","status":"TODO","isMit":true,"durationMin":45}""")
        ))
        val goal = assertNotNull(db.goalDao().getById("g1"))
        assertEquals("Run a marathon", goal.title)
        assertEquals(12.5, goal.progress)
        val task = assertNotNull(db.taskDao().getById("t1"))
        assertEquals("g1", task.goalId)
        assertTrue(task.isMit)
        assertEquals(45, task.durationMin)

        // A partial payload keeps the fields it does not carry.
        a.apply(listOf(change(3, "task", "t1", "UPSERT", """{"id":"t1","status":"DONE"}""")))
        val done = assertNotNull(db.taskDao().getById("t1"))
        assertEquals("DONE", done.status)
        assertEquals("Buy shoes", done.title)

        a.apply(listOf(change(4, "task", "t1", "DELETE", """{"id":"t1"}""")))
        assertEquals(5_000L, db.taskDao().getById("t1")?.deletedAt)
        assertTrue(db.taskDao().observeAll().first().none { it.id == "t1" })
        db.close()
    }

    @Test
    fun doesNotOverwriteRowsWithUnsentLocalEdits() = runTest {
        val db = createInMemoryPlannerDatabase()
        db.taskDao().upsert(TaskEntity(id = "t2", title = "Local title", updatedAt = 1L))
        db.outboxDao().enqueue(uz.mylive.planner.core.database.OutboxEntity("c1", "task", "t2", "UPSERT", "{}", 1L))

        val written = applier(db).apply(listOf(change(9, "task", "t2", "UPSERT", """{"id":"t2","title":"Server title"}""")))
        assertEquals(0, written)
        assertEquals("Local title", db.taskDao().getById("t2")?.title)
        db.close()
    }

    @Test
    fun unknownEntitiesAreSkippedAndTransactionsNeedAnAccount() = runTest {
        val db = createInMemoryPlannerDatabase()
        val written = applier(db).apply(listOf(
            change(1, "vision", "v1", "UPSERT", """{"id":"v1"}"""),
            change(2, "transaction", "x1", "UPSERT", """{"id":"x1","amount":5}""")
        ))
        assertEquals(0, written)
        assertNull(db.financeDao().getTransaction("x1"))
        db.close()
    }

    @Test
    fun syncPullsEveryPageAppliesItAndAdvancesTheCursor() = runTest {
        val db = createInMemoryPlannerDatabase()
        val pages = mutableListOf<String>()
        val engine = MockEngine { request ->
            val cursor = request.url.parameters["cursor"]!!.toLong()
            pages += request.url.parameters["cursor"]!!
            val body = if (cursor == 0L) {
                val changes = (1..SyncEngine.PULL_PAGE_SIZE).joinToString(",") {
                    """{"serverSeq":$it,"entity":"task","entityId":"t$it","op":"UPSERT","payload":{"id":"t$it","title":"T$it"},"userId":"u","changedAt":"2026-12-18T00:00:00Z"}"""
                }
                """{"changes":[$changes],"nextCursor":${SyncEngine.PULL_PAGE_SIZE}}"""
            } else {
                """{"changes":[{"serverSeq":${cursor + 1},"entity":"goal","entityId":"g9","op":"UPSERT","payload":{"id":"g9","title":"Last"}}],"nextCursor":${cursor + 1}}"""
            }
            respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()))
        }
        val api = PlannerApiClient(baseUrl = "http://localhost/api/v1", engine = engine, tokenStore = uz.mylive.planner.core.network.InMemoryTokenStore().apply { save(uz.mylive.planner.core.network.StoredTokens("a", "r")) })
        val sync = SyncEngine(db.outboxDao(), db.syncStateDao(), api, "dev-1", applier(db))

        val result = sync.synchronize()

        assertEquals(SyncEngine.PULL_PAGE_SIZE + 1L, result.getOrThrow())
        assertEquals(listOf("0", SyncEngine.PULL_PAGE_SIZE.toString()), pages)
        assertEquals("T1", db.taskDao().getById("t1")?.title)
        assertEquals("Last", db.goalDao().getById("g9")?.title)
        assertEquals(SyncEngine.PULL_PAGE_SIZE + 1L, db.syncStateDao().get()?.serverSeq)
        db.close()
    }
}
