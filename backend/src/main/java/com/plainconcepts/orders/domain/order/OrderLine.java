package com.plainconcepts.orders.domain.order;

import com.plainconcepts.orders.domain.shared.Money;
import java.util.Objects;

public record OrderLine(String productId, int quantity, Money unitPrice) {

    public OrderLine {
        Objects.requireNonNull(productId, "productId");
        Objects.requireNonNull(unitPrice, "unitPrice");
        if (productId.isBlank()) {
            throw new IllegalArgumentException("productId must not be blank");
        }
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be positive: " + quantity);
        }
    }

    public Money subtotal() {
        return unitPrice.multiply(quantity);
    }
}
