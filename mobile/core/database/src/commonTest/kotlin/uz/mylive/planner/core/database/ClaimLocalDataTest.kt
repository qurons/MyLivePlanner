package uz.mylive.planner.core.database

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ClaimLocalDataTest {
    private var owner: String? = null
    private var wipes = 0

    private suspend fun claim(current: String, freshSignIn: Boolean = true, wipe: suspend () -> Unit = { wipes++ }) =
        claimLocalData(owner, current, freshSignIn, wipe, recordOwner = { owner = it })

    @Test
    fun switchingAccountsWipesThenRecordsTheNewOwner() = runTest {
        owner = "user-a"
        assertTrue(claim("user-b"))
        assertEquals(1, wipes)
        assertEquals("user-b", owner)
    }

    @Test
    fun theSameOwnerKeepsItsDataWithoutAWipe() = runTest {
        owner = "user-a"
        assertTrue(claim("user-a"))
        assertEquals(0, wipes)
        assertEquals("user-a", owner)
    }

    @Test
    fun aFailedWipeKeepsTheOldOwnerAndReportsNotReady() = runTest {
        owner = "user-a"
        assertFalse(claim("user-b", wipe = { error("disk full") }))
        assertEquals("user-a", owner)
    }

    @Test
    fun aFailedWipeOfUnknownOwnerRecordsNobody() = runTest {
        assertFalse(claim("user-b", freshSignIn = true, wipe = { error("disk full") }))
        assertNull(owner)
    }

    @Test
    fun aRetryAfterAFailedWipeWipesAgain() = runTest {
        owner = "user-a"
        assertFalse(claim("user-b", wipe = { error("locked") }))
        assertTrue(claim("user-b"))
        assertEquals(1, wipes)
        assertEquals("user-b", owner)
    }

    @Test
    fun cancellationIsNotSwallowed() = runTest {
        owner = "user-a"
        assertFailsWith<CancellationException> { claim("user-b", wipe = { throw CancellationException("left") }) }
        assertEquals("user-a", owner)
    }
}
