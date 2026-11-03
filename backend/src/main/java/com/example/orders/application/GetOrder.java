package com.example.orders.application;

import com.example.orders.application.port.OrderRepository;
import com.example.orders.domain.Order;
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
