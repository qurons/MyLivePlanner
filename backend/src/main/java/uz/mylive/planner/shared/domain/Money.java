package uz.mylive.planner.shared.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import java.util.Set;

/**
 * Immutable monetary value object with NUMERIC(19,2) precision and ISO 4217 currency validation.
 */
public record Money(BigDecimal amount, String currency) {

    /** Every ISO 4217 currency known to the JDK. */
    public static final Set<String> SUPPORTED_CURRENCIES = java.util.Currency.getAvailableCurrencies().stream()
            .map(java.util.Currency::getCurrencyCode)
            .collect(java.util.stream.Collectors.toUnmodifiableSet());

    public static boolean isSupported(String currency) {
        return currency != null && SUPPORTED_CURRENCIES.contains(currency.trim().toUpperCase());
    }

    public Money {
        Objects.requireNonNull(amount, "amount must not be null");
        Objects.requireNonNull(currency, "currency must not be null");
        String normalized = currency.trim().toUpperCase();
        if (!SUPPORTED_CURRENCIES.contains(normalized)) {
            throw new IllegalArgumentException("Unsupported currency: " + currency);
        }
        amount = amount.setScale(2, RoundingMode.HALF_UP);
        currency = normalized;
    }

    public static Money of(BigDecimal amount, String currency) {
        return new Money(amount, currency);
    }

    public static Money uzs(long amount) {
        return new Money(BigDecimal.valueOf(amount), "UZS");
    }

    public Money add(Money other) {
        requireSameCurrency(other);
        return new Money(this.amount.add(other.amount), this.currency);
    }

    public Money subtract(Money other) {
        requireSameCurrency(other);
        return new Money(this.amount.subtract(other.amount), this.currency);
    }

    public Money convertTo(String targetCurrency, BigDecimal fxRate) {
        Objects.requireNonNull(fxRate, "fxRate must not be null");
        return new Money(this.amount.multiply(fxRate), targetCurrency);
    }

    private void requireSameCurrency(Money other) {
        if (!this.currency.equals(other.currency)) {
            throw new IllegalArgumentException("Currency mismatch: " + this.currency + " vs " + other.currency);
        }
    }
}
