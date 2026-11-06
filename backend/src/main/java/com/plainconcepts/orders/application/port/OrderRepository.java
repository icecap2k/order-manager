package com.plainconcepts.orders.application.port;

import com.plainconcepts.orders.domain.order.Order;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Output port: the application layer declares what it needs; infrastructure provides it. */
public interface OrderRepository {

    void save(Order order);

    Optional<Order> findById(UUID id);

    List<Order> findAll();
}
