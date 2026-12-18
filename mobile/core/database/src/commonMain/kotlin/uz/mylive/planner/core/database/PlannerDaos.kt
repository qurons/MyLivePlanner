package uz.mylive.planner.core.database

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.withWriteTransaction
import kotlinx.coroutines.flow.Flow
import kotlin.coroutines.cancellation.CancellationException

@Dao
interface GoalDao {
    @Query("SELECT * FROM goals WHERE deletedAt IS NULL ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<GoalEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(goal: GoalEntity)

    @Query("UPDATE goals SET deletedAt = :deletedAt, updatedAt = :deletedAt WHERE id = :id")
    suspend fun softDelete(id: String, deletedAt: Long)

    @Query("SELECT * FROM goals WHERE id = :id")
    suspend fun getById(id: String): GoalEntity?
}

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks WHERE deletedAt IS NULL ORDER BY isMit DESC, updatedAt DESC")
    fun observeAll(): Flow<List<TaskEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(task: TaskEntity)

    @Query("UPDATE tasks SET status = :status, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateStatus(id: String, status: String, updatedAt: Long)

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun getById(id: String): TaskEntity?

    @Query("UPDATE tasks SET deletedAt = :deletedAt, updatedAt = :deletedAt WHERE id = :id")
    suspend fun softDelete(id: String, deletedAt: Long)
}

@Dao
interface HabitDao {
    @Query("SELECT * FROM habits WHERE deletedAt IS NULL ORDER BY updatedAt ASC")
    fun observeAll(): Flow<List<HabitEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(habit: HabitEntity)

    @Query("SELECT * FROM habits WHERE id = :id")
    suspend fun getById(id: String): HabitEntity?

    @Query("UPDATE habits SET deletedAt = :deletedAt, updatedAt = :deletedAt WHERE id = :id")
    suspend fun softDelete(id: String, deletedAt: Long)
}

@Dao
interface FinanceDao {
    @Query("SELECT * FROM accounts WHERE deletedAt IS NULL ORDER BY updatedAt ASC")
    fun observeAccounts(): Flow<List<AccountEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccount(account: AccountEntity)

    @Query("SELECT * FROM transactions WHERE deletedAt IS NULL ORDER BY occurredAt DESC")
    fun observeTransactions(): Flow<List<TransactionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransaction(tx: TransactionEntity)

    @Query("SELECT * FROM accounts WHERE id = :id")
    suspend fun getAccount(id: String): AccountEntity?

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getTransaction(id: String): TransactionEntity?

    @Query("UPDATE accounts SET deletedAt = :deletedAt, updatedAt = :deletedAt WHERE id = :id")
    suspend fun softDeleteAccount(id: String, deletedAt: Long)

    @Query("UPDATE transactions SET deletedAt = :deletedAt, updatedAt = :deletedAt WHERE id = :id")
    suspend fun softDeleteTransaction(id: String, deletedAt: Long)
}

@Dao
interface WeeklyReviewDao {
    @Query("SELECT * FROM weekly_reviews WHERE weekStart = :weekStart AND deletedAt IS NULL")
    fun observe(weekStart: String): Flow<WeeklyReviewEntity?>

    @Query("SELECT * FROM weekly_reviews WHERE weekStart = :weekStart")
    suspend fun getByWeek(weekStart: String): WeeklyReviewEntity?

    @Query("SELECT * FROM weekly_reviews WHERE id = :id")
    suspend fun getById(id: String): WeeklyReviewEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(review: WeeklyReviewEntity)

    @Query("UPDATE weekly_reviews SET deletedAt = :deletedAt, updatedAt = :deletedAt WHERE id = :id")
    suspend fun softDelete(id: String, deletedAt: Long)
}

@Dao
interface OutboxDao {
    /** Changes waiting to be pushed, oldest first. Rejected changes wait for the user instead. */
    @Query("SELECT * FROM outbox WHERE state = 'PENDING' ORDER BY createdAt ASC, rowid ASC LIMIT :limit")
    suspend fun pending(limit: Int = 500): List<OutboxEntity>

    @Query("SELECT COUNT(*) FROM outbox WHERE state = 'PENDING'")
    fun observePendingCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(item: OutboxEntity)

    @Query("DELETE FROM outbox WHERE changeId IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    /** Entity ids with local changes not yet accepted by the server. Rejected changes do not hold back the server copy. */
    @Query("SELECT DISTINCT entityId FROM outbox WHERE state = 'PENDING'")
    suspend fun pendingEntityIds(): List<String>

    /** Keeps a change the server refused, with its reason, until the user retries or discards it. */
    @Query("UPDATE outbox SET state = 'REJECTED', rejectReason = :reason WHERE changeId = :changeId")
    suspend fun markRejected(changeId: String, reason: String)

    @Query("SELECT * FROM outbox WHERE state = 'REJECTED' ORDER BY createdAt ASC, rowid ASC")
    fun observeRejected(): Flow<List<OutboxEntity>>

    /** Puts rejected changes back in the queue; returns how many were moved. */
    @Query("UPDATE outbox SET state = 'PENDING', rejectReason = NULL WHERE state = 'REJECTED' AND changeId IN (:ids)")
    suspend fun requeueRejected(ids: List<String>): Int

    @Query("DELETE FROM outbox WHERE state = 'REJECTED' AND changeId IN (:ids)")
    suspend fun deleteRejected(ids: List<String>)

    @Query("DELETE FROM outbox WHERE state = 'REJECTED'")
    suspend fun deleteAllRejected()

    /** A newer local change to the same record replaces any rejected one. */
    @Query("DELETE FROM outbox WHERE state = 'REJECTED' AND entity = :entity AND entityId = :entityId")
    suspend fun deleteRejectedFor(entity: String, entityId: String)
}

@Dao
interface SyncStateDao {
    @Query("SELECT * FROM sync_state WHERE key = 'default'")
    suspend fun get(): SyncStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(state: SyncStateEntity)
}

/** Removes everything stored for the signed-in account: data, unsent changes and the sync cursor. */
@Dao
interface WipeDao {
    @Query("DELETE FROM goals") suspend fun goals()
    @Query("DELETE FROM tasks") suspend fun tasks()
    @Query("DELETE FROM habits") suspend fun habits()
    @Query("DELETE FROM transactions") suspend fun transactions()
    @Query("DELETE FROM accounts") suspend fun accounts()
    @Query("DELETE FROM weekly_reviews") suspend fun weeklyReviews()
    @Query("DELETE FROM outbox") suspend fun outbox()
    @Query("DELETE FROM sync_state") suspend fun syncState()
}

/**
 * Deletes every account-owned row in one write transaction: either all of it goes, or none of it
 * does. A half-wiped database would mix the old account's leftovers with the new account's data.
 */
suspend fun PlannerDatabase.wipeUserData() = wipeUserData(beforeCommit = {})

/** [beforeCommit] runs inside the transaction after the deletes; tests use it to fail mid-wipe. */
internal suspend fun PlannerDatabase.wipeUserData(beforeCommit: suspend () -> Unit) {
    withWriteTransaction {
        val w = wipeDao()
        w.outbox(); w.syncState(); w.transactions(); w.accounts(); w.weeklyReviews(); w.tasks(); w.habits(); w.goals()
        beforeCommit()
    }
}

/**
 * Makes local data safe for [currentUser] before anything reads or syncs it (AUD-002).
 *
 * When another account's data is present it is wiped first. Only after a successful wipe is
 * [currentUser] recorded as the owner. If the wipe fails, the owner stays as it was and this
 * returns false: the caller must not show local data or sync, because the rows still belong to
 * someone else. The next attempt will try the wipe again.
 */
suspend fun claimLocalData(
    recordedOwner: String?,
    currentUser: String,
    freshSignIn: Boolean,
    wipe: suspend () -> Unit,
    recordOwner: (String) -> Unit,
): Boolean {
    if (mustWipeLocalData(recordedOwner, currentUser, freshSignIn)) {
        try {
            wipe()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            return false
        }
    }
    recordOwner(currentUser)
    return true
}

/**
 * Whether local data must be wiped before [currentUser] uses it. Data recorded for another account
 * always goes. With no owner recorded (installs before this check), data is kept for a user who
 * was already signed in, and wiped after a fresh sign-in, since nobody can say whose it is.
 */
fun mustWipeLocalData(recordedOwner: String?, currentUser: String, freshSignIn: Boolean): Boolean = when {
    recordedOwner == currentUser -> false
    recordedOwner == null -> freshSignIn
    else -> true
}
