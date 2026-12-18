package uz.mylive.planner.core.database

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * 1 -> 2: a change the server rejects stays in the outbox as REJECTED with its reason, so the user
 * can retry or discard it after a restart (AUD-004). Existing rows are pending changes.
 */
val MIGRATION_1_2: Migration = Migration(1, 2) { connection ->
    connection.execSQL("ALTER TABLE outbox ADD COLUMN state TEXT NOT NULL DEFAULT 'PENDING'")
    connection.execSQL("ALTER TABLE outbox ADD COLUMN rejectReason TEXT")
}

/**
 * 2 -> 3 (AUD-008, AUD-010):
 * - money columns become exact minor units: `accounts.balance REAL` → `balanceMinor INTEGER`,
 *   `transactions.amount REAL` → `amountMinor INTEGER` (value × 100, rounded half away from zero);
 * - new `weekly_reviews` table.
 * SQLite cannot change a column's type, so both money tables are rebuilt; data is kept.
 */
val MIGRATION_2_3: Migration = object : Migration(2, 3) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `accounts_new` (`id` TEXT NOT NULL, `type` TEXT NOT NULL, `name` TEXT NOT NULL, " +
                "`currency` TEXT NOT NULL, `balanceMinor` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `deletedAt` INTEGER, PRIMARY KEY(`id`))"
        )
        connection.execSQL(
            "INSERT INTO `accounts_new` (`id`, `type`, `name`, `currency`, `balanceMinor`, `updatedAt`, `deletedAt`) " +
                "SELECT `id`, `type`, `name`, `currency`, CAST(ROUND(`balance` * 100) AS INTEGER), `updatedAt`, `deletedAt` FROM `accounts`"
        )
        connection.execSQL("DROP TABLE `accounts`")
        connection.execSQL("ALTER TABLE `accounts_new` RENAME TO `accounts`")

        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `transactions_new` (`id` TEXT NOT NULL, `accountId` TEXT NOT NULL, `type` TEXT NOT NULL, " +
                "`amountMinor` INTEGER NOT NULL, `currency` TEXT NOT NULL, `categoryName` TEXT NOT NULL, `note` TEXT, " +
                "`occurredAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `deletedAt` INTEGER, PRIMARY KEY(`id`))"
        )
        connection.execSQL(
            "INSERT INTO `transactions_new` (`id`, `accountId`, `type`, `amountMinor`, `currency`, `categoryName`, `note`, `occurredAt`, `updatedAt`, `deletedAt`) " +
                "SELECT `id`, `accountId`, `type`, CAST(ROUND(`amount` * 100) AS INTEGER), `currency`, `categoryName`, `note`, `occurredAt`, `updatedAt`, `deletedAt` FROM `transactions`"
        )
        connection.execSQL("DROP TABLE `transactions`")
        connection.execSQL("ALTER TABLE `transactions_new` RENAME TO `transactions`")

        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `weekly_reviews` (`weekStart` TEXT NOT NULL, `id` TEXT NOT NULL, `lesson` TEXT NOT NULL, " +
                "`influenceStep` TEXT NOT NULL, `physical` INTEGER NOT NULL, `mental` INTEGER NOT NULL, `social` INTEGER NOT NULL, " +
                "`spiritual` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `deletedAt` INTEGER, PRIMARY KEY(`weekStart`))"
        )
    }
}

/** Every schema migration, oldest first. Add the next one here when the version goes up. */
val PLANNER_MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3)
