package com.plainconcepts.orders.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.plainconcepts.orders.application.port.OrderRepository;
import com.plainconcepts.orders.domain.order.Order;
import com.plainconcepts.orders.domain.order.OrderLine;
import com.plainconcepts.orders.domain.order.OrderStatus;
import com.plainconcepts.orders.domain.shared.DomainException;
import com.plainconcepts.orders.domain.shared.Money;
import java.util.Currency;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Use cases only orchestrate: load, call the domain, save. Business rules are tested in domain tests. */
@ExtendWith(MockitoExtension.class)
class OrderUseCasesTest {

    private static final Currency EUR = Currency.getInstance("EUR");

    @Mock
    OrderRepository repository;

    private Order existingOrder() {
        Order order = Order.create(EUR);
        when(repository.findById(order.id())).thenReturn(Optional.of(order));
        return order;
    }

    private static OrderLine line(String sku) {
        return new OrderLine(sku, 1, Money.of("10", "EUR"));
    }

    @Test
    void addLineLoadsOrderAddsLineAndSaves() {
        Order order = existingOrder();

        Order result = new AddLineToOrder(repository).execute(order.id(), line("A"));

        assertThat(result.lines()).extracting(OrderLine::productId).containsExactly("A");
        verify(repository).save(order);
    }

    @Test
    void addLineToUnknownOrderFailsWithoutSaving() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> new AddLineToOrder(repository).execute(id, line("A")))
                .isInstanceOf(OrderNotFoundException.class)
                .hasMessageContaining(id.toString());
        verify(repository, never()).save(any());
    }

    @Test
    void domainRuleViolationPropagatesAndNothingIsSaved() {
        Order order = existingOrder();

        assertThatThrownBy(() -> new ConfirmOrder(repository).execute(order.id()))
                .isInstanceOf(DomainException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void confirmChangesStatusAndSaves() {
        Order order = existingOrder();
        order.addLine(line("A"));

        Order result = new ConfirmOrder(repository).execute(order.id());

        assertThat(result.status()).isEqualTo(OrderStatus.CONFIRMED);
        verify(repository).save(order);
    }

    @Test
    void cancelChangesStatusAndSaves() {
        Order order = existingOrder();

        Order result = new CancelOrder(repository).execute(order.id());

        assertThat(result.status()).isEqualTo(OrderStatus.CANCELLED);
        verify(repository).save(order);
    }

    @Test
    void cancelUnknownOrderFails() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> new CancelOrder(repository).execute(id))
                .isInstanceOf(OrderNotFoundException.class);
    }

    @Test
    void getReturnsTheOrder() {
        Order order = existingOrder();

        assertThat(new GetOrder(repository).execute(order.id())).isSameAs(order);
    }

    @Test
    void getUnknownOrderFails() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> new GetOrder(repository).execute(id))
                .isInstanceOf(OrderNotFoundException.class);
    }

    @Test
    void listReturnsAllOrders() {
        List<Order> all = List.of(Order.create(EUR), Order.create(EUR));
        when(repository.findAll()).thenReturn(all);

        assertThat(new ListOrders(repository).execute()).isEqualTo(all);
    }
}
