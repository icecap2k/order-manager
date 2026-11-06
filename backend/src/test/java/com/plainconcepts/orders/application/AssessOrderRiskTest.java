package com.plainconcepts.orders.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.plainconcepts.orders.application.port.OrderRepository;
import com.plainconcepts.orders.application.port.RiskAssessor;
import com.plainconcepts.orders.application.port.RiskAssessor.Assessment;
import com.plainconcepts.orders.domain.order.Order;
import java.util.Currency;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AssessOrderRiskTest {

    @Mock
    OrderRepository repository;

    @Mock
    RiskAssessor assessor;

    @Test
    void delegatesTheLoadedOrderToTheAssessor() {
        Order order = Order.create(Currency.getInstance("EUR"));
        Assessment expected = new Assessment(0, RiskAssessor.Level.LOW, List.of());
        when(repository.findById(order.id())).thenReturn(Optional.of(order));
        when(assessor.assess(order)).thenReturn(expected);

        assertThat(new AssessOrderRisk(repository, assessor).execute(order.id())).isSameAs(expected);
    }

    @Test
    void unknownOrderFailsWithoutCallingTheService() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> new AssessOrderRisk(repository, assessor).execute(id))
                .isInstanceOf(OrderNotFoundException.class);
        verifyNoInteractions(assessor);
    }
}
