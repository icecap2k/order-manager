package com.example.orders.infrastructure.web;

import com.example.orders.domain.Money;
import com.example.orders.domain.Order;
import com.example.orders.domain.OrderLine;
import com.example.orders.infrastructure.web.dto.AddLineRequest;
import com.example.orders.infrastructure.web.dto.LineResponse;
import com.example.orders.infrastructure.web.dto.MoneyResponse;
import com.example.orders.infrastructure.web.dto.OrderResponse;
import java.util.Currency;

/** Translates between the HTTP DTOs and the domain, so neither knows about the other. */
final class OrderMapper {

    private OrderMapper() {}

    static OrderResponse toResponse(Order order) {
        return new OrderResponse(
                order.id(),
                order.currency().getCurrencyCode(),
                order.status().name(),
                order.lines().stream().map(OrderMapper::toResponse).toList(),
                toResponse(order.total()));
    }

    static OrderLine toDomain(AddLineRequest request) {
        Money unitPrice = new Money(request.unitPrice(), Currency.getInstance(request.currency()));
        return new OrderLine(request.productId(), request.quantity(), unitPrice);
    }

    private static LineResponse toResponse(OrderLine line) {
        return new LineResponse(
                line.productId(), line.quantity(), toResponse(line.unitPrice()), toResponse(line.subtotal()));
    }

    private static MoneyResponse toResponse(Money money) {
        return new MoneyResponse(money.amount(), money.currency().getCurrencyCode());
    }
}
