package uz.mylive.planner.core.sync

import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlin.math.min
import kotlin.random.Random

/** Whether the device has a usable network. Platforms without a monitor report always online. */
fun interface ConnectivityMonitor {
    fun online(): Flow<Boolean>

    companion object {
        val AlwaysOnline = ConnectivityMonitor { flowOf(true) }
    }
}

/**
 * Exponential backoff for failed syncs: [baseMs] after the first failure, doubling up to [maxMs],
 * spread by +-[jitter] so many phones do not retry in step after a server outage.
 */
class SyncBackoff(
    private val baseMs: Long = 5_000L,
    private val maxMs: Long = 15 * 60_000L,
    private val jitter: Double = 0.2,
    private val random: Random = Random.Default
) {
    fun delayMs(consecutiveFailures: Int): Long {
        if (consecutiveFailures <= 0) return 0L
        val exp = min(consecutiveFailures - 1, 20)
        val raw = min(maxMs, baseMs shl exp)
        val spread = 1.0 + jitter * (random.nextDouble() * 2 - 1)
        return (raw * spread).toLong().coerceIn(1L, maxMs)
    }
}

/**
 * Keeps the device in sync while the app runs (AUD-007): syncs at start, when the network comes
 * back, shortly after local changes are queued, and after failures with [backoff]. A sign-in failure
 * is not retried: only signing in again can fix it. Syncs never overlap ([SyncEngine.synchronize]
 * holds a process-wide lock).
 */
class SyncScheduler(
    private val engine: SyncEngine,
    private val connectivity: ConnectivityMonitor = ConnectivityMonitor.AlwaysOnline,
    private val backoff: SyncBackoff = SyncBackoff(),
    private val changeDebounceMs: Long = 2_000L
) {
    /** Runs until the caller's coroutine is cancelled. */
    @OptIn(FlowPreview::class)
    suspend fun run(): Unit = coroutineScope {
        val triggers = Channel<Unit>(Channel.CONFLATED)
        var online = true
        var retry: Job? = null

        launch {
            var previous: Boolean? = null
            connectivity.online().distinctUntilChanged().collect { now ->
                online = now
                if (now && previous == false) triggers.trySend(Unit) // reconnected
                if (!now) retry?.cancel()                            // nothing to retry against
                previous = now
            }
        }
        launch {
            engine.observePendingCount()
                .distinctUntilChanged()
                .filter { it > 0 }
                .debounce(changeDebounceMs)
                .collect { triggers.trySend(Unit) }
        }

        triggers.trySend(Unit)
        for (unit in triggers) {
            if (!online) continue
            retry?.cancel()
            val result = engine.synchronize()
            if (result.isFailure && engine.lastFailure != SyncFailureKind.AUTH) {
                val wait = backoff.delayMs(engine.consecutiveFailures)
                retry = launch {
                    delay(wait)
                    triggers.trySend(Unit)
                }
            }
        }
    }
}
