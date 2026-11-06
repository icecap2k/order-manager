package com.plainconcepts.orders.infrastructure.config;

import com.plainconcepts.orders.application.AddLineToOrder;
import com.plainconcepts.orders.application.CancelOrder;
import com.plainconcepts.orders.application.ConfirmOrder;
import com.plainconcepts.orders.application.CreateOrder;
import com.plainconcepts.orders.application.GetOrder;
import com.plainconcepts.orders.application.ListOrders;
import com.plainconcepts.orders.application.port.OrderRepository;
import com.plainconcepts.orders.infrastructure.persistence.jpa.JpaOrderRepository;
import com.plainconcepts.orders.infrastructure.persistence.jpa.SpringDataOrderRepository;
import com.plainconcepts.orders.infrastructure.persistence.memory.InMemoryOrderRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Composition root: the only place that knows which adapter backs each port.
 * Use cases stay free of Spring annotations; we register them as beans here.
 */
@Configuration
public class OrdersConfig {

    @Bean
    @Profile("memory")
    OrderRepository inMemoryOrderRepository() {
        return new InMemoryOrderRepository();
    }

    @Bean
    @Profile("jpa")
    OrderRepository jpaOrderRepository(SpringDataOrderRepository jpa) {
        return new JpaOrderRepository(jpa);
    }

    @Bean
    CreateOrder createOrder(OrderRepository repository) {
        return new CreateOrder(repository);
    }

    @Bean
    AddLineToOrder addLineToOrder(OrderRepository repository) {
        return new AddLineToOrder(repository);
    }

    @Bean
    ConfirmOrder confirmOrder(OrderRepository repository) {
        return new ConfirmOrder(repository);
    }

    @Bean
    CancelOrder cancelOrder(OrderRepository repository) {
        return new CancelOrder(repository);
    }

    @Bean
    GetOrder getOrder(OrderRepository repository) {
        return new GetOrder(repository);
    }

    @Bean
    ListOrders listOrders(OrderRepository repository) {
        return new ListOrders(repository);
    }
}
