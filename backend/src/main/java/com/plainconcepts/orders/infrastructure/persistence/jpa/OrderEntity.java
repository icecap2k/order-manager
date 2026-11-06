package com.plainconcepts.orders.infrastructure.persistence.jpa;

import com.plainconcepts.orders.domain.order.OrderStatus;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Persistence model of the Order aggregate. The domain class stays free of JPA annotations. */
@Entity
@Table(name = "orders")
public class OrderEntity {

    @Id
    private UUID id;

    @Column(nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus status;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false)
    @OrderColumn(name = "position")
    private List<OrderLineEntity> lines = new ArrayList<>();

    protected OrderEntity() {} // required by JPA

    OrderEntity(UUID id, String currency) {
        this.id = id;
        this.currency = currency;
    }

    UUID getId() {
        return id;
    }

    String getCurrency() {
        return currency;
    }

    OrderStatus getStatus() {
        return status;
    }

    void setStatus(OrderStatus status) {
        this.status = status;
    }

    List<OrderLineEntity> getLines() {
        return lines;
    }
}
