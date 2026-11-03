package com.example.orders.application;

import com.example.orders.application.port.OrderRepository;
import com.example.orders.domain.Order;
import java.util.Currency;

public class CreateOrder {

    private final OrderRepository repository;

    public CreateOrder(OrderRepository repository) {
        this.repository = repository;
    }

    public Order execute(Currency currency) {
        Order order = Order.create(currency);
        repository.save(order);
        return order;
    }
}
