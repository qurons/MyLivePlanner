package uz.mylive.planner.core.database

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlin.random.asKotlinRandom

/**
 * Keeps the database key on disk only wrapped (AES-GCM) by a non-exportable Android Keystore key.
 * The wrapped key lives in `noBackupFilesDir`, so it is never part of a cloud or device backup.
 */
internal class DatabaseKeyStore(context: Context) {
    private val wrappedKeyFile = File(context.noBackupFilesDir, "planner_db.key")

    val hasStoredKey: Boolean get() = wrappedKeyFile.exists()

    /**
     * Returns the SQLCipher key. When a wrapped key exists but can no longer be unwrapped,
     * [onKeyLost] runs before a new key is made: whatever was encrypted with the old key is
     * unreadable and has to go.
     */
    fun loadOrCreate(onKeyLost: () -> Unit): ByteArray {
        if (wrappedKeyFile.exists()) {
            runCatching { return unwrap(wrappedKeyFile.readBytes()) }
            onKeyLost()
        }
        val key = newDatabaseKey(SecureRandom().asKotlinRandom())
        val tmp = File(wrappedKeyFile.path + ".tmp")
        tmp.writeBytes(wrap(key))
        check(tmp.renameTo(wrappedKeyFile)) { "Could not store the database key" }
        return key
    }

    private fun wrap(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, keystoreKey())
        return cipher.iv + cipher.doFinal(plain)
    }

    private fun unwrap(blob: ByteArray): ByteArray {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val key = (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
            ?: error("Keystore key is gone")
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, blob, 0, IV_SIZE))
        return cipher.doFinal(blob, IV_SIZE, blob.size - IV_SIZE)
    }

    private fun keystoreKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "live_planner_db_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_SIZE = 12
    }
}
