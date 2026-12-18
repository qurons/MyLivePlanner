package uz.mylive.planner.core.sync

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import uz.mylive.planner.core.database.PlannerDatabase
import uz.mylive.planner.core.database.SyncStateEntity
import uz.mylive.planner.core.database.createInMemoryPlannerDatabase
import uz.mylive.planner.core.network.ApiException
import uz.mylive.planner.core.network.InMemoryTokenStore
import uz.mylive.planner.core.network.PlannerApiClient
import uz.mylive.planner.core.network.SessionExpiredException
import uz.mylive.planner.core.network.StoredTokens
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SyncRecoveryStateTest {

    private fun diag(
        status: SyncStatus = SyncStatus.SYNCED,
        pending: Int = 0,
        failure: SyncFailureKind? = null,
        rejections: List<SyncRejection> = emptyList()
    ) = SyncDiagnostics(status, pending, null, null, failure, if (failure == null) 0 else 1, rejections)

    private val rejection = listOf(SyncRejection("transaction", "tx-1", "IMMUTABLE_ENTRY"))

    @Test
    fun upToDateWhenNothingPendingAndNoFailure() {
        assertEquals(SyncRecoveryState.UP_TO_DATE, diag().recoveryState)
    }

    @Test
    fun waitingToSendWhenPending() {
        assertEquals(SyncRecoveryState.WAITING_TO_SEND, diag(status = SyncStatus.PENDING, pending = 3).recoveryState)
    }

    @Test
    fun syncingWinsOverEverything() {
        assertEquals(
            SyncRecoveryState.SYNCING,
            diag(SyncStatus.SYNCING, 2, SyncFailureKind.AUTH, rejection).recoveryState
        )
    }

    @Test
    fun failurePrecedence() {
        assertEquals(SyncRecoveryState.SIGN_IN_REQUIRED, diag(SyncStatus.ERROR, 2, SyncFailureKind.AUTH, rejection).recoveryState)
        assertEquals(SyncRecoveryState.SERVER_PROBLEM, diag(SyncStatus.ERROR, 2, SyncFailureKind.SERVER, rejection).recoveryState)
        assertEquals(SyncRecoveryState.OFFLINE_WILL_RETRY, diag(SyncStatus.ERROR, 2, SyncFailureKind.NETWORK, rejection).recoveryState)
        assertEquals(SyncRecoveryState.OFFLINE_WILL_RETRY, diag(SyncStatus.ERROR, 0, SyncFailureKind.UNKNOWN).recoveryState)
    }

    @Test
    fun rejectionsWinOverPending() {
        assertEquals(SyncRecoveryState.CHANGES_REJECTED, diag(SyncStatus.PENDING, 2, null, rejection).recoveryState)
    }

    @Test
    fun classifiesFailures() {
        assertEquals(SyncFailureKind.AUTH, classifySyncFailure(SessionExpiredException()))
        assertEquals(SyncFailureKind.AUTH, classifySyncFailure(ApiException(403, "forbidden")))
        assertEquals(SyncFailureKind.SERVER, classifySyncFailure(ApiException(503, "down")))
        assertEquals(SyncFailureKind.UNKNOWN, classifySyncFailure(ApiException(400, "bad")))
        assertEquals(SyncFailureKind.NETWORK, classifySyncFailure(java.net.ConnectException("refused")))
        assertEquals(SyncFailureKind.NETWORK, classifySyncFailure(java.net.SocketTimeoutException("slow")))
        assertEquals(SyncFailureKind.NETWORK, classifySyncFailure(IllegalStateException("wrapped", java.io.IOException("io"))))
        assertEquals(SyncFailureKind.UNKNOWN, classifySyncFailure(IllegalArgumentException("parse")))
    }
}

class SyncEngineDiagnosticsTest {

    private val json = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())

    /** Mutable handler so one engine can fail and then recover. */
    private var handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData = { ok(it) }

    private fun MockRequestHandleScope.ok(request: HttpRequestData): HttpResponseData {
        val path = request.url.encodedPath
        return when {
            path.endsWith("/sync/push") -> respond("""{"accepted":["chg-1"],"serverSeq":5}""", HttpStatusCode.OK, json)
            path.endsWith("/sync/pull") -> respond("""{"changes":[],"nextCursor":5}""", HttpStatusCode.OK, json)
            path.endsWith("/auth/refresh") -> respond("{}", HttpStatusCode.Unauthorized)
            else -> respond("{}", HttpStatusCode.NotFound)
        }
    }

    private var clock = 1_000L

    private fun newEngine(db: PlannerDatabase): SyncEngine {
        val api = PlannerApiClient(
            baseUrl = "http://localhost/api/v1",
            engine = MockEngine { request -> handler(request) },
            tokenStore = InMemoryTokenStore().apply { save(StoredTokens("a", "r")) }
        )
        return SyncEngine(
            db.outboxDao(), db.syncStateDao(), api, "dev-1",
            SyncChangeApplier(db.goalDao(), db.taskDao(), db.habitDao(), db.financeDao(), db.outboxDao()),
            nowMs = { clock }
        )
    }

    @Test
    fun successResetsFailuresAndRecordsTimes() = runTest {
        val db = createInMemoryPlannerDatabase()
        val engine = newEngine(db)
        engine.enqueueChange("chg-1", "task", "task-1", "UPSERT", """{"id":"task-1","title":"A"}""", 1L)
        assertEquals(SyncRecoveryState.WAITING_TO_SEND, engine.observeDiagnostics().first().recoveryState)

        handler = { respond("boom", HttpStatusCode.InternalServerError) }
        clock = 2_000L
        assertTrue(engine.synchronize().isFailure)
        handler = { respond("boom", HttpStatusCode.BadGateway) }
        clock = 3_000L
        assertTrue(engine.synchronize().isFailure)
        var d = engine.observeDiagnostics().first()
        assertEquals(2, d.consecutiveFailures)
        assertEquals(SyncFailureKind.SERVER, d.lastFailure)
        assertEquals(SyncRecoveryState.SERVER_PROBLEM, d.recoveryState)
        assertEquals(3_000L, d.lastAttemptAtMs)
        assertNull(d.lastSyncedAtMs)
        assertEquals(1, d.pendingCount)

        handler = { ok(it) }
        clock = 4_000L
        assertTrue(engine.synchronize().isSuccess)
        d = engine.observeDiagnostics().first()
        assertEquals(0, d.consecutiveFailures)
        assertNull(d.lastFailure)
        assertEquals(4_000L, d.lastSyncedAtMs)
        assertEquals(4_000L, d.lastAttemptAtMs)
        assertEquals(0, d.pendingCount)
        assertEquals(SyncRecoveryState.UP_TO_DATE, d.recoveryState)
        db.close()
    }

    @Test
    fun unauthorizedMeansSignInRequired() = runTest {
        val db = createInMemoryPlannerDatabase()
        val engine = newEngine(db)
        handler = { respond("{}", HttpStatusCode.Unauthorized) }
        assertTrue(engine.synchronize().isFailure)
        val d = engine.observeDiagnostics().first()
        assertEquals(SyncFailureKind.AUTH, d.lastFailure)
        assertEquals(SyncRecoveryState.SIGN_IN_REQUIRED, d.recoveryState)
        db.close()
    }

    @Test
    fun serverErrorMeansServerProblem() = runTest {
        val db = createInMemoryPlannerDatabase()
        val engine = newEngine(db)
        handler = { respond("oops", HttpStatusCode.InternalServerError) }
        assertTrue(engine.synchronize().isFailure)
        assertEquals(SyncRecoveryState.SERVER_PROBLEM, engine.observeDiagnostics().first().recoveryState)
        db.close()
    }

    @Test
    fun networkErrorMeansOfflineWillRetry() = runTest {
        val db = createInMemoryPlannerDatabase()
        val engine = newEngine(db)
        handler = { throw java.net.ConnectException("Connection refused") }
        assertTrue(engine.synchronize().isFailure)
        val d = engine.observeDiagnostics().first()
        assertEquals(SyncFailureKind.NETWORK, d.lastFailure)
        assertEquals(1, d.consecutiveFailures)
        assertEquals(SyncRecoveryState.OFFLINE_WILL_RETRY, d.recoveryState)
        db.close()
    }

    @Test
    fun rejectionIsReportedUntilDismissed() = runTest {
        val db = createInMemoryPlannerDatabase()
        val engine = newEngine(db)
        handler = { request ->
            val path = request.url.encodedPath
            when {
                path.endsWith("/sync/push") -> respond(
                    """{"accepted":[],"rejected":[{"changeId":"chg-bad","reason":"IMMUTABLE_ENTRY"}],"serverSeq":7}""",
                    HttpStatusCode.OK, json
                )
                path.endsWith("/sync/pull") -> respond("""{"changes":[],"nextCursor":7}""", HttpStatusCode.OK, json)
                else -> respond("{}", HttpStatusCode.NotFound)
            }
        }
        engine.enqueueChange("chg-bad", "transaction", "tx-1", "UPSERT", """{"id":"tx-1","amount":5}""", 1L)
        assertTrue(engine.synchronize().isSuccess)
        var d = engine.observeDiagnostics().first()
        assertEquals(SyncRecoveryState.CHANGES_REJECTED, d.recoveryState)
        assertEquals(listOf(SyncRejection("transaction", "tx-1", "IMMUTABLE_ENTRY")), d.rejections)

        engine.dismissRejections()
        d = engine.observeDiagnostics().first()
        assertTrue(d.rejections.isEmpty())
        assertTrue(engine.lastRejected.value.isEmpty())
        assertEquals(SyncRecoveryState.UP_TO_DATE, d.recoveryState)
        db.close()
    }

    @Test
    fun lastSyncedIsSeededFromStoredState() = runTest {
        val db = createInMemoryPlannerDatabase()
        db.syncStateDao().save(SyncStateEntity(serverSeq = 3, lastSyncedAt = 777L))
        val engine = newEngine(db)
        val d = engine.observeDiagnostics().first()
        assertEquals(777L, d.lastSyncedAtMs)
        assertNull(d.lastAttemptAtMs)
        assertEquals(SyncRecoveryState.UP_TO_DATE, d.recoveryState)
        db.close()
    }
}
