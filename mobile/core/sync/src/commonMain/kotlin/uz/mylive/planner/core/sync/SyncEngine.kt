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
    private val deviceId: String
) {
    private val _status = MutableStateFlow(SyncStatus.SYNCED)
    val status: StateFlow<SyncStatus> = _status.asStateFlow()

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
            }

            val currentState = syncStateDao.get() ?: SyncStateEntity()
            val pullRes = apiClient.pullSync(currentState.serverSeq)
            syncStateDao.save(
                SyncStateEntity(
                    serverSeq = pullRes.nextCursor,
                    lastSyncedAt = kotlin.time.Clock.System.now().toEpochMilliseconds()
                )
            )
            _status.value = SyncStatus.SYNCED
            pullRes.nextCursor
        }.onFailure {
            _status.value = SyncStatus.ERROR
        }
    }
}
