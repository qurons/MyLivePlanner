package uz.mylive.planner.core.sync

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import uz.mylive.planner.core.database.HabitEntity
import uz.mylive.planner.core.database.PlannerDatabase
import uz.mylive.planner.core.database.createInMemoryPlannerDatabase
import uz.mylive.planner.core.network.InMemoryTokenStore
import uz.mylive.planner.core.network.PlannerApiClient
import uz.mylive.planner.core.network.StoredTokens
import uz.mylive.planner.core.network.SyncChangeDto
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
private val ISO_UTC = Regex("""\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(\.\d{1,9})?Z""")

private fun bodyText(request: HttpRequestData): String =
    (request.body as? OutgoingContent.ByteArrayContent)?.bytes()?.decodeToString() ?: ""

private class Server {
    val pushBodies = mutableListOf<String>()
    var rejectNext: String? = null
    var failWith: HttpStatusCode? = null
    val inFlight = AtomicInteger(0)
    val maxInFlight = AtomicInteger(0)
    val pushes = AtomicInteger(0)
    var pullPayload = """{"changes":[],"nextCursor":1}"""

    suspend fun MockRequestHandleScope.handle(request: HttpRequestData): HttpResponseData {
        val path = request.url.encodedPath
        failWith?.let { return respond("{}", it, jsonHeaders) }
        return when {
            path.endsWith("/sync/push") -> {
                val now = inFlight.incrementAndGet()
                maxInFlight.updateAndGet { maxOf(it, now) }
                delay(20)
                inFlight.decrementAndGet()
                pushes.incrementAndGet()
                val body = bodyText(request)
                pushBodies += body
                val ids = Json.parseToJsonElement(body).jsonObject["changes"]!!.jsonArray
                    .map { it.jsonObject["changeId"]!!.jsonPrimitive.content }
                val bad = rejectNext?.takeIf { it in ids }
                rejectNext = null
                val accepted = ids.filter { it != bad }.joinToString(",") { "\"$it\"" }
                val rejected = bad?.let { """[{"changeId":"$it","reason":"DOMAIN_RULE"}]""" } ?: "[]"
                respond("""{"accepted":[$accepted],"rejected":$rejected,"serverSeq":1}""", HttpStatusCode.OK, jsonHeaders)
            }
            path.endsWith("/sync/pull") -> respond(pullPayload, HttpStatusCode.OK, jsonHeaders)
            path.endsWith("/auth/refresh") -> respond("{}", HttpStatusCode.Unauthorized, jsonHeaders)
            else -> respond("{}", HttpStatusCode.NotFound, jsonHeaders)
        }
    }
}

private fun engineFor(db: PlannerDatabase, server: Server): SyncEngine {
    val api = PlannerApiClient(
        baseUrl = "http://localhost/api/v1",
        engine = MockEngine { request -> with(server) { handle(request) } },
        tokenStore = InMemoryTokenStore().apply { save(StoredTokens("a", "r")) }
    )
    return SyncEngine(
        db.outboxDao(), db.syncStateDao(), api, "dev-1",
        SyncChangeApplier(db.goalDao(), db.taskDao(), db.habitDao(), db.financeDao(), db.outboxDao())
    )
}

/** AUD-003: clientUpdatedAt goes out as ISO-8601 UTC, the format the backend's Instant field reads. */
class SyncTimestampContractTest {

    @Test
    fun epochMillisBecomeIsoUtc() {
        assertEquals("1970-01-01T00:00:00Z", epochMillisToIsoUtc(0))
        assertEquals("2026-12-18T08:47:33.123Z", epochMillisToIsoUtc(1_797_583_653_123L))
        assertEquals("2026-12-18T08:47:33Z", epochMillisToIsoUtc(1_797_583_653_000L))
    }

    @Test
    fun pushSendsIsoUtcTimestamps() = runTest {
        val db = createInMemoryPlannerDatabase()
        val server = Server()
        val engine = engineFor(db, server)
        engine.enqueueChange("chg-1", "task", "t1", "UPSERT", """{"id":"t1","title":"A"}""", 1_797_583_653_123L)
        assertTrue(engine.synchronize().isSuccess)

        val item = Json.parseToJsonElement(server.pushBodies.single()).jsonObject["changes"]!!.jsonArray.single().jsonObject
        val sent = item["clientUpdatedAt"]!!.jsonPrimitive.content
        assertTrue(ISO_UTC.matches(sent), "not ISO-8601 UTC: $sent")
        assertEquals("2026-12-18T08:47:33.123Z", sent)
        db.close()
    }
}

/** AUD-004: a refused change stays on the device until the user sends it again or discards it. */
class SyncRejectionRecoveryTest {

    @Test
    fun retrySendsTheRejectedChangeAgain() = runTest {
        val db = createInMemoryPlannerDatabase()
        val server = Server().apply { rejectNext = "chg-1" }
        val engine = engineFor(db, server)
        engine.enqueueChange("chg-1", "transaction", "tx-1", "UPSERT", """{"id":"tx-1"}""", 1L)
        assertTrue(engine.synchronize().isSuccess)
        assertEquals(listOf("chg-1"), engine.rejections.first().map { it.changeId })
        assertEquals(0, engine.observePendingCount().first())

        // A plain sync does not resend it.
        assertTrue(engine.synchronize().isSuccess)
        assertEquals(1, server.pushes.get())

        assertTrue(engine.retryRejected("chg-1").isSuccess)
        assertEquals(2, server.pushes.get())
        assertTrue(engine.rejections.first().isEmpty())
        assertEquals(0, db.outboxDao().pending().size)
        db.close()
    }

    @Test
    fun discardDropsOnlyThatChange() = runTest {
        val db = createInMemoryPlannerDatabase()
        val server = Server().apply { rejectNext = "chg-1" }
        val engine = engineFor(db, server)
        engine.enqueueChange("chg-1", "transaction", "tx-1", "UPSERT", """{"id":"tx-1"}""", 1L)
        engine.synchronize()
        engine.discardRejected("chg-1")
        assertTrue(engine.rejections.first().isEmpty())
        assertEquals(SyncRecoveryState.UP_TO_DATE, engine.observeDiagnostics().first().recoveryState)
        db.close()
    }

    @Test
    fun aNewerEditOfTheSameRecordReplacesTheRejectedOne() = runTest {
        val db = createInMemoryPlannerDatabase()
        val server = Server().apply { rejectNext = "chg-1" }
        val engine = engineFor(db, server)
        engine.enqueueChange("chg-1", "task", "t1", "UPSERT", """{"id":"t1","title":""}""", 1L)
        engine.synchronize()
        engine.enqueueChange("chg-2", "task", "t1", "UPSERT", """{"id":"t1","title":"Fixed"}""", 2L)
        assertTrue(engine.rejections.first().isEmpty())
        assertEquals(listOf("chg-2"), db.outboxDao().pending().map { it.changeId })
        db.close()
    }
}

/** AUD-006: habits and their daily check-ins travel through the outbox. */
class HabitSyncTest {

    @Test
    fun checkinIsQueuedWithTheLocalDate() = runTest {
        val db = createInMemoryPlannerDatabase()
        val engine = engineFor(db, Server())
        val habit = HabitEntity(id = "h1", title = "Read", identityStatement = "Reader", updatedAt = 1L)
        engine.enqueueHabitCreated(habit, 1L)
        engine.enqueueHabitCheckin("h1", done = true, nowMs = 2L, date = "2026-12-18")

        val queued = db.outboxDao().pending()
        assertEquals(listOf("habit", "habit"), queued.map { it.entity })
        val created = Json.parseToJsonElement(queued[0].payloadJson).jsonObject
        assertEquals("Read", created["title"]!!.jsonPrimitive.content)
        assertFalse("streakCurrent" in created)
        val checkin = Json.parseToJsonElement(queued[1].payloadJson).jsonObject
        assertEquals("h1", checkin["id"]!!.jsonPrimitive.content)
        assertEquals("2026-12-18", checkin["checkinDate"]!!.jsonPrimitive.content)
        assertTrue(checkin["checkinDone"]!!.jsonPrimitive.boolean)
        db.close()
    }

    @Test
    fun localDateFollowsTheTimeZone() {
        val ms = 1_797_550_000_000L // 2026-12-17T23:26:40Z
        assertEquals("2026-12-17", localIsoDate(ms, TimeZone.UTC))
        assertEquals("2026-12-18", localIsoDate(ms, TimeZone.of("Asia/Tashkent")))
    }

    @Test
    fun pulledHabitIsDoneTodayWhenTheServerSaysSo() = runTest {
        val db = createInMemoryPlannerDatabase()
        val applier = SyncChangeApplier(
            db.goalDao(), db.taskDao(), db.habitDao(), db.financeDao(), db.outboxDao(),
            nowMs = { 10L }, localDate = { "2026-12-18" }
        )
        fun change(seq: Long, lastDone: String?) = SyncChangeDto(
            serverSeq = seq, entity = "habit", entityId = "h1", op = "UPSERT",
            payload = Json.parseToJsonElement(
                """{"id":"h1","title":"Read","streakCurrent":3,"streakBest":5,"lastDoneDate":${lastDone?.let { "\"$it\"" } ?: "null"}}"""
            ).jsonObject
        )
        applier.apply(listOf(change(1, "2026-12-18")))
        var h = db.habitDao().getById("h1")!!
        assertTrue(h.doneToday)
        assertEquals(3, h.streakCurrent)

        applier.apply(listOf(change(2, "2026-12-17")))
        assertFalse(db.habitDao().getById("h1")!!.doneToday)
        applier.apply(listOf(change(3, null)))
        h = db.habitDao().getById("h1")!!
        assertFalse(h.doneToday)
        db.close()
    }
}

/** AUD-007: syncs never overlap, and the scheduler retries with backoff and on reconnect. */
class SyncSchedulingTest {

    @Test
    fun concurrentSyncsRunOneAtATime() = runBlocking {
        val db = createInMemoryPlannerDatabase()
        val server = Server()
        val engine = engineFor(db, server)
        engine.enqueueChange("chg-1", "task", "t1", "UPSERT", """{"id":"t1","title":"A"}""", 1L)
        val results = (1..5).map { async { engine.synchronize() } }.awaitAll()
        assertTrue(results.all { it.isSuccess })
        assertEquals(1, server.maxInFlight.get())
        assertEquals(1, server.pushes.get()) // the queued ones found nothing left to push
        db.close()
    }

    @Test
    fun backoffGrowsAndIsCapped() {
        val b = SyncBackoff(baseMs = 1_000, maxMs = 60_000, jitter = 0.0)
        assertEquals(0L, b.delayMs(0))
        assertEquals(listOf(1_000L, 2_000L, 4_000L, 8_000L), (1..4).map(b::delayMs))
        assertEquals(60_000L, b.delayMs(30))
        val jittered = SyncBackoff(baseMs = 1_000, maxMs = 60_000, jitter = 0.2, random = Random(1))
        repeat(50) { assertTrue(jittered.delayMs(3) in 3_200L..4_800L) }
    }

    @Test
    fun retriesAfterAFailureAndSyncsOnReconnect() = runBlocking {
        val db = createInMemoryPlannerDatabase()
        val server = Server().apply { failWith = HttpStatusCode.ServiceUnavailable }
        val engine = engineFor(db, server)
        val online = MutableStateFlow(true)
        val scheduler = SyncScheduler(
            engine, ConnectivityMonitor { online },
            SyncBackoff(baseMs = 50, maxMs = 200, jitter = 0.0), changeDebounceMs = 30
        )
        engine.enqueueChange("chg-1", "task", "t1", "UPSERT", """{"id":"t1","title":"A"}""", 1L)
        val job = launch { scheduler.run() }

        withTimeout(5_000) { while (engine.consecutiveFailures < 2) delay(10) } // retried on its own
        online.value = false
        delay(150)              // let an attempt already in flight finish
        server.failWith = null
        delay(400)
        assertEquals(0, server.pushes.get()) // offline: no attempts
        online.value = true                    // reconnect -> immediate sync
        withTimeout(5_000) { while (engine.observePendingCount().first() > 0) delay(10) }
        // The outbox empties after the push; the status turns SYNCED only once the pull that follows ends.
        withTimeout(5_000) { while (engine.status.value != SyncStatus.SYNCED) delay(10) }
        assertEquals(SyncStatus.SYNCED, engine.status.value)

        // A new local change is pushed shortly after it is queued.
        engine.enqueueChange("chg-2", "task", "t2", "UPSERT", """{"id":"t2","title":"B"}""", 2L)
        withTimeout(5_000) { while (engine.observePendingCount().first() > 0) delay(10) }
        job.cancel()
        db.close()
    }

    @Test
    fun aSignInFailureIsNotRetried() = runBlocking {
        val db = createInMemoryPlannerDatabase()
        val server = Server().apply { failWith = HttpStatusCode.Unauthorized }
        val engine = engineFor(db, server)
        val scheduler = SyncScheduler(engine, backoff = SyncBackoff(baseMs = 20, jitter = 0.0), changeDebounceMs = 10_000)
        val job = launch { scheduler.run() }
        withTimeout(5_000) { while (engine.consecutiveFailures < 1) delay(10) }
        delay(300)
        assertEquals(SyncFailureKind.AUTH, engine.lastFailure)
        assertEquals(1, engine.consecutiveFailures)
        job.cancel()
        yield()
        db.close()
    }
}
