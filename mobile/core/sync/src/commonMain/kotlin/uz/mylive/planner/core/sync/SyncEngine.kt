package uz.mylive.planner.core.sync

import kotlinx.coroutines.flow.Flow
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

data class SyncRejection(val entity: String, val entityId: String, val reason: String)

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

    private val _lastRejected = MutableStateFlow<List<SyncRejection>>(emptyList())
    /** Changes the server refused in the last push; the local copy is corrected by the next pull. */
    val lastRejected: StateFlow<List<SyncRejection>> = _lastRejected.asStateFlow()

    /** Attempt/failure bookkeeping behind [observeDiagnostics]; rejections live in [_lastRejected]. */
    private data class AttemptState(
        val lastSyncedAtMs: Long? = null,
        val lastAttemptAtMs: Long? = null,
        val lastFailure: SyncFailureKind? = null,
        val consecutiveFailures: Int = 0
    )

    private val attempts = MutableStateFlow(AttemptState())

    companion object {
        const val PULL_PAGE_SIZE = 200
    }

    fun observePendingCount(): Flow<Int> = outboxDao.observePendingCount()

    /** Status, pending count and failure/rejection details combined for user-visible recovery states. */
    fun observeDiagnostics(): Flow<SyncDiagnostics> =
        combine(_status, outboxDao.observePendingCount(), attempts, _lastRejected) { status, pending, a, rejected ->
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

    /** The user has seen the rejected changes; stop reporting them. */
    fun dismissRejections() {
        _lastRejected.value = emptyList()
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
        _status.value = SyncStatus.PENDING
    }

    suspend fun synchronize(): Result<Long> {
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
                        clientUpdatedAt = item.createdAt.toString(),
                        data = Json.parseToJsonElement(item.payloadJson).jsonObject
                    )
                }
                val pushRes = apiClient.pushSync(SyncPushRequestDto(deviceId, items))
                if (pushRes.accepted.isNotEmpty()) {
                    outboxDao.deleteByIds(pushRes.accepted)
                }
                // A rejection is deterministic: keeping the item would block it and retry forever.
                val byId = pending.associateBy { it.changeId }
                val rejected = pushRes.rejected.mapNotNull { r ->
                    val item = r.changeId?.let(byId::get) ?: return@mapNotNull null
                    SyncRejection(item.entity, item.entityId, r.reason)
                }
                val rejectedIds = pushRes.rejected.mapNotNull { it.changeId }.filter { it in byId }
                if (rejectedIds.isNotEmpty()) outboxDao.deleteByIds(rejectedIds)
                _lastRejected.value = rejected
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
