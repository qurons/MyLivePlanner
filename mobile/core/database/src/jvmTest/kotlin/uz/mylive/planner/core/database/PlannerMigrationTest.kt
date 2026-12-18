package uz.mylive.planner.core.database

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** A version 1 database (as shipped) opens as version 2 without losing unsent changes. */
class PlannerMigrationTest {

    // Tables exactly as schemas/.../1.json creates them.
    private val v1Schema = listOf(
        "CREATE TABLE IF NOT EXISTS `goals` (`id` TEXT NOT NULL, `parentId` TEXT, `level` TEXT NOT NULL, `areaCode` TEXT NOT NULL, `title` TEXT NOT NULL, `why` TEXT, `metricType` TEXT NOT NULL, `startValue` REAL NOT NULL, `targetValue` REAL NOT NULL, `currentValue` REAL NOT NULL, `progress` REAL NOT NULL, `status` TEXT NOT NULL, `dueDate` TEXT, `updatedAt` INTEGER NOT NULL, `deletedAt` INTEGER, PRIMARY KEY(`id`))",
        "CREATE TABLE IF NOT EXISTS `tasks` (`id` TEXT NOT NULL, `goalId` TEXT, `title` TEXT NOT NULL, `dueDate` TEXT, `startTime` TEXT, `durationMin` INTEGER NOT NULL, `quadrant` TEXT NOT NULL, `status` TEXT NOT NULL, `isBigRock` INTEGER NOT NULL, `isMit` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `deletedAt` INTEGER, PRIMARY KEY(`id`))",
        "CREATE TABLE IF NOT EXISTS `habits` (`id` TEXT NOT NULL, `goalId` TEXT, `title` TEXT NOT NULL, `identityStatement` TEXT, `minimalVersion` TEXT, `cueTime` TEXT, `cuePlace` TEXT, `streakCurrent` INTEGER NOT NULL, `streakBest` INTEGER NOT NULL, `doneToday` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `deletedAt` INTEGER, PRIMARY KEY(`id`))",
        "CREATE TABLE IF NOT EXISTS `accounts` (`id` TEXT NOT NULL, `type` TEXT NOT NULL, `name` TEXT NOT NULL, `currency` TEXT NOT NULL, `balance` REAL NOT NULL, `updatedAt` INTEGER NOT NULL, `deletedAt` INTEGER, PRIMARY KEY(`id`))",
        "CREATE TABLE IF NOT EXISTS `transactions` (`id` TEXT NOT NULL, `accountId` TEXT NOT NULL, `type` TEXT NOT NULL, `amount` REAL NOT NULL, `currency` TEXT NOT NULL, `categoryName` TEXT NOT NULL, `note` TEXT, `occurredAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `deletedAt` INTEGER, PRIMARY KEY(`id`))",
        "CREATE TABLE IF NOT EXISTS `outbox` (`changeId` TEXT NOT NULL, `entity` TEXT NOT NULL, `entityId` TEXT NOT NULL, `op` TEXT NOT NULL, `payloadJson` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`changeId`))",
        "CREATE TABLE IF NOT EXISTS `sync_state` (`key` TEXT NOT NULL, `serverSeq` INTEGER NOT NULL, `lastSyncedAt` INTEGER, PRIMARY KEY(`key`))",
        "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)",
        "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'feb8894c614821b918b952e5259d4e62')"
    )

    @Test
    fun version1OutboxRowsSurviveAsPending() = runTest {
        val file = File.createTempFile("planner-v1", ".db").apply { delete(); deleteOnExit() }
        BundledSQLiteDriver().open(file.absolutePath).also { c ->
            v1Schema.forEach { c.execSQL(it) }
            c.execSQL("INSERT INTO outbox VALUES ('chg-1', 'task', 'task-1', 'UPSERT', '{}', 5)")
            c.execSQL("PRAGMA user_version = 1")
        }.close()

        val db = buildPlannerDatabase(getJvmDatabaseBuilder(file.absolutePath))
        val pending = db.outboxDao().pending()
        assertEquals(listOf("chg-1"), pending.map { it.changeId })
        assertEquals(OUTBOX_PENDING, pending.single().state)
        assertNull(pending.single().rejectReason)
        assertEquals(1, db.outboxDao().observePendingCount().first())
        db.close()
        file.delete()
    }

    @Test
    fun rejectedChangesLeaveTheQueueUntilRequeued() = runTest {
        val db = createInMemoryPlannerDatabase()
        val dao = db.outboxDao()
        dao.enqueue(OutboxEntity("a", "task", "t1", "UPSERT", "{}", 1))
        dao.enqueue(OutboxEntity("b", "task", "t2", "UPSERT", "{}", 2))
        dao.markRejected("a", "INVALID_FIELD")

        assertEquals(listOf("b"), dao.pending().map { it.changeId })
        assertEquals(listOf("t2"), dao.pendingEntityIds())
        assertEquals(1, dao.observePendingCount().first())
        assertEquals("INVALID_FIELD", dao.observeRejected().first().single().rejectReason)

        assertEquals(1, dao.requeueRejected(listOf("a", "b")))
        assertEquals(listOf("a", "b"), dao.pending().map { it.changeId })
        assertNull(dao.pending().first().rejectReason)

        dao.markRejected("b", "NOT_OWNED")
        dao.deleteRejectedFor("task", "t2")
        assertEquals(listOf("a"), dao.pending().map { it.changeId })
        assertEquals(0, dao.observeRejected().first().size)
        db.close()
    }
}
