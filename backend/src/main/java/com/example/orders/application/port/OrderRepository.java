package com.example.orders.application.port;

import com.example.orders.domain.Order;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Output port: the application layer declares what it needs; infrastructure provides it. */
public interface OrderRepository {

    void save(Order order);

    Optional<Order> findById(UUID id);

    List<Order> findAll();
}
