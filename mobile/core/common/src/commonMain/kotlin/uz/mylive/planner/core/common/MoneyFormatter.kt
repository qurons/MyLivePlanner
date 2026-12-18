package uz.mylive.planner.core.common

/**
 * Formats exact amounts (minor units, see [MinorUnits]) in local Uzbek style, e.g.
 * "1 250 000 soʻm", "$120" or "$120.50". Cents are shown only when they are not zero; soʻm
 * amounts are rounded to whole soʻm, since tiyin are not in use.
 */
object MoneyFormatter {

    fun formatMinor(minor: Long, currency: String = "UZS"): String {
        val code = currency.uppercase()
        val negative = minor < 0
        val abs = if (negative) -minor else minor
        var units = abs / MinorUnits.PER_UNIT
        var cents = abs % MinorUnits.PER_UNIT
        if (code == "UZS") {
            if (cents >= MinorUnits.PER_UNIT / 2) units += 1
            cents = 0
        }
        val sign = if (negative && (units > 0 || cents > 0)) "-" else ""
        val digits = units.toString()
        val grouped = buildString {
            for (i in digits.indices) {
                if (i > 0 && (digits.length - i) % 3 == 0) append(' ')
                append(digits[i])
            }
            if (cents > 0) append('.').append(cents.toString().padStart(MinorUnits.SCALE, '0'))
        }
        return when (code) {
            "UZS" -> "$sign$grouped soʻm"
            "USD" -> "$sign\$$grouped"
            "EUR" -> "$sign€$grouped"
            "RUB" -> "$sign$grouped ₽"
            else -> "$sign$grouped $code"
        }
    }

    /** Several currencies side by side, never added together: "1 200 000 soʻm · $150". */
    fun formatTotals(totals: Map<String, Long>, emptyText: String = "—"): String =
        if (totals.isEmpty()) emptyText
        else totals.entries.joinToString(" · ") { (code, minor) -> formatMinor(minor, code) }
}
