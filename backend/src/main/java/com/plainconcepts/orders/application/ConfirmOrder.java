package com.plainconcepts.orders.application;

import com.plainconcepts.orders.application.port.OrderRepository;
import com.plainconcepts.orders.domain.order.Order;
import java.util.UUID;

public class ConfirmOrder {

    private final OrderRepository repository;

    public ConfirmOrder(OrderRepository repository) {
        this.repository = repository;
    }

    public Order execute(UUID orderId) {
        Order order = repository.findById(orderId).orElseThrow(() -> new OrderNotFoundException(orderId));
        order.confirm();
        repository.save(order);
        return order;
    }
}
