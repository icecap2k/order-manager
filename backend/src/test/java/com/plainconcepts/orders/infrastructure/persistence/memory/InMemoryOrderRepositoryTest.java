package com.plainconcepts.orders.infrastructure.persistence.memory;

import static org.assertj.core.api.Assertions.assertThat;

import com.plainconcepts.orders.domain.order.Order;
import java.util.Currency;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class InMemoryOrderRepositoryTest {

    private static final Currency EUR = Currency.getInstance("EUR");

    private final InMemoryOrderRepository repository = new InMemoryOrderRepository();

    @Test
    void savedOrderCanBeFoundById() {
        Order order = Order.create(EUR);

        repository.save(order);

        assertThat(repository.findById(order.id())).containsSame(order);
    }

    @Test
    void unknownIdIsEmpty() {
        assertThat(repository.findById(UUID.randomUUID())).isEmpty();
    }

    @Test
    void savingTwiceReplacesInsteadOfDuplicating() {
        Order order = Order.create(EUR);

        repository.save(order);
        repository.save(order);

        assertThat(repository.findAll()).containsExactly(order);
    }

    @Test
    void findAllReturnsEverySavedOrder() {
        Order a = Order.create(EUR);
        Order b = Order.create(EUR);
        repository.save(a);
        repository.save(b);

        assertThat(repository.findAll()).containsExactlyInAnyOrder(a, b);
    }
}
