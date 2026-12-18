package uz.mylive.planner.android

import android.content.Context
import uz.mylive.planner.core.database.PlannerDatabase
import uz.mylive.planner.core.database.openEncryptedAndroidDatabase

/**
 * Process-wide objects shared by the activity and the background sync worker, so both use one
 * (encrypted) database instance; an activity re-created on rotation no longer opens a second one.
 */
object AndroidAppGraph {
    @Volatile private var db: PlannerDatabase? = null

    fun database(context: Context): PlannerDatabase =
        db ?: synchronized(this) {
            db ?: openEncryptedAndroidDatabase(context.applicationContext).also { db = it }
        }
}
