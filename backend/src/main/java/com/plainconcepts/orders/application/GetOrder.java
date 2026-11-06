package com.plainconcepts.orders.application;

import com.plainconcepts.orders.application.port.OrderRepository;
import com.plainconcepts.orders.domain.order.Order;
import java.util.UUID;

public class GetOrder {

    private final OrderRepository repository;

    public GetOrder(OrderRepository repository) {
        this.repository = repository;
    }

    public Order execute(UUID orderId) {
        return repository.findById(orderId).orElseThrow(() -> new OrderNotFoundException(orderId));
    }
}
