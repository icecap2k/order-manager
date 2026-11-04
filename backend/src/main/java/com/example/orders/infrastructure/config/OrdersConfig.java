package com.example.orders.infrastructure.config;

import com.example.orders.application.AddLineToOrder;
import com.example.orders.application.CancelOrder;
import com.example.orders.application.ConfirmOrder;
import com.example.orders.application.CreateOrder;
import com.example.orders.application.GetOrder;
import com.example.orders.application.ListOrders;
import com.example.orders.application.port.OrderRepository;
import com.example.orders.infrastructure.InMemoryOrderRepository;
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
