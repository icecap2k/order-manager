package com.example.orders.application;

import com.example.orders.application.port.OrderRepository;
import com.example.orders.domain.Order;
import com.example.orders.domain.OrderLine;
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
