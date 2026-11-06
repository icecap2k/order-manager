package com.plainconcepts.orders.domain.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.plainconcepts.orders.domain.shared.Money;
import org.junit.jupiter.api.Test;

class OrderLineTest {

    @Test
    void subtotalIsUnitPriceTimesQuantity() {
        var line = new OrderLine("SKU-1", 3, Money.of("2.50", "EUR"));

        assertThat(line.subtotal()).isEqualTo(Money.of("7.50", "EUR"));
    }

    @Test
    void quantityMustBePositive() {
        assertThatThrownBy(() -> new OrderLine("SKU-1", 0, Money.of("1", "EUR")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new OrderLine("SKU-1", -2, Money.of("1", "EUR")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void productIdMustNotBeBlank() {
        assertThatThrownBy(() -> new OrderLine(" ", 1, Money.of("1", "EUR")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
