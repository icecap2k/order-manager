package com.plainconcepts.orders.domain.order;

import static com.plainconcepts.orders.domain.order.OrderStatus.*;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class OrderStatusTest {

    @ParameterizedTest
    @CsvSource({
        "CREATED,CONFIRMED,true",
        "CREATED,CANCELLED,true",
        "CREATED,SHIPPED,false",
        "CONFIRMED,SHIPPED,true",
        "CONFIRMED,CANCELLED,true",
        "CONFIRMED,CREATED,false",
        "SHIPPED,CANCELLED,false",
        "SHIPPED,CONFIRMED,false",
        "CANCELLED,CREATED,false",
        "CANCELLED,CONFIRMED,false"
    })
    void allowsOnlyValidTransitions(OrderStatus from, OrderStatus to, boolean allowed) {
        assertThat(from.canTransitionTo(to)).isEqualTo(allowed);
    }

    @ParameterizedTest
    @CsvSource({"CREATED,true", "CONFIRMED,false", "SHIPPED,false", "CANCELLED,false"})
    void onlyCreatedOrdersAreEditable(OrderStatus status, boolean editable) {
        assertThat(status.isEditable()).isEqualTo(editable);
    }
}
