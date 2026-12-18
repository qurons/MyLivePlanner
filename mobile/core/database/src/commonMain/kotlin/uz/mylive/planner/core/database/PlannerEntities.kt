package uz.mylive.planner.core.database

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey

@Entity(tableName = "goals")
data class GoalEntity(
    @PrimaryKey val id: String,
    val parentId: String? = null,
    val level: String = "YEARLY",
    val areaCode: String = "CAREER",
    val title: String,
    val why: String? = null,
    val metricType: String = "PERCENT",
    val startValue: Double = 0.0,
    val targetValue: Double = 100.0,
    val currentValue: Double = 0.0,
    val progress: Double = 0.0,
    val status: String = "ACTIVE",
    val dueDate: String? = null,
    val updatedAt: Long,
    val deletedAt: Long? = null
)

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey val id: String,
    val goalId: String? = null,
    val title: String,
    val dueDate: String? = null,
    val startTime: String? = null,
    val durationMin: Int = 30,
    val quadrant: String = "Q2",
    val status: String = "TODO",
    val isBigRock: Boolean = false,
    val isMit: Boolean = false,
    val updatedAt: Long,
    val deletedAt: Long? = null
)

@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey val id: String,
    val goalId: String? = null,
    val title: String,
    val identityStatement: String? = null,
    val minimalVersion: String? = null,
    val cueTime: String? = null,
    val cuePlace: String? = null,
    val streakCurrent: Int = 0,
    val streakBest: Int = 0,
    val doneToday: Boolean = false,
    val updatedAt: Long,
    val deletedAt: Long? = null
)

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val id: String,
    val type: String = "CASH",
    val name: String,
    val currency: String = "UZS",
    val balance: Double = 0.0,
    val updatedAt: Long,
    val deletedAt: Long? = null
)

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey val id: String,
    val accountId: String,
    val type: String, // INCOME, EXPENSE, TRANSFER
    val amount: Double,
    val currency: String = "UZS",
    val categoryName: String = "Oziq-ovqat",
    val note: String? = null,
    val occurredAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null
)

@Entity(tableName = "outbox")
data class OutboxEntity(
    @PrimaryKey val changeId: String,
    val entity: String,
    val entityId: String,
    val op: String, // UPSERT, DELETE
    val payloadJson: String,
    val createdAt: Long,
    /** [OUTBOX_PENDING] waits to be pushed; [OUTBOX_REJECTED] was refused by the server and waits for the user. */
    @ColumnInfo(defaultValue = "'$OUTBOX_PENDING'") val state: String = OUTBOX_PENDING,
    /** The server's reason code for a rejected change, e.g. INVALID_FIELD. */
    val rejectReason: String? = null
)

const val OUTBOX_PENDING = "PENDING"
const val OUTBOX_REJECTED = "REJECTED"

@Entity(tableName = "sync_state")
data class SyncStateEntity(
    @PrimaryKey val key: String = "default",
    val serverSeq: Long = 0L,
    val lastSyncedAt: Long? = null
)
