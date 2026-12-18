package uz.mylive.planner.core.database

import androidx.room3.ConstructedBy
import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

@Database(
    entities = [
        GoalEntity::class,
        TaskEntity::class,
        HabitEntity::class,
        AccountEntity::class,
        TransactionEntity::class,
        OutboxEntity::class,
        SyncStateEntity::class
    ],
    version = 1,
    exportSchema = true
)
@ConstructedBy(PlannerDatabaseConstructor::class)
abstract class PlannerDatabase : RoomDatabase() {
    abstract fun goalDao(): GoalDao
    abstract fun taskDao(): TaskDao
    abstract fun habitDao(): HabitDao
    abstract fun financeDao(): FinanceDao
    abstract fun outboxDao(): OutboxDao
    abstract fun syncStateDao(): SyncStateDao
    abstract fun wipeDao(): WipeDao
}

@Suppress("KotlinNoActualForExpect")
expect object PlannerDatabaseConstructor : RoomDatabaseConstructor<PlannerDatabase> {
    override fun initialize(): PlannerDatabase
}

fun buildPlannerDatabase(builder: RoomDatabase.Builder<PlannerDatabase>): PlannerDatabase {
    return builder
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()
}
