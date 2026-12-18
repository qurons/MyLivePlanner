package uz.mylive.planner.core.sync

import uz.mylive.planner.core.network.ApiException
import uz.mylive.planner.core.network.SessionExpiredException

/** Why the last sync attempt failed, coarse enough to tell the user what to do. */
enum class SyncFailureKind { NETWORK, AUTH, SERVER, UNKNOWN }

/** What the user should understand about sync right now (MLP-0709). */
enum class SyncRecoveryState {
    UP_TO_DATE,          // nothing pending, last sync ok
    WAITING_TO_SEND,     // pending > 0, no failure yet
    SYNCING,
    OFFLINE_WILL_RETRY,  // NETWORK failure (or UNKNOWN)
    SIGN_IN_REQUIRED,    // AUTH failure (401/403)
    SERVER_PROBLEM,      // SERVER failure (5xx)
    CHANGES_REJECTED     // last push had rejections and no newer failure
}

data class SyncDiagnostics(
    val status: SyncStatus,
    val pendingCount: Int,
    val lastSyncedAtMs: Long?,       // last successful sync (epoch ms)
    val lastAttemptAtMs: Long?,
    val lastFailure: SyncFailureKind?, // null after a successful sync
    val consecutiveFailures: Int,
    val rejections: List<SyncRejection>
) {
    /** Derived purely from the fields above. */
    val recoveryState: SyncRecoveryState
        get() = deriveRecoveryState(status, pendingCount, lastFailure, rejections)
}

/**
 * Precedence: SYNCING > SIGN_IN_REQUIRED > SERVER_PROBLEM > OFFLINE_WILL_RETRY (NETWORK/UNKNOWN)
 * > CHANGES_REJECTED > WAITING_TO_SEND > UP_TO_DATE.
 */
internal fun deriveRecoveryState(
    status: SyncStatus,
    pendingCount: Int,
    lastFailure: SyncFailureKind?,
    rejections: List<SyncRejection>
): SyncRecoveryState = when {
    status == SyncStatus.SYNCING -> SyncRecoveryState.SYNCING
    lastFailure == SyncFailureKind.AUTH -> SyncRecoveryState.SIGN_IN_REQUIRED
    lastFailure == SyncFailureKind.SERVER -> SyncRecoveryState.SERVER_PROBLEM
    lastFailure == SyncFailureKind.NETWORK || lastFailure == SyncFailureKind.UNKNOWN -> SyncRecoveryState.OFFLINE_WILL_RETRY
    rejections.isNotEmpty() -> SyncRecoveryState.CHANGES_REJECTED
    pendingCount > 0 -> SyncRecoveryState.WAITING_TO_SEND
    else -> SyncRecoveryState.UP_TO_DATE
}

/**
 * Maps a sync failure to a [SyncFailureKind]. Ktor is an implementation detail of core:network and is
 * not on this module's classpath, so transport errors are recognised by class name along the cause
 * chain (java.io.IOException and subclasses, Ktor timeouts, Darwin request errors, ...).
 */
internal fun classifySyncFailure(error: Throwable): SyncFailureKind {
    var current: Throwable? = error
    var depth = 0
    while (current != null && depth < 8) {
        when (current) {
            is SessionExpiredException -> return SyncFailureKind.AUTH
            is ApiException -> return when (current.status) {
                401, 403 -> SyncFailureKind.AUTH
                in 500..599 -> SyncFailureKind.SERVER
                else -> SyncFailureKind.UNKNOWN
            }
        }
        if (isTransportErrorName(current::class.simpleName)) return SyncFailureKind.NETWORK
        current = current.cause.takeIf { it !== current }
        depth++
    }
    return SyncFailureKind.UNKNOWN
}

private val TRANSPORT_ERROR_MARKERS = listOf(
    "IOException",            // java.io / kotlinx.io IOException and subclasses named *IOException
    "Timeout",                // HttpRequestTimeoutException, ConnectTimeoutException, SocketTimeoutException
    "ConnectException",
    "UnknownHost",
    "UnresolvedAddress",
    "SocketException",
    "NoRouteToHost",
    "EOFException",
    "SSLException",
    "SSLHandshakeException",
    "DarwinHttpRequestException",
    "ChannelClosed",
    "ClosedReceiveChannelException"
)

private fun isTransportErrorName(name: String?): Boolean =
    name != null && TRANSPORT_ERROR_MARKERS.any { name.contains(it) }
