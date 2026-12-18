package uz.mylive.planner.feature.finance

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import uz.mylive.planner.core.common.MinorUnits
import uz.mylive.planner.core.common.sumMinorByCurrency
import uz.mylive.planner.core.database.AccountEntity
import uz.mylive.planner.core.database.TransactionEntity

/** A half-open time range `[startMs, endMs)` in epoch milliseconds. */
data class TimeRange(val startMs: Long, val endMs: Long) {
    operator fun contains(ms: Long) = ms >= startMs && ms < endMs
}

/** The calendar month that holds [day], in the user's own time zone. */
fun monthRange(day: LocalDate, tz: TimeZone): TimeRange {
    val start = LocalDate(day.year, day.month, 1)
    val next = start.plus(1, DateTimeUnit.MONTH)
    return TimeRange(start.atStartOfDayIn(tz).toEpochMilliseconds(), next.atStartOfDayIn(tz).toEpochMilliseconds())
}

/** The calendar day [day], in the user's own time zone (a DST day can be 23 or 25 hours). */
fun dayRange(day: LocalDate, tz: TimeZone): TimeRange =
    TimeRange(day.atStartOfDayIn(tz).toEpochMilliseconds(), day.plus(1, DateTimeUnit.DAY).atStartOfDayIn(tz).toEpochMilliseconds())

/** Account balances per currency. Different currencies are kept apart, never added together. */
fun balanceTotals(accounts: List<AccountEntity>): Map<String, Long> =
    accounts.sumMinorByCurrency({ it.currency }, { it.balanceMinor })

/** Expenses that happened inside [range], per currency. Income and transfers are not expenses. */
fun expenseTotals(transactions: List<TransactionEntity>, range: TimeRange): Map<String, Long> =
    transactions.filter { it.type == "EXPENSE" && it.occurredAt in range }
        .sumMinorByCurrency({ it.currency }, { it.amountMinor })

/**
 * Reads quick entries such as "taksi 25 ming", "maosh 5 mln" or "kofe 12,5k" into an exact amount
 * (minor units) and a type. Returns null when there is no positive amount.
 */
fun parseUzbekFinanceText(input: String): Pair<Long, String>? {
    val lower = input.lowercase()
    val match = Regex("(\\d+(?:[.,]\\d+)?)\\s*(ming|mln|k)?").find(lower) ?: return null
    val base = MinorUnits.parse(match.groupValues[1]) ?: return null
    val multiplier = when (match.groupValues[2]) {
        "ming", "k" -> 1_000L
        "mln" -> 1_000_000L
        else -> 1L
    }
    if (base <= 0L || base > Long.MAX_VALUE / multiplier) return null
    val type = if (lower.contains("maosh") || lower.contains("daromad") || lower.contains("oylik")) "INCOME" else "EXPENSE"
    return base * multiplier to type
}
