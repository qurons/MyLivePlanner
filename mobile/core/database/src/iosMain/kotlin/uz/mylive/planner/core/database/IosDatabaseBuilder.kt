package uz.mylive.planner.core.database

import androidx.room3.Room
import androidx.room3.RoomDatabase
import platform.Foundation.NSHomeDirectory

fun getIosDatabaseBuilder(): RoomDatabase.Builder<PlannerDatabase> {
    val dbFilePath = NSHomeDirectory() + "/Documents/live_planner.db"
    return Room.databaseBuilder<PlannerDatabase>(name = dbFilePath)
}
