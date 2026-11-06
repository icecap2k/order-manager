package com.plainconcepts.orders.application;

import com.plainconcepts.orders.application.port.OrderRepository;
import com.plainconcepts.orders.domain.order.Order;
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
