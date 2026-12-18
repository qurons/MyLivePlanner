package uz.mylive.planner.core.network

/** The platform's push registration token, or null when push is not set up or not allowed. */
fun interface PushTokenProvider {
    suspend fun token(): String?
}
