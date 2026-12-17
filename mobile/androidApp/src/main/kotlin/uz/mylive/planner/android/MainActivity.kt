package uz.mylive.planner.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import uz.mylive.planner.LivePlannerRootApp
import uz.mylive.planner.core.database.buildPlannerDatabase
import uz.mylive.planner.core.database.getAndroidDatabaseBuilder
import uz.mylive.planner.initPlannerKoin

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val db = buildPlannerDatabase(getAndroidDatabaseBuilder(applicationContext))
        val koin = initPlannerKoin(db)
        setContent {
            LivePlannerRootApp(koin = koin)
        }
    }
}
