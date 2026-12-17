package uz.mylive.planner.core.common

import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/**
 * Pure Kotlin RFC 9562 UUID v7 generator for offline-first local entity creation.
 */
object UuidV7 {

    @OptIn(ExperimentalTime::class)
    fun generate(epochMillis: Long = Clock.System.now().toEpochMilliseconds()): String {
        val rand = Random.nextBytes(10)
        val msb = ((epochMillis and 0xFFFFFFFFFFFFL) shl 16) or
            0x7000L or
            (((rand[0].toLong() and 0x0FL) shl 8) or (rand[1].toLong() and 0xFFL))

        var lsb = 0L
        for (i in 2 until 10) {
            lsb = (lsb shl 8) or (rand[i].toLong() and 0xFFL)
        }
        lsb = (lsb and 0x3FFFFFFFFFFFFFFFL) or Long.MIN_VALUE

        return formatUuid(msb, lsb)
    }

    private fun formatUuid(msb: Long, lsb: Long): String {
        return buildString(36) {
            appendHex(msb ushr 32, 8)
            append('-')
            appendHex((msb ushr 16) and 0xFFFFL, 4)
            append('-')
            appendHex(msb and 0xFFFFL, 4)
            append('-')
            appendHex((lsb ushr 48) and 0xFFFFL, 4)
            append('-')
            appendHex(lsb and 0xFFFFFFFFFFFFL, 12)
        }
    }

    private fun StringBuilder.appendHex(value: Long, digits: Int) {
        val hex = value.toString(16)
        repeat((digits - hex.length).coerceAtLeast(0)) { append('0') }
        append(hex)
    }
}
