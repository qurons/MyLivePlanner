package uz.mylive.planner.core.sync

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import uz.mylive.planner.core.database.createInMemoryPlannerDatabase
import uz.mylive.planner.core.network.PlannerApiClient
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SyncEngineTest {

    @Test
    fun syncPushesOutboxAndUpdatesCursor() = runTest {
        val db = createInMemoryPlannerDatabase()
        val mockEngine = MockEngine { request ->
            val path = request.url.encodedPath
            when {
                path.endsWith("/sync/push") -> respond(
                    content = """{"accepted":["chg-1"],"serverSeq":42}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                path.endsWith("/sync/pull") -> respond(
                    content = """{"changes":[],"nextCursor":42}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                else -> respond("{}", HttpStatusCode.NotFound)
            }
        }
        val api = PlannerApiClient(baseUrl = "http://localhost/api/v1", engine = mockEngine, tokenStore = uz.mylive.planner.core.network.InMemoryTokenStore().apply { save(uz.mylive.planner.core.network.StoredTokens("a", "r")) })
        val engine = SyncEngine(
            db.outboxDao(), db.syncStateDao(), api, "dev-1",
            SyncChangeApplier(db.goalDao(), db.taskDao(), db.habitDao(), db.financeDao(), db.outboxDao())
        )

        engine.enqueueChange("chg-1", "task", "task-1", "UPSERT", """{"id":"task-1","title":"Test"}""", 1000L)
        assertEquals(1, engine.observePendingCount().first())

        val result = engine.synchronize()
        assertTrue(result.isSuccess)
        assertEquals(42L, result.getOrNull())
        assertEquals(0, engine.observePendingCount().first())
        assertEquals(SyncStatus.SYNCED, engine.status.value)
        db.close()
    }
}

class SyncEngineRejectionTest {

    @Test
    fun rejectedChangesLeaveTheQueueButStayOnTheDevice() = runTest {
        val db = createInMemoryPlannerDatabase()
        val mockEngine = MockEngine { request ->
            val path = request.url.encodedPath
            when {
                path.endsWith("/sync/push") -> respond(
                    content = """{"accepted":["chg-ok"],"rejected":[{"changeId":"chg-bad","reason":"IMMUTABLE_ENTRY"}],"serverSeq":7}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                path.endsWith("/sync/pull") -> respond(
                    content = """{"changes":[],"nextCursor":7}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
                else -> respond("{}", HttpStatusCode.NotFound)
            }
        }
        val api = PlannerApiClient(baseUrl = "http://localhost/api/v1", engine = mockEngine, tokenStore = uz.mylive.planner.core.network.InMemoryTokenStore().apply { save(uz.mylive.planner.core.network.StoredTokens("a", "r")) })
        val engine = SyncEngine(
            db.outboxDao(), db.syncStateDao(), api, "dev-1",
            SyncChangeApplier(db.goalDao(), db.taskDao(), db.habitDao(), db.financeDao(), db.outboxDao())
        )
        engine.enqueueChange("chg-ok", "task", "task-1", "UPSERT", """{"id":"task-1","title":"A"}""", 1000L)
        engine.enqueueChange("chg-bad", "transaction", "tx-1", "UPSERT", """{"id":"tx-1","amount":5}""", 1000L)

        assertTrue(engine.synchronize().isSuccess)
        assertEquals(0, engine.observePendingCount().first())
        assertEquals(listOf(SyncRejection("transaction", "tx-1", "IMMUTABLE_ENTRY", "chg-bad")), engine.rejections.first())
        // Persisted: a fresh engine over the same database still reports it.
        val again = SyncEngine(
            db.outboxDao(), db.syncStateDao(), api, "dev-1",
            SyncChangeApplier(db.goalDao(), db.taskDao(), db.habitDao(), db.financeDao(), db.outboxDao())
        )
        assertEquals("IMMUTABLE_ENTRY", again.observeDiagnostics().first().rejections.single().reason)
        db.close()
    }

    @Test
    fun outboxKeepsInsertionOrderWithinTheSameMillisecond() = runTest {
        val db = createInMemoryPlannerDatabase()
        val ids = listOf("z-account", "a-transaction", "m-third")
        ids.forEach { id ->
            db.outboxDao().enqueue(uz.mylive.planner.core.database.OutboxEntity(
                changeId = id, entity = "task", entityId = id, op = "UPSERT", payloadJson = "{}", createdAt = 5L))
        }
        assertEquals(ids, db.outboxDao().pending(10).map { it.changeId })
        db.close()
    }
}
