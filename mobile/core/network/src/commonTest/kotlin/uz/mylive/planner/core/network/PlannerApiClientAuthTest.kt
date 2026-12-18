package uz.mylive.planner.core.network

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlannerApiClientAuthTest {

    private val json = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
    private fun tokens(a: String, r: String) =
        """{"accessToken":"$a","refreshToken":"$r","expiresInSeconds":900,"userId":"u1","isNewUser":false,"plan":"FREE"}"""

    @Test
    fun googleLoginStoresTheSession() = runTest {
        var sentBody = ""
        val engine = MockEngine { req ->
            sentBody = req.body.toByteArray().decodeToString()
            respond(tokens("acc1", "ref1"), HttpStatusCode.OK, json)
        }
        val store = InMemoryTokenStore()
        val api = PlannerApiClient("http://x/api/v1", engine, store)
        api.googleLogin("google-id-token")
        assertTrue(sentBody.contains("\"idToken\":\"google-id-token\""))
        assertEquals(StoredTokens("acc1", "ref1"), store.load())
        assertTrue(api.isSignedIn)
    }

    @Test
    fun everyRequestCarriesTheAppLanguageAndProfilePatchSendsOnlySetFields() = runTest {
        val langs = mutableListOf<String?>()
        var patchBody = ""
        val engine = MockEngine { req ->
            langs += req.headers[HttpHeaders.AcceptLanguage]
            if (req.url.encodedPath.endsWith("/me")) patchBody = req.body.toByteArray().decodeToString()
            respond("{}", HttpStatusCode.OK, json)
        }
        val store = InMemoryTokenStore().apply { save(StoredTokens("acc1", "ref1")) }
        val api = PlannerApiClient("http://x/api/v1", engine, store)
        api.languageTag = "ru"
        api.updateProfile(ProfilePatchDto(locale = "ru"))
        assertEquals(listOf<String?>("ru"), langs)
        assertEquals("""{"locale":"ru"}""", patchBody)
    }

    @Test
    fun userIdIsTheAccessTokenSubject() {
        // header.payload.signature; payload = {"sub":"01a2-user","plan":"FREE"} in base64url without padding
        val jwt = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIwMWEyLXVzZXIiLCJwbGFuIjoiRlJFRSJ9.sig"
        val store = InMemoryTokenStore()
        val api = PlannerApiClient("http://x/api/v1", MockEngine { respond("") }, store)
        assertNull(api.userId)
        store.save(StoredTokens(jwt, "r"))
        assertEquals("01a2-user", api.userId)
        store.save(StoredTokens("not-a-jwt", "r"))
        assertNull(api.userId)
    }

    @Test
    fun pushTokenIsRegisteredAsThisPlatformsDevice() = runTest {
        var path = ""
        var body = ""
        val engine = MockEngine { req ->
            path = req.url.encodedPath
            body = req.body.toByteArray().decodeToString()
            respond("""{"deviceId":"d1"}""", HttpStatusCode.Created, json)
        }
        val store = InMemoryTokenStore().apply { save(StoredTokens("acc1", "ref1")) }
        PlannerApiClient("http://x/api/v1", engine, store).registerPushToken("fcm-abc", "1.0.0")
        assertEquals("/api/v1/devices", path)
        assertTrue(body.contains("\"fcmToken\":\"fcm-abc\"") && body.contains("\"platform\":\"WEB\""), body)
    }

    @Test
    fun expiredAccessTokenIsRefreshedOnceAndTheRequestRetried() = runTest {
        val seen = mutableListOf<String>()
        val engine = MockEngine { req ->
            val path = req.url.encodedPath
            val auth = req.headers[HttpHeaders.Authorization]
            seen += "$path $auth"
            when {
                path.endsWith("/auth/refresh") -> respond(tokens("acc2", "ref2"), HttpStatusCode.OK, json)
                auth == "Bearer acc1" -> respond("", HttpStatusCode.Unauthorized)
                else -> respond("""{"changes":[],"nextCursor":7}""", HttpStatusCode.OK, json)
            }
        }
        val store = InMemoryTokenStore().apply { save(StoredTokens("acc1", "ref1")) }
        val res = PlannerApiClient("http://x/api/v1", engine, store).pullSync(0)
        assertEquals(7, res.nextCursor)
        assertEquals(StoredTokens("acc2", "ref2"), store.load())
        assertEquals(listOf("/api/v1/sync/pull Bearer acc1", "/api/v1/auth/refresh null", "/api/v1/sync/pull Bearer acc2"), seen)
    }

    @Test
    fun rejectedRefreshEndsTheSession() = runTest {
        val engine = MockEngine { req ->
            if (req.url.encodedPath.endsWith("/auth/refresh")) respond("", HttpStatusCode.Unauthorized)
            else respond("", HttpStatusCode.Unauthorized)
        }
        val store = InMemoryTokenStore().apply { save(StoredTokens("acc1", "ref1")) }
        val api = PlannerApiClient("http://x/api/v1", engine, store)
        assertFailsWith<SessionExpiredException> { api.pullSync(0) }
        assertNull(store.load())
        assertFalse(api.isSignedIn)
    }

    @Test
    fun serverErrorsAreReportedNotParsedAsData() = runTest {
        val engine = MockEngine { respond("""{"code":"AI_LIMIT_REACHED"}""", HttpStatusCode.TooManyRequests, json) }
        val store = InMemoryTokenStore().apply { save(StoredTokens("a", "r")) }
        val ex = assertFailsWith<ApiException> { PlannerApiClient("http://x/api/v1", engine, store).aiChat("hi") }
        assertEquals(429, ex.status)
    }

    @Test
    fun aiUsageReadsServerQuotas() = runTest {
        val engine = MockEngine {
            respond(
                """{"plan":"FREE","chatUsedToday":3,"chatLimitDaily":20,"freeLaunch":true,"paymentsEnabled":false,
                   "quotas":[{"quota":"CHAT","used":3,"limit":20,"window":"DAY","resetAt":"2026-12-19T00:00+05:00"}]}""",
                HttpStatusCode.OK, json
            )
        }
        val store = InMemoryTokenStore().apply { save(StoredTokens("a", "r")) }
        val usage = PlannerApiClient("http://x/api/v1", engine, store).aiUsage()
        assertFalse(usage.paymentsEnabled)
        assertEquals(20, usage.quota("CHAT")?.limit)
        assertEquals(3L, usage.quota("CHAT")?.used)
    }
}
