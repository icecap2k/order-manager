package com.example.orders.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Currency;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class OrderTest {

    private static final Currency EUR = Currency.getInstance("EUR");

    private Order order;

    @BeforeEach
    void setUp() {
        order = Order.create(EUR);
    }

    private static OrderLine line(String sku, int qty, String price) {
        return new OrderLine(sku, qty, Money.of(price, "EUR"));
    }

    @Test
    void newOrderIsCreatedAndEmpty() {
        assertThat(order.id()).isNotNull();
        assertThat(order.currency()).isEqualTo(EUR);
        assertThat(order.status()).isEqualTo(OrderStatus.CREATED);
        assertThat(order.lines()).isEmpty();
        assertThat(order.total()).isEqualTo(Money.zero(EUR));
    }

    @Test
    void totalSumsAllLineSubtotals() {
        order.addLine(line("A", 2, "10.00"));
        order.addLine(line("B", 1, "0.99"));

        assertThat(order.total()).isEqualTo(Money.of("20.99", "EUR"));
    }

    @Test
    void cannotAddTheSameProductTwice() {
        order.addLine(line("A", 1, "1"));

        assertThatThrownBy(() -> order.addLine(line("A", 2, "1")))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("A");
    }

    @Test
    void cannotAddLineInDifferentCurrency() {
        var usdLine = new OrderLine("A", 1, Money.of("1", "USD"));

        assertThatThrownBy(() -> order.addLine(usdLine)).isInstanceOf(DomainException.class);
    }

    @Test
    void cannotExceedMaxLines() {
        for (int i = 0; i < Order.MAX_LINES; i++) {
            order.addLine(line("SKU-" + i, 1, "1"));
        }

        assertThatThrownBy(() -> order.addLine(line("EXTRA", 1, "1")))
                .isInstanceOf(DomainException.class);
    }

    @Test
    void removesLineByProductId() {
        order.addLine(line("A", 1, "1"));
        order.addLine(line("B", 1, "2"));

        order.removeLine("A");

        assertThat(order.lines()).extracting(OrderLine::productId).containsExactly("B");
    }

    @Test
    void removingUnknownLineFails() {
        assertThatThrownBy(() -> order.removeLine("nope")).isInstanceOf(DomainException.class);
    }

    @Test
    void linesViewIsImmutable() {
        order.addLine(line("A", 1, "1"));

        assertThatThrownBy(() -> order.lines().clear())
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void confirmRequiresAtLeastOneLine() {
        assertThatThrownBy(order::confirm).isInstanceOf(DomainException.class);
    }

    @Test
    void confirmShipFlow() {
        order.addLine(line("A", 1, "1"));

        order.confirm();
        assertThat(order.status()).isEqualTo(OrderStatus.CONFIRMED);

        order.ship();
        assertThat(order.status()).isEqualTo(OrderStatus.SHIPPED);
    }

    @Test
    void cannotShipUnconfirmedOrder() {
        order.addLine(line("A", 1, "1"));

        assertThatThrownBy(order::ship).isInstanceOf(DomainException.class);
    }

    @Test
    void cannotModifyAfterConfirm() {
        order.addLine(line("A", 1, "1"));
        order.confirm();

        assertThatThrownBy(() -> order.addLine(line("B", 1, "1"))).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> order.removeLine("A")).isInstanceOf(DomainException.class);
    }

    @Test
    void canCancelCreatedAndConfirmedButNotShipped() {
        order.cancel();
        assertThat(order.status()).isEqualTo(OrderStatus.CANCELLED);

        var confirmed = Order.create(EUR);
        confirmed.addLine(line("A", 1, "1"));
        confirmed.confirm();
        confirmed.cancel();
        assertThat(confirmed.status()).isEqualTo(OrderStatus.CANCELLED);

        var shipped = Order.create(EUR);
        shipped.addLine(line("A", 1, "1"));
        shipped.confirm();
        shipped.ship();
        assertThatThrownBy(shipped::cancel).isInstanceOf(DomainException.class);
    }
}
