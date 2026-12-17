package uz.mylive.planner.shared.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MoneyTest {

    @Test
    void acceptsAnyIso4217Currency() {
        assertThat(Money.of(BigDecimal.TEN, "gbp").currency()).isEqualTo("GBP");
        assertThat(Money.of(BigDecimal.TEN, "BRL").currency()).isEqualTo("BRL");
        assertThat(Money.isSupported("INR")).isTrue();
    }

    @Test
    void rejectsUnknownCodes() {
        assertThatThrownBy(() -> Money.of(BigDecimal.ONE, "XYZ")).isInstanceOf(IllegalArgumentException.class);
        assertThat(Money.isSupported(null)).isFalse();
    }
}
