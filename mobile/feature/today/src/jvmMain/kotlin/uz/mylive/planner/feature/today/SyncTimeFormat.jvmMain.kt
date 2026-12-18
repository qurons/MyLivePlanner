package uz.mylive.planner.feature.today

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal actual fun formatLocalSyncTime(epochMs: Long, nowMs: Long): String {
    val zone = ZoneId.systemDefault()
    val at = Instant.ofEpochMilli(epochMs).atZone(zone)
    val now = Instant.ofEpochMilli(nowMs).atZone(zone)
    val pattern = if (at.toLocalDate() == now.toLocalDate()) "HH:mm" else "dd.MM.yyyy HH:mm"
    return at.format(DateTimeFormatter.ofPattern(pattern))
}
