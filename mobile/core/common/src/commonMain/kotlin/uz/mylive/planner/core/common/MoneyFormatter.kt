package uz.mylive.planner.core.common

import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Formats amounts in local Uzbek style (e.g. "1 250 000 soʻm" or "$120").
 */
object MoneyFormatter {

    fun format(amount: Double, currency: String = "UZS"): String {
        val rounded = amount.roundToLong()
        val sign = if (rounded < 0) "-" else ""
        val digits = abs(rounded).toString()
        val grouped = buildString {
            for (i in digits.indices) {
                if (i > 0 && (digits.length - i) % 3 == 0) {
                    append(' ')
                }
                append(digits[i])
            }
        }
        return when (currency.uppercase()) {
            "UZS" -> "$sign$grouped soʻm"
            "USD" -> "$sign\$$grouped"
            "EUR" -> "$sign€$grouped"
            "RUB" -> "$sign$grouped ₽"
            else -> "$sign$grouped $currency"
        }
    }
}
