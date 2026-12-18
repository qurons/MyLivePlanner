package uz.mylive.planner.core.database

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** AUD-005: one account's rows never reach the next account on the same device. */
class AccountIsolationTest {
    private val db = createInMemoryPlannerDatabase()
    private var owner: String? = null

    @AfterTest
    fun close() = db.close()

    private suspend fun seed(prefix: String) {
        db.goalDao().upsert(GoalEntity(id = "$prefix-goal", title = "$prefix goal", updatedAt = 1))
        db.taskDao().upsert(TaskEntity(id = "$prefix-task", title = "$prefix task", updatedAt = 1))
        db.habitDao().upsert(HabitEntity(id = "$prefix-habit", title = "$prefix habit", updatedAt = 1))
        db.financeDao().upsertAccount(AccountEntity(id = "$prefix-acc", name = "$prefix wallet", updatedAt = 1))
        db.financeDao().upsertTransaction(
            TransactionEntity(id = "$prefix-tx", accountId = "$prefix-acc", type = "EXPENSE", amountMinor = 1_000L, occurredAt = 1, updatedAt = 1)
        )
        db.weeklyReviewDao().upsert(WeeklyReviewEntity(weekStart = "$prefix-week", id = "$prefix-review", lesson = "$prefix", updatedAt = 1))
        db.outboxDao().enqueue(
            OutboxEntity(changeId = "$prefix-change", entity = "task", entityId = "$prefix-task", op = "UPSERT", payloadJson = "{}", createdAt = 1)
        )
        db.syncStateDao().save(SyncStateEntity(serverSeq = 42))
    }

    private suspend fun visibleIds(): Set<String> =
        db.goalDao().observeAll().first().map { it.id }.toSet() +
            db.taskDao().observeAll().first().map { it.id } +
            db.habitDao().observeAll().first().map { it.id } +
            db.financeDao().observeAccounts().first().map { it.id } +
            db.financeDao().observeTransactions().first().map { it.id } +
            db.outboxDao().pending().map { it.changeId } +
            listOfNotNull(db.weeklyReviewDao().getByWeek("a-week")?.id, db.weeklyReviewDao().getByWeek("b-week")?.id)

    private suspend fun claimFor(user: String, wipe: suspend () -> Unit = { db.wipeUserData() }) =
        claimLocalData(owner, user, freshSignIn = true, wipe = wipe, recordOwner = { owner = it })

    @Test
    fun signingInAsBRemovesEverythingOfA() = runTest {
        assertTrue(claimFor("user-a"))
        seed("a")

        assertTrue(claimFor("user-b"))

        assertEquals(emptySet(), visibleIds())
        assertNull(db.syncStateDao().get(), "A's sync cursor must not be reused for B")
        assertEquals("user-b", owner)
    }

    @Test
    fun aComingBackAfterBSeesNoneOfBsRows() = runTest {
        assertTrue(claimFor("user-a"))
        seed("a")
        assertTrue(claimFor("user-b"))
        seed("b")

        assertTrue(claimFor("user-a"))

        assertEquals(emptySet(), visibleIds())
        assertEquals("user-a", owner)
    }

    @Test
    fun theSameAccountKeepsItsUnsentChanges() = runTest {
        assertTrue(claimFor("user-a"))
        seed("a")

        assertTrue(claimFor("user-a"))

        assertEquals(setOf("a-goal", "a-task", "a-habit", "a-acc", "a-tx", "a-change", "a-review"), visibleIds())
    }

    @Test
    fun aWipeThatFailsHalfwayRollsBackAndBlocksTheSwitch() = runTest {
        assertTrue(claimFor("user-a"))
        seed("a")

        val ready = claimFor("user-b", wipe = { db.wipeUserData(beforeCommit = { error("crash mid-wipe") }) })

        assertFalse(ready)
        assertEquals("user-a", owner, "B must not be recorded as owner of A's data")
        // All or nothing: no half-deleted mix of A's rows is left behind.
        assertEquals(setOf("a-goal", "a-task", "a-habit", "a-acc", "a-tx", "a-change", "a-review"), visibleIds())
        assertEquals(42, db.syncStateDao().get()?.serverSeq)

        // The next attempt wipes everything and lets B in.
        assertTrue(claimFor("user-b"))
        assertEquals(emptySet(), visibleIds())
        assertEquals("user-b", owner)
    }

    @Test
    fun wipeUserDataIsAllOrNothing() = runTest {
        seed("a")
        assertFailsWith<IllegalStateException> { db.wipeUserData(beforeCommit = { error("boom") }) }
        assertEquals(7, visibleIds().size)
        db.wipeUserData()
        assertEquals(0, visibleIds().size)
    }
}
