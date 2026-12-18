package uz.mylive.planner.core.database

import androidx.room3.migration.Migration
import androidx.sqlite.execSQL

/**
 * 1 -> 2: a change the server rejects stays in the outbox as REJECTED with its reason, so the user
 * can retry or discard it after a restart (AUD-004). Existing rows are pending changes.
 */
val MIGRATION_1_2: Migration = Migration(1, 2) { connection ->
    connection.execSQL("ALTER TABLE outbox ADD COLUMN state TEXT NOT NULL DEFAULT 'PENDING'")
    connection.execSQL("ALTER TABLE outbox ADD COLUMN rejectReason TEXT")
}

/** Every schema migration, oldest first. Add the next one here when the version goes up. */
val PLANNER_MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2)
