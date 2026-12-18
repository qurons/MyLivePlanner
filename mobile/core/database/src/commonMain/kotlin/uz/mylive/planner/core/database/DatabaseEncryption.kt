package uz.mylive.planner.core.database

import kotlin.random.Random

/** The first 16 bytes of every unencrypted SQLite file. An encrypted file starts with random salt. */
internal val SQLITE_HEADER: ByteArray = "SQLite format 3\u0000".encodeToByteArray()

internal enum class DatabaseFileKind { MISSING, PLAINTEXT, ENCRYPTED }

/** [header] is the start of the database file, or null when there is no file yet. */
internal fun classifyDatabaseFile(header: ByteArray?): DatabaseFileKind = when {
    header == null || header.isEmpty() -> DatabaseFileKind.MISSING
    header.size >= SQLITE_HEADER.size && header.copyOf(SQLITE_HEADER.size).contentEquals(SQLITE_HEADER) ->
        DatabaseFileKind.PLAINTEXT
    else -> DatabaseFileKind.ENCRYPTED
}

/**
 * A fresh 256-bit SQLCipher key in raw-key form (`x'<64 hex digits>'`). A raw key is used as the
 * encryption key directly; a random key gains nothing from SQLCipher's slow passphrase derivation.
 */
internal fun newDatabaseKey(random: Random): ByteArray {
    val hex = random.nextBytes(32).joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }
    return "x'$hex'".encodeToByteArray()
}
