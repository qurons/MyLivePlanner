package uz.mylive.planner.core.common

/**
 * Exact money arithmetic for the app (AUD-008).
 *
 * Amounts are kept as whole **minor units** (1/100 of the currency unit), the same scale the
 * server keeps (`NUMERIC(_, 2)`, `BigDecimal.setScale(2)`). Sums of minor units are exact, unlike
 * sums of `Double`s. Amounts in different currencies are never added together here: callers group
 * by currency, and conversion to the base currency is left to the server, which knows the rates.
 */
object MinorUnits {
    const val SCALE = 2
    const val PER_UNIT = 100L

    /**
     * Parses a decimal such as `"125000"`, `"125000.5"`, `"-0.07"` or `"1.25E+5"` into minor units,
     * rounding half away from zero past the second fraction digit. Returns null for anything else.
     */
    fun parse(text: String): Long? {
        var s = text.trim().replace(" ", "").replace(',', '.')
        if (s.isEmpty()) return null
        val negative = s.startsWith('-')
        if (s.startsWith('-') || s.startsWith('+')) s = s.substring(1)
        var exponent = 0
        val e = s.indexOfFirst { it == 'e' || it == 'E' }
        if (e >= 0) {
            exponent = s.substring(e + 1).removePrefix("+").toIntOrNull() ?: return null
            s = s.substring(0, e)
        }
        val dot = s.indexOf('.')
        val intPart = if (dot >= 0) s.substring(0, dot) else s
        val fracPart = if (dot >= 0) s.substring(dot + 1) else ""
        if (intPart.isEmpty() && fracPart.isEmpty()) return null
        if (!intPart.all { it.isDigit() } || !fracPart.all { it.isDigit() }) return null
        // Digits with the decimal point moved: value = digits * 10^(pointShift).
        var digits = (intPart + fracPart).trimStart('0').ifEmpty { "0" }
        var shift = exponent - fracPart.length + SCALE // to minor units
        if (shift >= 0) {
            if (digits.length + shift > 18) return null // beyond Long
            digits += "0".repeat(shift)
            shift = 0
        }
        val kept = if (-shift >= digits.length) "0" else digits.substring(0, digits.length + shift)
        val firstDropped = if (shift == 0) '0' else if (-shift > digits.length) '0' else digits[digits.length + shift]
        if (kept.length > 18) return null
        var value = kept.toLong()
        if (firstDropped >= '5') value += 1
        return if (negative) -value else value
    }

    /** Plain decimal with two fraction digits, as the server reads it: `12345` → `"123.45"`. */
    fun toDecimalString(minor: Long): String {
        val sign = if (minor < 0) "-" else ""
        val abs = if (minor < 0) -minor else minor
        val units = abs / PER_UNIT
        val cents = (abs % PER_UNIT).toString().padStart(SCALE, '0')
        return "$sign$units.$cents"
    }

    fun ofWhole(units: Long): Long = units * PER_UNIT
}

/** Totals per currency code, e.g. `{UZS=12500000, USD=15000}`, in minor units. */
fun <T> Iterable<T>.sumMinorByCurrency(currency: (T) -> String, minor: (T) -> Long): Map<String, Long> {
    val out = linkedMapOf<String, Long>()
    for (item in this) {
        val code = currency(item).uppercase()
        out[code] = (out[code] ?: 0L) + minor(item)
    }
    return out
}
