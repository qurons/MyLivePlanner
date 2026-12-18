package uz.mylive.planner.core.database

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow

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
interface OutboxDao {
    @Query("SELECT * FROM outbox ORDER BY createdAt ASC, rowid ASC LIMIT :limit")
    suspend fun pending(limit: Int = 500): List<OutboxEntity>

    @Query("SELECT COUNT(*) FROM outbox")
    fun observePendingCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(item: OutboxEntity)

    @Query("DELETE FROM outbox WHERE changeId IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    /** Entity ids with local changes not yet accepted by the server. */
    @Query("SELECT DISTINCT entityId FROM outbox")
    suspend fun pendingEntityIds(): List<String>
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
    @Query("DELETE FROM outbox") suspend fun outbox()
    @Query("DELETE FROM sync_state") suspend fun syncState()
}

suspend fun PlannerDatabase.wipeUserData() {
    val w = wipeDao()
    w.outbox(); w.syncState(); w.transactions(); w.accounts(); w.tasks(); w.habits(); w.goals()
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
