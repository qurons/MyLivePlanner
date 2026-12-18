package uz.mylive.planner.core.network

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFTypeRefVar
import platform.Foundation.CFBridgingRelease
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSData
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Security.SecItemAdd
import platform.Security.SecItemCopyMatching
import platform.Security.SecItemDelete
import platform.Security.errSecSuccess
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrService
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecMatchLimit
import platform.Security.kSecMatchLimitOne
import platform.Security.kSecReturnData
import platform.Security.kSecValueData

/**
 * The session in the iOS Keychain, readable only on this device after its first unlock
 * (not synced to iCloud, not in backups restored elsewhere).
 */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
class KeychainTokenStore(
    private val service: String = "uz.mylive.planner.session",
    private val account: String = "tokens",
) : TokenStore {

    private fun baseQuery(): Map<Any?, Any?> = mapOf(
        kSecClass to kSecClassGenericPassword,
        kSecAttrService to service,
        kSecAttrAccount to account,
    )

    @Suppress("UNCHECKED_CAST")
    private fun cf(map: Map<Any?, Any?>): CFDictionaryRef? = CFBridgingRetain(map) as CFDictionaryRef?

    override fun load(): StoredTokens? = memScoped {
        val query = cf(baseQuery() + mapOf(kSecReturnData to true, kSecMatchLimit to kSecMatchLimitOne))
        val result = alloc<CFTypeRefVar>()
        val status = SecItemCopyMatching(query, result.ptr)
        CFBridgingRelease(query)
        if (status != errSecSuccess) return null
        val data = CFBridgingRelease(result.value) as? NSData ?: return null
        val text = NSString.create(data = data, encoding = NSUTF8StringEncoding)?.toString() ?: return null
        runCatching {
            val o = Json.parseToJsonElement(text).jsonObject
            StoredTokens(o["a"]!!.jsonPrimitive.content, o["r"]!!.jsonPrimitive.content)
        }.getOrNull()
    }

    override fun save(tokens: StoredTokens) {
        clear()
        val json = buildJsonObject { put("a", tokens.accessToken); put("r", tokens.refreshToken) }.toString()
        val bytes = json.encodeToByteArray()
        val data = bytes.usePinned { NSData.create(bytes = it.addressOf(0), length = bytes.size.toULong()) }
        val attrs = cf(baseQuery() + mapOf(
            kSecValueData to data,
            kSecAttrAccessible to kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly,
        ))
        SecItemAdd(attrs, null)
        CFBridgingRelease(attrs)
    }

    override fun clear() {
        val query = cf(baseQuery())
        SecItemDelete(query)
        CFBridgingRelease(query)
    }
}
