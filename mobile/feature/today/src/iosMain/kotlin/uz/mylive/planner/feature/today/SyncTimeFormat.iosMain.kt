package uz.mylive.planner.feature.today

import platform.Foundation.NSCalendar
import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.dateWithTimeIntervalSince1970

internal actual fun formatLocalSyncTime(epochMs: Long, nowMs: Long): String {
    val at = NSDate.dateWithTimeIntervalSince1970(epochMs / 1000.0)
    val now = NSDate.dateWithTimeIntervalSince1970(nowMs / 1000.0)
    val sameDay = NSCalendar.currentCalendar.isDate(at, inSameDayAsDate = now)
    val formatter = NSDateFormatter()
    formatter.dateFormat = if (sameDay) "HH:mm" else "dd.MM.yyyy HH:mm"
    return formatter.stringFromDate(at)
}
