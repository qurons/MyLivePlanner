package uz.mylive.planner.core.database

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LocalDataOwnerTest {
    @Test
    fun anotherAccountsDataIsWiped() {
        assertTrue(mustWipeLocalData("user-a", "user-b", freshSignIn = false))
        assertTrue(mustWipeLocalData("user-a", "user-b", freshSignIn = true))
    }

    @Test
    fun theOwnersDataIsKept() {
        assertFalse(mustWipeLocalData("user-a", "user-a", freshSignIn = true))
    }

    @Test
    fun unknownOwnerIsKeptForAnAlreadySignedInUserAndWipedAfterAFreshSignIn() {
        assertFalse(mustWipeLocalData(null, "user-a", freshSignIn = false))
        assertTrue(mustWipeLocalData(null, "user-a", freshSignIn = true))
    }
}
