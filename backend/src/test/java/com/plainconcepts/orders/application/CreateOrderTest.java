package com.plainconcepts.orders.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

import com.plainconcepts.orders.application.port.OrderRepository;
import com.plainconcepts.orders.domain.order.Order;
import com.plainconcepts.orders.domain.order.OrderStatus;
import java.util.Currency;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CreateOrderTest {

    private static final Currency EUR = Currency.getInstance("EUR");

    @Mock
    OrderRepository repository;

    @Captor
    ArgumentCaptor<Order> saved;

    @Test
    void createsAnEmptyOrderAndPersistsIt() {
        var useCase = new CreateOrder(repository);

        Order result = useCase.execute(EUR);

        verify(repository).save(saved.capture());
        assertThat(saved.getValue()).isSameAs(result);
        assertThat(result.status()).isEqualTo(OrderStatus.CREATED);
        assertThat(result.lines()).isEmpty();
    }
}
