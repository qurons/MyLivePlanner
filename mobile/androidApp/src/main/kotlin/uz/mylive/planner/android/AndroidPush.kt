package uz.mylive.planner.android

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.suspendCancellableCoroutine
import uz.mylive.planner.core.network.PushTokenProvider
import kotlin.coroutines.resume

/** Firebase push, started from BuildConfig. Without google-services.json at build time it stays off. */
object AndroidPush {
    const val CHANNEL_ID = "planner_alerts"

    val isConfigured: Boolean get() = BuildConfig.FCM_APP_ID.isNotBlank()

    fun init(context: Context) {
        if (!isConfigured || FirebaseApp.getApps(context).isNotEmpty()) return
        FirebaseApp.initializeApp(
            context,
            FirebaseOptions.Builder()
                .setProjectId(BuildConfig.FCM_PROJECT_ID)
                .setApplicationId(BuildConfig.FCM_APP_ID)
                .setApiKey(BuildConfig.FCM_API_KEY)
                .setGcmSenderId(BuildConfig.FCM_SENDER_ID)
                .build()
        )
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Planner", NotificationManager.IMPORTANCE_DEFAULT)
        )
    }

    val tokenProvider = PushTokenProvider {
        if (!isConfigured) return@PushTokenProvider null
        suspendCancellableCoroutine { cont ->
            FirebaseMessaging.getInstance().token
                .addOnSuccessListener { cont.resume(it) }
                .addOnFailureListener { cont.resume(null) }
        }
    }
}
