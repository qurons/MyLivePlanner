package uz.mylive.planner.feature.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import uz.mylive.planner.core.designsystem.UfqColors
import uz.mylive.planner.core.designsystem.i18n.AppStrings
import uz.mylive.planner.core.designsystem.i18n.LocalStrings
import uz.mylive.planner.core.sync.SyncDiagnostics
import uz.mylive.planner.core.sync.SyncRecoveryState

/** Visual weight of the sync badge; kept separate from Compose colors so the mapping stays pure. */
enum class SyncBadgeTone { OK, BUSY, ATTENTION }

/** Pure mapping recoveryState -> badge tone. */
fun syncBadgeTone(state: SyncRecoveryState): SyncBadgeTone = when (state) {
    SyncRecoveryState.UP_TO_DATE -> SyncBadgeTone.OK
    SyncRecoveryState.WAITING_TO_SEND,
    SyncRecoveryState.SYNCING,
    SyncRecoveryState.OFFLINE_WILL_RETRY -> SyncBadgeTone.BUSY
    SyncRecoveryState.SIGN_IN_REQUIRED,
    SyncRecoveryState.SERVER_PROBLEM,
    SyncRecoveryState.CHANGES_REJECTED -> SyncBadgeTone.ATTENTION
}

/** Pure mapping diagnostics -> short badge text. */
fun syncBadgeText(diagnostics: SyncDiagnostics, strings: AppStrings): String =
    when (diagnostics.recoveryState) {
        SyncRecoveryState.UP_TO_DATE -> strings.synced
        SyncRecoveryState.WAITING_TO_SEND -> strings.syncPending(diagnostics.pendingCount)
        SyncRecoveryState.SYNCING -> strings.syncing
        SyncRecoveryState.OFFLINE_WILL_RETRY -> strings.offline
        SyncRecoveryState.SIGN_IN_REQUIRED -> strings.syncBadgeSignIn
        SyncRecoveryState.SERVER_PROBLEM,
        SyncRecoveryState.CHANGES_REJECTED -> strings.syncBadgeAttention
    }

/** Pure mapping diagnostics -> the one-sentence explanation shown in the dialog. */
fun syncStateSentence(diagnostics: SyncDiagnostics, strings: AppStrings): String =
    when (diagnostics.recoveryState) {
        SyncRecoveryState.UP_TO_DATE -> strings.syncStateUpToDate
        SyncRecoveryState.WAITING_TO_SEND -> strings.syncStateWaiting(diagnostics.pendingCount)
        SyncRecoveryState.SYNCING -> strings.syncStateSyncing
        SyncRecoveryState.OFFLINE_WILL_RETRY -> strings.syncStateOffline
        SyncRecoveryState.SIGN_IN_REQUIRED -> strings.syncStateSignIn
        SyncRecoveryState.SERVER_PROBLEM -> strings.syncStateServer
        SyncRecoveryState.CHANGES_REJECTED -> strings.syncStateRejected(diagnostics.rejections.size)
    }

fun syncBadgeColor(tone: SyncBadgeTone): Color = when (tone) {
    SyncBadgeTone.OK -> UfqColors.Teal
    SyncBadgeTone.BUSY -> UfqColors.Gold
    SyncBadgeTone.ATTENTION -> UfqColors.SunDark
}

/** Local HH:mm today, otherwise dd.MM.yyyy HH:mm, in the device time zone. */
internal expect fun formatLocalSyncTime(epochMs: Long, nowMs: Long): String

@Composable
fun SyncDiagnosticsDialog(
    diagnostics: SyncDiagnostics,
    onRetry: () -> Unit,
    onDismissRejections: () -> Unit,
    onClose: () -> Unit,
    onRetryChange: (String) -> Unit = {},
    onDiscardChange: (String) -> Unit = {}
) {
    val strings = LocalStrings.current
    val nowMs = kotlin.time.Clock.System.now().toEpochMilliseconds()
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(strings.syncDiagnosticsTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(syncStateSentence(diagnostics, strings), style = MaterialTheme.typography.bodyMedium)
                if (diagnostics.pendingCount > 0 && diagnostics.recoveryState != SyncRecoveryState.WAITING_TO_SEND) {
                    Text(strings.syncPending(diagnostics.pendingCount), style = MaterialTheme.typography.bodySmall, color = UfqColors.Ink2)
                }
                Text(
                    diagnostics.lastSyncedAtMs
                        ?.let { strings.syncLastSynced(formatLocalSyncTime(it, nowMs)) }
                        ?: strings.syncNeverSynced,
                    style = MaterialTheme.typography.bodySmall,
                    color = UfqColors.Ink2
                )
                if (diagnostics.consecutiveFailures > 0) {
                    Text(strings.syncFailedAttempts(diagnostics.consecutiveFailures), style = MaterialTheme.typography.bodySmall, color = UfqColors.Ink2)
                }
                diagnostics.rejections.forEach { rejection ->
                    Text(
                        strings.syncRejectedItem(strings.syncEntityLabel(rejection.entity), strings.syncReasonLabel(rejection.reason)),
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (rejection.changeId.isNotEmpty()) {
                        Row {
                            TextButton(onClick = { onRetryChange(rejection.changeId) }) { Text(strings.syncRetryChange) }
                            TextButton(onClick = { onDiscardChange(rejection.changeId) }) { Text(strings.syncDiscardChange) }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onRetry) { Text(strings.syncRetryNow) }
        },
        dismissButton = {
            Row {
                if (diagnostics.rejections.isNotEmpty()) {
                    TextButton(onClick = onDismissRejections) { Text(strings.syncDismiss) }
                }
                TextButton(onClick = onClose) { Text(strings.syncClose) }
            }
        }
    )
}
