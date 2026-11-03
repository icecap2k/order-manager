package com.example.orders.application;

import com.example.orders.application.port.OrderRepository;
import com.example.orders.domain.Order;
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
