package uz.mylive.planner

import androidx.compose.ui.window.ComposeUIViewController
import org.koin.core.KoinApplication
import platform.Foundation.NSUserDefaults
import platform.UIKit.UIViewController
import uz.mylive.planner.core.common.PreferenceStore
import uz.mylive.planner.core.database.buildPlannerDatabase
import uz.mylive.planner.core.database.getIosDatabaseBuilder
import uz.mylive.planner.core.network.KeychainTokenStore

private class UserDefaultsPreferenceStore : PreferenceStore {
    private val defaults = NSUserDefaults.standardUserDefaults
    override fun get(key: String): String? = defaults.stringForKey("mlp.$key")
    override fun put(key: String, value: String) = defaults.setObject(value, forKey = "mlp.$key")
}

private var koinApp: KoinApplication? = null

/** Entry point for the iOS app (iosApp/). [baseUrl] comes from the app's Info.plist. */
fun MainViewController(baseUrl: String): UIViewController {
    val koin = koinApp ?: initPlannerKoin(
        db = buildPlannerDatabase(getIosDatabaseBuilder()),
        baseUrl = baseUrl,
        tokenStore = KeychainTokenStore(),
        prefs = UserDefaultsPreferenceStore(),
    ).also { koinApp = it }
    return ComposeUIViewController { LivePlannerRootApp(koin = koin) }
}
