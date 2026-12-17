package uz.mylive.planner.core.database

import android.content.Context
import androidx.room3.Room
import androidx.room3.RoomDatabase

fun getAndroidDatabaseBuilder(context: Context): RoomDatabase.Builder<PlannerDatabase> {
    val dbFile = context.applicationContext.getDatabasePath("live_planner.db")
    return Room.databaseBuilder<PlannerDatabase>(
        context = context.applicationContext,
        name = dbFile.absolutePath
    )
}
