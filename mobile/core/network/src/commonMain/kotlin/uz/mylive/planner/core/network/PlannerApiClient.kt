package uz.mylive.planner.core.network

import io.ktor.client.plugins.DefaultRequest
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.request
import io.ktor.client.request.url
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

@Serializable
data class AuthTokensDto(
    val accessToken: String,
    val refreshToken: String,
    val expiresInSeconds: Long,
    val userId: String,
    val isNewUser: Boolean,
    val plan: String
)

@Serializable
data class GoogleLoginRequestDto(val idToken: String, val platform: String, val deviceName: String)

@Serializable
data class GuestLoginRequestDto(val platform: String, val deviceName: String)

@Serializable
data class SyncItemDto(
    val changeId: String,
    val entity: String,
    val op: String,
    val clientUpdatedAt: String,
    val data: JsonObject
)

@Serializable
data class SyncPushRequestDto(
    val deviceId: String,
    val changes: List<SyncItemDto>
)

@Serializable
data class SyncPushResponseDto(
    val accepted: List<String>,
    val serverSeq: Long,
    val rejected: List<SyncRejectionDto> = emptyList()
)

/** A pushed change the server refused for good (ADR-0001); retrying it cannot succeed. */
@Serializable
data class SyncRejectionDto(
    val changeId: String? = null,
    val reason: String
)

@Serializable
data class SyncChangeDto(
    val serverSeq: Long,
    val entity: String,
    val entityId: String,
    val op: String,
    val payload: JsonObject
)

@Serializable
data class SyncPullResponseDto(
    val changes: List<SyncChangeDto>,
    val nextCursor: Long
)

@Serializable
data class AiChatRequestDto(val conversationId: String? = null, val message: String)

@Serializable
data class AiChatResponseDto(val conversationId: String, val messageId: String, val reply: String)

/** One AI quota from the server: limit -1 means unlimited, resetAt is ISO-8601 with offset. */
@Serializable
data class AiQuotaDto(val quota: String, val used: Long, val limit: Int, val window: String, val resetAt: String)

/** The caller's AI quotas. The app shows these numbers and never hardcodes its own limits. */
@Serializable
data class AiUsageDto(
    val plan: String = "FREE",
    val freeLaunch: Boolean = true,
    val paymentsEnabled: Boolean = false,
    val quotas: List<AiQuotaDto> = emptyList()
) {
    fun quota(name: String): AiQuotaDto? = quotas.firstOrNull { it.quota == name }
}

@Serializable
data class AiParseRequestDto(val text: String)

@Serializable
data class RegisterDeviceRequestDto(val platform: String, val deviceName: String, val fcmToken: String, val appVersion: String? = null)

/** Partial profile update: null fields are left unchanged on the server. */
@Serializable
data class ProfilePatchDto(val locale: String? = null, val aiFinanceConsent: Boolean? = null)

@Serializable
data class AiSuggestionDto(val id: String, val type: String, val status: String, val payload: JsonObject)

class PlannerApiClient(
    private val baseUrl: String,
    engine: HttpClientEngine? = null,
    private val tokenStore: TokenStore = InMemoryTokenStore()
) {
    private val refreshMutex = Mutex()

    private val jsonConfig = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    /** Sent as Accept-Language on every request, so server messages come in the app's language. */
    var languageTag: String = "uz-Latn"

    private val client: HttpClient = if (engine != null) {
        HttpClient(engine) {
            install(ContentNegotiation) { json(jsonConfig) }
            install(DefaultRequest) { header(HttpHeaders.AcceptLanguage, languageTag) }
        }
    } else {
        HttpClient {
            install(ContentNegotiation) { json(jsonConfig) }
            install(DefaultRequest) { header(HttpHeaders.AcceptLanguage, languageTag) }
        }
    }

    val isSignedIn: Boolean get() = tokenStore.load() != null

    /** The signed-in account's id (the access token's subject), read locally; null when signed out. */
    val userId: String?
        get() = tokenStore.load()?.accessToken?.let(::jwtSubject)

    fun signOut() = tokenStore.clear()

    suspend fun googleLogin(idToken: String): AuthTokensDto =
        signIn("auth/google", GoogleLoginRequestDto(idToken = idToken, platform = platform(), deviceName = "Planner app"))

    suspend fun guestLogin(): AuthTokensDto =
        signIn("auth/guest", GuestLoginRequestDto(platform = platform(), deviceName = "Planner app"))

    suspend fun requestOtp(phone: String) {
        client.post("$baseUrl/auth/otp/request") {
            contentType(ContentType.Application.Json)
            setBody(mapOf("phone" to phone))
        }.ensureSuccess()
    }

    suspend fun verifyOtp(phone: String, code: String): AuthTokensDto =
        signIn("auth/otp/verify", mapOf("phone" to phone, "code" to code, "platform" to platform()))

    suspend fun pushSync(request: SyncPushRequestDto): SyncPushResponseDto =
        authed {
            method = HttpMethod.Post
            url("$baseUrl/sync/push")
            contentType(ContentType.Application.Json)
            setBody(request)
        }.body()

    suspend fun pullSync(cursor: Long, limit: Int = 100): SyncPullResponseDto =
        authed {
            method = HttpMethod.Get
            url("$baseUrl/sync/pull?cursor=$cursor&limit=$limit")
        }.body()

    suspend fun aiChat(message: String, conversationId: String? = null): AiChatResponseDto =
        authed {
            method = HttpMethod.Post
            url("$baseUrl/ai/chat")
            contentType(ContentType.Application.Json)
            setBody(AiChatRequestDto(conversationId, message))
        }.body()

    suspend fun aiUsage(): AiUsageDto =
        authed {
            method = HttpMethod.Get
            url("$baseUrl/ai/usage")
        }.body()

    suspend fun updateProfile(patch: ProfilePatchDto) {
        authed {
            method = HttpMethod.Patch
            url("$baseUrl/me")
            contentType(ContentType.Application.Json)
            setBody(patch)
        }
    }

    suspend fun registerPushToken(token: String, appVersion: String? = null) {
        authed {
            method = HttpMethod.Post
            url("$baseUrl/devices")
            contentType(ContentType.Application.Json)
            setBody(RegisterDeviceRequestDto(platform().uppercase(), "Planner app", token, appVersion))
        }
    }

    /** A new private calendar link; any earlier link stops working. */
    suspend fun createCalendarFeed(): CalendarFeedDto =
        authed {
            method = HttpMethod.Post
            url("$baseUrl/calendar-feed")
        }.body()

    suspend fun revokeCalendarFeed() {
        authed {
            method = HttpMethod.Delete
            url("$baseUrl/calendar-feed")
        }
    }

    suspend fun categories(): List<CategoryDto> = get("categories")
    suspend fun budgets(periodMonth: String): List<BudgetDto> = get("budgets/$periodMonth")
    suspend fun transactions(fromIso: String, toIso: String): List<RemoteTransactionDto> =
        get("transactions?from=$fromIso&to=$toIso")
    suspend fun savingsGoals(): List<SavingsGoalDto> = get("savings-goals")

    /** [period] is DAY, WEEK, MONTH or YEAR; [date] (ISO, e.g. "2026-12-18") picks which one. */
    suspend fun financeSummary(period: String, date: String): FinanceSummaryDto =
        get("finance/summary?period=$period&date=$date")
    suspend fun lifeAreas(): List<LifeAreaDto> = get("me/life-areas")
    suspend fun lifeWheel(): List<LifeWheelScoreDto> = get("me/life-wheel")
    suspend fun visions(): List<VisionDto> = get("visions")
    suspend fun odysseyPlans(): List<OdysseyPlanDto> = get("odyssey-plans")

    private suspend inline fun <reified T> get(path: String): T =
        authed {
            method = HttpMethod.Get
            url("$baseUrl/$path")
        }.body()

    suspend fun aiParse(text: String): AiSuggestionDto =
        authed {
            method = HttpMethod.Post
            url("$baseUrl/ai/parse")
            contentType(ContentType.Application.Json)
            setBody(AiParseRequestDto(text))
        }.body()

    private suspend inline fun <reified T : Any> signIn(path: String, body: T): AuthTokensDto {
        val tokens: AuthTokensDto = client.post("$baseUrl/$path") {
            contentType(ContentType.Application.Json)
            setBody(body)
        }.ensureSuccess().body()
        tokenStore.save(StoredTokens(tokens.accessToken, tokens.refreshToken))
        return tokens
    }

    /**
     * Sends with the stored access token. On 401 the refresh token is rotated once (shared by
     * concurrent callers) and the request is retried; if refreshing fails the session is cleared.
     */
    private suspend fun authed(block: HttpRequestBuilder.() -> Unit): HttpResponse {
        val sentWith = tokenStore.load() ?: throw SessionExpiredException()
        val first = client.request { block(); bearer(sentWith.accessToken) }
        if (first.status != HttpStatusCode.Unauthorized) return first.ensureSuccess()
        val fresh = refresh(sentWith)
        return client.request { block(); bearer(fresh.accessToken) }.ensureSuccess()
    }

    private suspend fun refresh(stale: StoredTokens): StoredTokens = refreshMutex.withLock {
        val current = tokenStore.load() ?: throw SessionExpiredException()
        if (current.accessToken != stale.accessToken) return current // another call already refreshed
        val res = client.post("$baseUrl/auth/refresh") {
            contentType(ContentType.Application.Json)
            setBody(mapOf("refreshToken" to current.refreshToken))
        }
        if (!res.status.isSuccess()) {
            tokenStore.clear()
            throw SessionExpiredException()
        }
        val tokens: AuthTokensDto = res.body()
        StoredTokens(tokens.accessToken, tokens.refreshToken).also { tokenStore.save(it) }
    }

    private fun HttpRequestBuilder.bearer(token: String) {
        header(HttpHeaders.Authorization, "Bearer $token")
    }

    private suspend fun HttpResponse.ensureSuccess(): HttpResponse {
        if (!status.isSuccess()) throw ApiException(status.value, runCatching { bodyAsText() }.getOrDefault(status.description))
        return this
    }
}

internal expect fun platform(): String

@OptIn(kotlin.io.encoding.ExperimentalEncodingApi::class)
internal fun jwtSubject(jwt: String): String? = runCatching {
    val payload = jwt.split('.')[1]
    val json = kotlin.io.encoding.Base64.UrlSafe
        .withPadding(kotlin.io.encoding.Base64.PaddingOption.ABSENT_OPTIONAL)
        .decode(payload).decodeToString()
    Json.parseToJsonElement(json).jsonObject["sub"]?.jsonPrimitive?.content
}.getOrNull()
