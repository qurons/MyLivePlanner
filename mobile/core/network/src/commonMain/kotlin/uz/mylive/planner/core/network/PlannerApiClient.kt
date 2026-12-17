package uz.mylive.planner.core.network

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.Serializable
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
    val serverSeq: Long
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

@Serializable
data class AiParseRequestDto(val text: String)

@Serializable
data class AiSuggestionDto(val id: String, val type: String, val status: String, val payload: JsonObject)

class PlannerApiClient(
    private val baseUrl: String = "http://10.0.2.2:8080/api/v1",
    engine: HttpClientEngine? = null
) {
    private val jsonConfig = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val client: HttpClient = if (engine != null) {
        HttpClient(engine) {
            install(ContentNegotiation) { json(jsonConfig) }
        }
    } else {
        HttpClient {
            install(ContentNegotiation) { json(jsonConfig) }
        }
    }

    var accessToken: String? = null

    suspend fun requestOtp(phone: String) {
        client.post("$baseUrl/auth/otp/request") {
            contentType(ContentType.Application.Json)
            setBody(mapOf("phone" to phone))
        }
    }

    suspend fun verifyOtp(phone: String, code: String): AuthTokensDto {
        return client.post("$baseUrl/auth/otp/verify") {
            contentType(ContentType.Application.Json)
            setBody(mapOf("phone" to phone, "code" to code, "platform" to "ANDROID"))
        }.body()
    }

    suspend fun guestLogin(): AuthTokensDto {
        return client.post("$baseUrl/auth/guest") {
            contentType(ContentType.Application.Json)
            setBody(mapOf("platform" to "ANDROID", "deviceName" to "KMP Client"))
        }.body()
    }

    suspend fun pushSync(request: SyncPushRequestDto): SyncPushResponseDto {
        return client.post("$baseUrl/sync/push") {
            applyAuth()
            contentType(ContentType.Application.Json)
            setBody(request)
        }.body()
    }

    suspend fun pullSync(cursor: Long, limit: Int = 100): SyncPullResponseDto {
        return client.get("$baseUrl/sync/pull?cursor=$cursor&limit=$limit") {
            applyAuth()
        }.body()
    }

    suspend fun aiChat(message: String, conversationId: String? = null): AiChatResponseDto {
        return client.post("$baseUrl/ai/chat") {
            applyAuth()
            contentType(ContentType.Application.Json)
            setBody(AiChatRequestDto(conversationId, message))
        }.body()
    }

    suspend fun aiParse(text: String): AiSuggestionDto {
        return client.post("$baseUrl/ai/parse") {
            applyAuth()
            contentType(ContentType.Application.Json)
            setBody(AiParseRequestDto(text))
        }.body()
    }

    private fun io.ktor.client.request.HttpRequestBuilder.applyAuth() {
        accessToken?.let { header(HttpHeaders.Authorization, "Bearer $it") }
    }
}
