package com.plainconcepts.orders.domain.order;

public enum OrderStatus {
    CREATED,
    CONFIRMED,
    SHIPPED,
    CANCELLED;

    /** Switch expression: the compiler forces us to cover every enum constant. */
    public boolean canTransitionTo(OrderStatus target) {
        return switch (this) {
            case CREATED -> target == CONFIRMED || target == CANCELLED;
            case CONFIRMED -> target == SHIPPED || target == CANCELLED;
            case SHIPPED, CANCELLED -> false;
        };
    }

    public boolean isEditable() {
        return this == CREATED;
    }
}
