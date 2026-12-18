package uz.mylive.planner.core.database

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MigrationTest {

    /** A version-1 database as shipped, with REAL money columns. */
    private fun createVersion1(path: String) {
        val conn = BundledSQLiteDriver().open(path)
        try {
            conn.execSQL("CREATE TABLE IF NOT EXISTS `goals` (`id` TEXT NOT NULL, `parentId` TEXT, `level` TEXT NOT NULL, `areaCode` TEXT NOT NULL, `title` TEXT NOT NULL, `why` TEXT, `metricType` TEXT NOT NULL, `startValue` REAL NOT NULL, `targetValue` REAL NOT NULL, `currentValue` REAL NOT NULL, `progress` REAL NOT NULL, `status` TEXT NOT NULL, `dueDate` TEXT, `updatedAt` INTEGER NOT NULL, `deletedAt` INTEGER, PRIMARY KEY(`id`))")
            conn.execSQL("CREATE TABLE IF NOT EXISTS `tasks` (`id` TEXT NOT NULL, `goalId` TEXT, `title` TEXT NOT NULL, `dueDate` TEXT, `startTime` TEXT, `durationMin` INTEGER NOT NULL, `quadrant` TEXT NOT NULL, `status` TEXT NOT NULL, `isBigRock` INTEGER NOT NULL, `isMit` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `deletedAt` INTEGER, PRIMARY KEY(`id`))")
            conn.execSQL("CREATE TABLE IF NOT EXISTS `habits` (`id` TEXT NOT NULL, `goalId` TEXT, `title` TEXT NOT NULL, `identityStatement` TEXT, `minimalVersion` TEXT, `cueTime` TEXT, `cuePlace` TEXT, `streakCurrent` INTEGER NOT NULL, `streakBest` INTEGER NOT NULL, `doneToday` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `deletedAt` INTEGER, PRIMARY KEY(`id`))")
            conn.execSQL("CREATE TABLE IF NOT EXISTS `accounts` (`id` TEXT NOT NULL, `type` TEXT NOT NULL, `name` TEXT NOT NULL, `currency` TEXT NOT NULL, `balance` REAL NOT NULL, `updatedAt` INTEGER NOT NULL, `deletedAt` INTEGER, PRIMARY KEY(`id`))")
            conn.execSQL("CREATE TABLE IF NOT EXISTS `transactions` (`id` TEXT NOT NULL, `accountId` TEXT NOT NULL, `type` TEXT NOT NULL, `amount` REAL NOT NULL, `currency` TEXT NOT NULL, `categoryName` TEXT NOT NULL, `note` TEXT, `occurredAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `deletedAt` INTEGER, PRIMARY KEY(`id`))")
            conn.execSQL("CREATE TABLE IF NOT EXISTS `outbox` (`changeId` TEXT NOT NULL, `entity` TEXT NOT NULL, `entityId` TEXT NOT NULL, `op` TEXT NOT NULL, `payloadJson` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`changeId`))")
            conn.execSQL("CREATE TABLE IF NOT EXISTS `sync_state` (`key` TEXT NOT NULL, `serverSeq` INTEGER NOT NULL, `lastSyncedAt` INTEGER, PRIMARY KEY(`key`))")
            conn.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            conn.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'feb8894c614821b918b952e5259d4e62')")
            conn.execSQL("INSERT INTO accounts VALUES ('a1', 'CASH', 'Naqd', 'UZS', 1250000.3, 1, NULL)")
            conn.execSQL("INSERT INTO accounts VALUES ('a2', 'CARD', 'Card', 'USD', 0.1, 1, NULL)")
            conn.execSQL("INSERT INTO outbox VALUES ('chg-1', 'transaction', 't1', 'UPSERT', '{}', 5)")
            conn.execSQL("INSERT INTO transactions VALUES ('t1', 'a1', 'EXPENSE', 45000.005, 'UZS', 'Food', 'non', 10, 10, NULL)")
            conn.execSQL("PRAGMA user_version = 1")
        } finally {
            conn.close()
        }
    }

    @Test
    fun version1MoneyBecomesExactMinorUnitsThroughEveryMigration() = runTest {
        val file = File.createTempFile("planner-v1", ".db").also { it.delete() }
        try {
            createVersion1(file.absolutePath)
            val db = buildPlannerDatabase(getJvmDatabaseBuilder(file.absolutePath))
            val accounts = db.financeDao().observeAccounts().first().associateBy { it.id }
            assertEquals(125_000_030L, accounts.getValue("a1").balanceMinor)
            assertEquals(10L, accounts.getValue("a2").balanceMinor)
            val tx = db.financeDao().getTransaction("t1")!!
            assertEquals(4_500_001L, tx.amountMinor)
            assertEquals("non", tx.note)
            assertNull(db.weeklyReviewDao().getByWeek("2026-12-14"))
            assertEquals(listOf("chg-1"), db.outboxDao().pending().map { it.changeId }) // kept by 1 -> 2
            db.close()
        } finally {
            file.delete()
        }
    }

    @Test
    fun weeklyReviewIsKeptPerWeekAndWipedWithUserData() = runTest {
        val db = createInMemoryPlannerDatabase()
        db.weeklyReviewDao().upsert(WeeklyReviewEntity(weekStart = "2026-12-14", id = "r1", lesson = "x", physical = true, updatedAt = 1))
        assertEquals("x", db.weeklyReviewDao().observe("2026-12-14").first()?.lesson)
        db.wipeUserData()
        assertNull(db.weeklyReviewDao().getByWeek("2026-12-14"))
        db.close()
    }
}
