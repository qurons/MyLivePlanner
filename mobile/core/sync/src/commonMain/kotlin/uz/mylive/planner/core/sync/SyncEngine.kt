package uz.mylive.planner.core.sync

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import uz.mylive.planner.core.database.OutboxDao
import uz.mylive.planner.core.database.OutboxEntity
import uz.mylive.planner.core.database.SyncStateDao
import uz.mylive.planner.core.database.SyncStateEntity
import uz.mylive.planner.core.network.PlannerApiClient
import uz.mylive.planner.core.network.SyncItemDto
import uz.mylive.planner.core.network.SyncPushRequestDto

/** A local change the server refused; it stays on the device until the user retries or discards it (AUD-004). */
data class SyncRejection(val entity: String, val entityId: String, val reason: String, val changeId: String = "")

/**
 * One local database per process, so one sync at a time per process: the foreground scheduler, the
 * background worker and a manual "retry" never push or move the pull cursor concurrently (AUD-007).
 */
private val processSyncMutex = Mutex()

/** clientUpdatedAt on the wire: ISO-8601 in UTC, e.g. 2026-12-18T08:47:33.123Z (ADR-0001, AUD-003). */
fun epochMillisToIsoUtc(epochMs: Long): String = kotlin.time.Instant.fromEpochMilliseconds(epochMs).toString()

enum class SyncStatus {
    SYNCED,
    PENDING,
    SYNCING,
    ERROR
}

/**
 * Offline-first Outbox -> Push -> Pull sync coordinator (TZ Section 11.3).
 */
class SyncEngine(
    private val outboxDao: OutboxDao,
    private val syncStateDao: SyncStateDao,
    private val apiClient: PlannerApiClient,
    private val deviceId: String,
    private val applier: SyncChangeApplier,
    private val nowMs: () -> Long = { kotlin.time.Clock.System.now().toEpochMilliseconds() }
) {
    private val _status = MutableStateFlow(SyncStatus.SYNCED)
    val status: StateFlow<SyncStatus> = _status.asStateFlow()

    /** Changes the server refused. Persisted in the outbox, so they survive a restart. */
    val rejections: Flow<List<SyncRejection>> = outboxDao.observeRejected().map { rows ->
        rows.map { SyncRejection(it.entity, it.entityId, it.rejectReason ?: "UNKNOWN", it.changeId) }
    }

    /** Attempt/failure bookkeeping behind [observeDiagnostics]; rejections live in the outbox. */
    private data class AttemptState(
        val lastSyncedAtMs: Long? = null,
        val lastAttemptAtMs: Long? = null,
        val lastFailure: SyncFailureKind? = null,
        val consecutiveFailures: Int = 0
    )

    private val attempts = MutableStateFlow(AttemptState())

    /** Why the latest attempt failed, or null after a success. Read by [SyncScheduler] to pick a retry delay. */
    val lastFailure: SyncFailureKind? get() = attempts.value.lastFailure
    val consecutiveFailures: Int get() = attempts.value.consecutiveFailures

    companion object {
        const val PULL_PAGE_SIZE = 200
    }

    fun observePendingCount(): Flow<Int> = outboxDao.observePendingCount()

    /** Status, pending count and failure/rejection details combined for user-visible recovery states. */
    fun observeDiagnostics(): Flow<SyncDiagnostics> =
        combine(_status, outboxDao.observePendingCount(), attempts, rejections) { status, pending, a, rejected ->
            SyncDiagnostics(
                status = status,
                pendingCount = pending,
                lastSyncedAtMs = a.lastSyncedAtMs,
                lastAttemptAtMs = a.lastAttemptAtMs,
                lastFailure = a.lastFailure,
                consecutiveFailures = a.consecutiveFailures,
                rejections = rejected
            )
        }.onStart {
            if (attempts.value.lastSyncedAtMs == null) {
                val persisted = syncStateDao.get()?.lastSyncedAt
                if (persisted != null) {
                    attempts.update { if (it.lastSyncedAtMs == null) it.copy(lastSyncedAtMs = persisted) else it }
                }
            }
        }

    /** Drops every rejected change; the server copy stays as the truth. */
    suspend fun dismissRejections() {
        outboxDao.deleteAllRejected()
    }

    /** Drops one rejected change. */
    suspend fun discardRejected(changeId: String) {
        outboxDao.deleteRejected(listOf(changeId))
    }

    /** Puts a rejected change back in the queue and syncs, e.g. after the reason went away. */
    suspend fun retryRejected(changeId: String): Result<Long> {
        if (outboxDao.requeueRejected(listOf(changeId)) > 0) _status.value = SyncStatus.PENDING
        return synchronize()
    }

    suspend fun enqueueChange(changeId: String, entity: String, entityId: String, op: String, payloadJson: String, nowMs: Long) {
        outboxDao.enqueue(
            OutboxEntity(
                changeId = changeId,
                entity = entity,
                entityId = entityId,
                op = op,
                payloadJson = payloadJson,
                createdAt = nowMs
            )
        )
        // The newer change supersedes anything refused earlier for the same record.
        outboxDao.deleteRejectedFor(entity, entityId)
        _status.value = SyncStatus.PENDING
    }

    /** Push then pull. Callers queue up behind a sync already running in this process. */
    suspend fun synchronize(): Result<Long> = processSyncMutex.withLock { synchronizeLocked() }

    private suspend fun synchronizeLocked(): Result<Long> {
        return runCatching {
            _status.value = SyncStatus.SYNCING
            attempts.update { it.copy(lastAttemptAtMs = nowMs()) }
            val pending = outboxDao.pending(500)
            if (pending.isNotEmpty()) {
                val items = pending.map { item ->
                    SyncItemDto(
                        changeId = item.changeId,
                        entity = item.entity,
                        op = item.op,
                        clientUpdatedAt = epochMillisToIsoUtc(item.createdAt),
                        data = Json.parseToJsonElement(item.payloadJson).jsonObject
                    )
                }
                val pushRes = apiClient.pushSync(SyncPushRequestDto(deviceId, items))
                if (pushRes.accepted.isNotEmpty()) {
                    outboxDao.deleteByIds(pushRes.accepted)
                }
                // A rejection is deterministic, so the change must not block the queue or retry forever.
                // It is kept with its reason until the user retries or discards it.
                val byId = pending.associateBy { it.changeId }
                pushRes.rejected.forEach { r ->
                    val id = r.changeId ?: return@forEach
                    if (id in byId) outboxDao.markRejected(id, r.reason)
                }
            }

            // Pull pages until caught up. Each page is applied to the local database before its cursor
            // is saved, so after a crash the next sync resumes from the last fully applied page.
            var cursor = (syncStateDao.get() ?: SyncStateEntity()).serverSeq
            var syncedAt = nowMs()
            while (true) {
                val page = apiClient.pullSync(cursor, PULL_PAGE_SIZE)
                applier.apply(page.changes)
                syncedAt = nowMs()
                syncStateDao.save(
                    SyncStateEntity(
                        serverSeq = page.nextCursor,
                        lastSyncedAt = syncedAt
                    )
                )
                val advanced = page.nextCursor > cursor
                cursor = page.nextCursor
                if (page.changes.size < PULL_PAGE_SIZE || !advanced) break
            }
            val pullRes = cursor
            attempts.update { it.copy(lastSyncedAtMs = syncedAt, lastFailure = null, consecutiveFailures = 0) }
            _status.value = SyncStatus.SYNCED
            pullRes
        }.onFailure { error ->
            if (error !is CancellationException) {
                val kind = classifySyncFailure(error)
                attempts.update { it.copy(lastFailure = kind, consecutiveFailures = it.consecutiveFailures + 1) }
            }
            _status.value = SyncStatus.ERROR
        }
    }
}
