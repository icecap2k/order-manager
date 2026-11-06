package com.plainconcepts.orders.domain.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.Currency;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MoneyTest {

    private static final Currency EUR = Currency.getInstance("EUR");
    private static final Currency USD = Currency.getInstance("USD");

    @Test
    void normalizesAmountToTwoDecimals() {
        assertThat(Money.of("10", "EUR").amount()).isEqualByComparingTo("10.00");
        assertThat(Money.of("10", "EUR").amount().scale()).isEqualTo(2);
    }

    @Test
    void roundsHalfUp() {
        assertThat(Money.of("1.005", "EUR").amount()).isEqualTo(new BigDecimal("1.01"));
    }

    @Test
    void rejectsNegativeAmounts() {
        assertThatThrownBy(() -> Money.of("-0.01", "EUR"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNulls() {
        assertThatThrownBy(() -> new Money(null, EUR)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new Money(BigDecimal.ONE, null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void zeroIsZero() {
        assertThat(Money.zero(EUR)).isEqualTo(Money.of("0", "EUR"));
    }

    @ParameterizedTest
    @CsvSource({"1.10,2.20,3.30", "0,0,0", "99.99,0.01,100.00"})
    void addsAmountsOfSameCurrency(String a, String b, String expected) {
        assertThat(Money.of(a, "EUR").add(Money.of(b, "EUR"))).isEqualTo(Money.of(expected, "EUR"));
    }

    @Test
    void cannotAddDifferentCurrencies() {
        assertThatThrownBy(() -> Money.of("1", "EUR").add(new Money(BigDecimal.ONE, USD)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("currency");
    }

    @ParameterizedTest
    @CsvSource({"2.50,4,10.00", "19.99,3,59.97", "5,0,0.00"})
    void multipliesByQuantity(String price, int qty, String expected) {
        assertThat(Money.of(price, "EUR").multiply(qty)).isEqualTo(Money.of(expected, "EUR"));
    }

    @Test
    void cannotMultiplyByNegativeQuantity() {
        assertThatThrownBy(() -> Money.of("1", "EUR").multiply(-1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void equalityIgnoresInputScale() {
        // records use equals(): BigDecimal("1.0") != BigDecimal("1.00") unless normalized
        assertThat(Money.of("1.0", "EUR")).isEqualTo(Money.of("1.00", "EUR"));
    }
}
