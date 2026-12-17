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
