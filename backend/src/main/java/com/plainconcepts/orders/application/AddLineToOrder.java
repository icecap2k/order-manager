package com.plainconcepts.orders.application;

import com.plainconcepts.orders.application.port.OrderRepository;
import com.plainconcepts.orders.domain.order.Order;
import com.plainconcepts.orders.domain.order.OrderLine;
import java.util.UUID;

public class AddLineToOrder {

    private final OrderRepository repository;

    public AddLineToOrder(OrderRepository repository) {
        this.repository = repository;
    }

    public Order execute(UUID orderId, OrderLine line) {
        Order order = repository.findById(orderId).orElseThrow(() -> new OrderNotFoundException(orderId));
        order.addLine(line);
        repository.save(order);
        return order;
    }
}
