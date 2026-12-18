package uz.mylive.planner.feature.today

import uz.mylive.planner.core.designsystem.i18n.EnStrings
import uz.mylive.planner.core.sync.SyncDiagnostics
import uz.mylive.planner.core.sync.SyncFailureKind
import uz.mylive.planner.core.sync.SyncRecoveryState
import uz.mylive.planner.core.sync.SyncRejection
import uz.mylive.planner.core.sync.SyncStatus
import kotlin.test.Test
import kotlin.test.assertEquals

class SyncBadgeMappingTest {
    private fun diag(
        status: SyncStatus = SyncStatus.SYNCED,
        pending: Int = 0,
        failure: SyncFailureKind? = null,
        rejections: List<SyncRejection> = emptyList()
    ) = SyncDiagnostics(status, pending, null, null, failure, if (failure != null) 1 else 0, rejections)

    @Test
    fun everyRecoveryStateHasBadgeToneTextAndSentence() {
        val s = EnStrings
        val cases = listOf(
            diag() to Triple(SyncRecoveryState.UP_TO_DATE, SyncBadgeTone.OK, s.synced),
            diag(status = SyncStatus.PENDING, pending = 2) to Triple(SyncRecoveryState.WAITING_TO_SEND, SyncBadgeTone.BUSY, s.syncPending(2)),
            diag(status = SyncStatus.SYNCING) to Triple(SyncRecoveryState.SYNCING, SyncBadgeTone.BUSY, s.syncing),
            diag(status = SyncStatus.ERROR, failure = SyncFailureKind.NETWORK) to Triple(SyncRecoveryState.OFFLINE_WILL_RETRY, SyncBadgeTone.BUSY, s.offline),
            diag(status = SyncStatus.ERROR, failure = SyncFailureKind.AUTH) to Triple(SyncRecoveryState.SIGN_IN_REQUIRED, SyncBadgeTone.ATTENTION, s.syncBadgeSignIn),
            diag(status = SyncStatus.ERROR, failure = SyncFailureKind.SERVER) to Triple(SyncRecoveryState.SERVER_PROBLEM, SyncBadgeTone.ATTENTION, s.syncBadgeAttention),
            diag(rejections = listOf(SyncRejection("task", "t1", "INVALID_FIELD"))) to Triple(SyncRecoveryState.CHANGES_REJECTED, SyncBadgeTone.ATTENTION, s.syncBadgeAttention),
        )
        for ((d, expected) in cases) {
            val (state, tone, text) = expected
            assertEquals(state, d.recoveryState)
            assertEquals(tone, syncBadgeTone(d.recoveryState), "tone for $state")
            assertEquals(text, syncBadgeText(d, s), "badge text for $state")
        }
    }

    @Test
    fun sentenceUsesCountsFromDiagnostics() {
        val s = EnStrings
        assertEquals(s.syncStateWaiting(3), syncStateSentence(diag(status = SyncStatus.PENDING, pending = 3), s))
        val rejected = diag(rejections = listOf(SyncRejection("task", "a", "NOT_OWNED"), SyncRejection("habit", "b", "DOMAIN_RULE")))
        assertEquals(s.syncStateRejected(2), syncStateSentence(rejected, s))
        assertEquals(s.syncStateSignIn, syncStateSentence(diag(status = SyncStatus.ERROR, failure = SyncFailureKind.AUTH), s))
    }
}
