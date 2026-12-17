package uz.mylive.planner.core.sync

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    private val applier: SyncChangeApplier
) {
    private val _status = MutableStateFlow(SyncStatus.SYNCED)
    val status: StateFlow<SyncStatus> = _status.asStateFlow()

    private val _lastRejected = MutableStateFlow<List<SyncRejection>>(emptyList())
    /** Changes the server refused in the last push; the local copy is corrected by the next pull. */
    val lastRejected: StateFlow<List<SyncRejection>> = _lastRejected.asStateFlow()

    companion object {
        const val PULL_PAGE_SIZE = 200
    }

    fun observePendingCount(): Flow<Int> = outboxDao.observePendingCount()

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
            while (true) {
                val page = apiClient.pullSync(cursor, PULL_PAGE_SIZE)
                applier.apply(page.changes)
                syncStateDao.save(
                    SyncStateEntity(
                        serverSeq = page.nextCursor,
                        lastSyncedAt = kotlin.time.Clock.System.now().toEpochMilliseconds()
                    )
                )
                val advanced = page.nextCursor > cursor
                cursor = page.nextCursor
                if (page.changes.size < PULL_PAGE_SIZE || !advanced) break
            }
            val pullRes = cursor
            _status.value = SyncStatus.SYNCED
            pullRes
        }.onFailure {
            _status.value = SyncStatus.ERROR
        }
    }
}
