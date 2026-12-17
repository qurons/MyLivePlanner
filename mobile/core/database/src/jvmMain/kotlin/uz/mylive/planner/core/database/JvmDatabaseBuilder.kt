package uz.mylive.planner.core.database

import androidx.room3.Room
import androidx.room3.RoomDatabase
import java.io.File

fun getJvmDatabaseBuilder(dbPath: String = File(System.getProperty("java.io.tmpdir"), "live_planner.db").absolutePath): RoomDatabase.Builder<PlannerDatabase> {
    return Room.databaseBuilder<PlannerDatabase>(name = dbPath)
}

fun createInMemoryPlannerDatabase(): PlannerDatabase {
    return buildPlannerDatabase(Room.inMemoryDatabaseBuilder<PlannerDatabase>())
}
