package uz.mylive.planner.android

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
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
        AndroidPush.init(applicationContext)
        // Android 13+ asks once; a "no" means no pushes, and the system settings can change it later.
        if (AndroidPush.isConfigured && Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            registerForActivityResult(ActivityResultContracts.RequestPermission()) {}
                .launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        val db = buildPlannerDatabase(getAndroidDatabaseBuilder(applicationContext))
        GlobalContext.stopKoin()
        val koin = initPlannerKoin(
            db = db,
            baseUrl = BuildConfig.API_BASE_URL,
            tokenStore = KeystoreTokenStore(applicationContext),
            google = AndroidGoogleSignIn(this, BuildConfig.GOOGLE_WEB_CLIENT_ID),
            prefs = SharedPreferenceStore(applicationContext),
            push = AndroidPush.tokenProvider
        )
        setContent {
            LivePlannerRootApp(koin = koin)
        }
    }
}
