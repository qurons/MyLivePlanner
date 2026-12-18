package uz.mylive.planner.feature.aicoach

import uz.mylive.planner.core.network.ApiException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AiQuotaTest {

    @Test
    fun limitErrorGivesTheServerResetTime() {
        val body = """{"code":"AI_LIMIT_REACHED","details":{"resetAt":"2027-01-01T00:00+05:00","quota":"GOAL_DECOMPOSE"}}"""
        assertEquals("2027-01-01T00:00+05:00", limitResetAt(ApiException(429, body)))
        assertEquals("2027-01-01 00:00", formatReset("2027-01-01T00:00+05:00"))
    }

    @Test
    fun otherErrorsAreNotLimitErrors() {
        assertNull(limitResetAt(ApiException(500, "boom")))
        assertNull(limitResetAt(IllegalStateException("offline")))
        assertEquals("", limitResetAt(ApiException(429, "rate limited")))
    }
}
