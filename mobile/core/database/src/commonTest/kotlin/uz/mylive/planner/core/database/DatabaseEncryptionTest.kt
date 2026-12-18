package uz.mylive.planner.core.database

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class DatabaseEncryptionTest {
    @Test
    fun aPlainSqliteHeaderIsPlaintext() {
        assertEquals(DatabaseFileKind.PLAINTEXT, classifyDatabaseFile(SQLITE_HEADER + ByteArray(84)))
    }

    @Test
    fun randomBytesAreEncrypted() {
        assertEquals(DatabaseFileKind.ENCRYPTED, classifyDatabaseFile(Random(1).nextBytes(16)))
        assertEquals(DatabaseFileKind.ENCRYPTED, classifyDatabaseFile(SQLITE_HEADER.copyOf(5)))
    }

    @Test
    fun noFileOrAnEmptyFileIsMissing() {
        assertEquals(DatabaseFileKind.MISSING, classifyDatabaseFile(null))
        assertEquals(DatabaseFileKind.MISSING, classifyDatabaseFile(ByteArray(0)))
    }

    @Test
    fun keysAre256BitRawKeysAndDifferEachTime() {
        val key = newDatabaseKey(Random(7)).decodeToString()
        assertTrue(Regex("x'[0-9a-f]{64}'").matches(key), key)
        assertNotEquals(key, newDatabaseKey(Random(8)).decodeToString())
    }
}
