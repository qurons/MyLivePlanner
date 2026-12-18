package uz.mylive.planner.core.database

import android.content.Context
import android.util.Log
import androidx.room3.Room
import androidx.room3.RoomDatabase
import net.zetetic.database.sqlcipher.SQLiteDatabase
import net.zetetic.database.sqlcipher.driver.SQLCipherDriver
import java.io.File

internal const val DATABASE_NAME = "live_planner.db"
private const val TAG = "PlannerDatabase"

fun getAndroidDatabaseBuilder(context: Context): RoomDatabase.Builder<PlannerDatabase> {
    val dbFile = context.applicationContext.getDatabasePath(DATABASE_NAME)
    return Room.databaseBuilder<PlannerDatabase>(
        context = context.applicationContext,
        name = dbFile.absolutePath
    )
}

/**
 * Opens the planner database encrypted with SQLCipher (AUD-001).
 *
 * The 256-bit database key is random per install and kept on disk only wrapped by an Android
 * Keystore key (see [DatabaseKeyStore]); it is never logged or put in preferences. A database left
 * unencrypted by an older app version is encrypted in place first, so unsent changes are kept. If
 * the key cannot be recovered (for example, the files were restored onto another device), the
 * unreadable database is deleted and starts empty; the account's data comes back on the next sync.
 */
fun openEncryptedAndroidDatabase(context: Context): PlannerDatabase {
    System.loadLibrary("sqlcipher")
    val app = context.applicationContext
    val dbFile = app.getDatabasePath(DATABASE_NAME)
    val keys = DatabaseKeyStore(app)
    val hadKey = keys.hasStoredKey
    val key = keys.loadOrCreate(onKeyLost = { deleteDatabaseFiles(dbFile) })
    when (classifyDatabaseFile(if (dbFile.exists()) readHeader(dbFile) else null)) {
        DatabaseFileKind.MISSING -> Unit
        DatabaseFileKind.PLAINTEXT -> try {
            encryptPlaintextDatabase(dbFile, key)
        } catch (e: Exception) {
            // Keep the user's data and unsent changes, and try again on the next launch, rather
            // than crash on every start or delete what has not been synced yet.
            Log.w(TAG, "Could not encrypt the existing database yet", e)
            return buildPlannerDatabase(getAndroidDatabaseBuilder(app))
        }
        // Encrypted, but with a key this install no longer has: nothing can read it.
        DatabaseFileKind.ENCRYPTED -> if (!hadKey) deleteDatabaseFiles(dbFile)
    }
    return buildPlannerDatabase(getAndroidDatabaseBuilder(app), SQLCipherDriver(key, null, null))
}

private fun readHeader(file: File): ByteArray = file.inputStream().use { input ->
    val buffer = ByteArray(SQLITE_HEADER.size)
    val read = input.read(buffer)
    if (read <= 0) ByteArray(0) else buffer.copyOf(read)
}

/** Copies a plaintext database into an encrypted one with `sqlcipher_export`, then swaps the files. */
private fun encryptPlaintextDatabase(dbFile: File, key: ByteArray) {
    val encrypted = File(dbFile.path + ".encrypting")
    deleteDatabaseFiles(encrypted)
    val plain = SQLiteDatabase.openDatabase(
        // ATTACH opens the new file with the main connection's flags, so it needs CREATE too.
        dbFile.path, "", null, SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.CREATE_IF_NECESSARY, null, null
    )
    try {
        // Room keeps the schema version in user_version, which sqlcipher_export does not copy.
        val userVersion = plain.rawQuery("PRAGMA user_version").use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }
        plain.execSQL("ATTACH DATABASE ? AS encrypted KEY ?", arrayOf<Any>(encrypted.path, String(key, Charsets.US_ASCII)))
        plain.rawQuery("SELECT sqlcipher_export('encrypted')").use { it.moveToFirst() }
        plain.execSQL("PRAGMA encrypted.user_version = $userVersion")
        plain.execSQL("DETACH DATABASE encrypted")
    } catch (e: Exception) {
        plain.close()
        deleteDatabaseFiles(encrypted)
        throw e
    }
    plain.close()
    deleteDatabaseFiles(dbFile)
    check(encrypted.renameTo(dbFile)) { "Could not replace the plaintext database" }
}

internal fun deleteDatabaseFiles(dbFile: File) {
    listOf("", "-wal", "-shm", "-journal").forEach { File(dbFile.path + it).delete() }
}
