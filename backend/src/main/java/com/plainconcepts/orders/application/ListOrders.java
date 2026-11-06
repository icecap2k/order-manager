package com.plainconcepts.orders.application;

import com.plainconcepts.orders.application.port.OrderRepository;
import com.plainconcepts.orders.domain.order.Order;
import java.util.List;

public class ListOrders {

    private final OrderRepository repository;

    public ListOrders(OrderRepository repository) {
        this.repository = repository;
    }

    public List<Order> execute() {
        return repository.findAll();
    }
}
