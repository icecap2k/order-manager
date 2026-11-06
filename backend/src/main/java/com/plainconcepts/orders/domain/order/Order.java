package com.plainconcepts.orders.domain.order;

import com.plainconcepts.orders.domain.shared.DomainException;
import com.plainconcepts.orders.domain.shared.Money;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Currency;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Aggregate root: all changes to lines and status go through here so invariants always hold. */
public class Order {

    public static final int MAX_LINES = 20;

    private final UUID id;
    private final Currency currency;
    private final List<OrderLine> lines = new ArrayList<>();
    private OrderStatus status = OrderStatus.CREATED;

    private Order(UUID id, Currency currency) {
        this.id = Objects.requireNonNull(id, "id");
        this.currency = Objects.requireNonNull(currency, "currency");
    }

    public static Order create(Currency currency) {
        return new Order(UUID.randomUUID(), currency);
    }

    /**
     * Rebuilds an order that already exists (e.g. loaded from storage). Lines go through addLine while the
     * order is still CREATED, so stored data is held to the same rules as new data; the status is set last.
     */
    public static Order restore(UUID id, Currency currency, List<OrderLine> lines, OrderStatus status) {
        Order order = new Order(id, currency);
        lines.forEach(order::addLine);
        order.status = Objects.requireNonNull(status, "status");
        return order;
    }

    public UUID id() {
        return id;
    }

    public Currency currency() {
        return currency;
    }

    public OrderStatus status() {
        return status;
    }

    public List<OrderLine> lines() {
        return Collections.unmodifiableList(lines);
    }

    public Money total() {
        return lines.stream().map(OrderLine::subtotal).reduce(Money.zero(currency), Money::add);
    }

    public void addLine(OrderLine line) {
        requireEditable();
        if (!line.unitPrice().currency().equals(currency)) {
            throw new DomainException("line currency must be " + currency);
        }
        if (lines.stream().anyMatch(l -> l.productId().equals(line.productId()))) {
            throw new DomainException("product already in order: " + line.productId());
        }
        if (lines.size() >= MAX_LINES) {
            throw new DomainException("order cannot have more than " + MAX_LINES + " lines");
        }
        lines.add(line);
    }

    public void removeLine(String productId) {
        requireEditable();
        boolean removed = lines.removeIf(l -> l.productId().equals(productId));
        if (!removed) {
            throw new DomainException("product not in order: " + productId);
        }
    }

    public void confirm() {
        if (lines.isEmpty()) {
            throw new DomainException("cannot confirm an empty order");
        }
        transitionTo(OrderStatus.CONFIRMED);
    }

    public void ship() {
        transitionTo(OrderStatus.SHIPPED);
    }

    public void cancel() {
        transitionTo(OrderStatus.CANCELLED);
    }

    private void transitionTo(OrderStatus target) {
        if (!status.canTransitionTo(target)) {
            throw new DomainException("cannot go from " + status + " to " + target);
        }
        status = target;
    }

    private void requireEditable() {
        if (!status.isEditable()) {
            throw new DomainException("order is not editable in status " + status);
        }
    }
}
