package uz.mylive.planner.core.network

data class StoredTokens(val accessToken: String, val refreshToken: String)

/** Where the session lives between app launches. Android uses the Keystore-backed implementation. */
interface TokenStore {
    fun load(): StoredTokens?
    fun save(tokens: StoredTokens)
    fun clear()
}

/** For tests and platforms without secure storage yet: the session ends with the process. */
class InMemoryTokenStore : TokenStore {
    private var tokens: StoredTokens? = null
    override fun load() = tokens
    override fun save(tokens: StoredTokens) { this.tokens = tokens }
    override fun clear() { tokens = null }
}

/** The server rejected the request (status >= 400). */
class ApiException(val status: Int, message: String) : Exception(message)

/** The refresh token is gone or was rejected: the user must sign in again. */
class SessionExpiredException : Exception("Session expired, sign in again")
