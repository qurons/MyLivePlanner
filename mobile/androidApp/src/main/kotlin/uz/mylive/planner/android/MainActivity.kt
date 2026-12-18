package uz.mylive.planner.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import org.koin.core.context.GlobalContext
import uz.mylive.planner.LivePlannerRootApp
import uz.mylive.planner.core.database.buildPlannerDatabase
import uz.mylive.planner.core.database.getAndroidDatabaseBuilder
import uz.mylive.planner.core.network.KeystoreTokenStore
import uz.mylive.planner.initPlannerKoin

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val db = buildPlannerDatabase(getAndroidDatabaseBuilder(applicationContext))
        GlobalContext.stopKoin()
        val koin = initPlannerKoin(
            db = db,
            baseUrl = BuildConfig.API_BASE_URL,
            tokenStore = KeystoreTokenStore(applicationContext),
            google = AndroidGoogleSignIn(this, BuildConfig.GOOGLE_WEB_CLIENT_ID),
            prefs = SharedPreferenceStore(applicationContext)
        )
        setContent {
            LivePlannerRootApp(koin = koin)
        }
    }
}
