package com.example.orders.infrastructure.web.dto;

public record LineResponse(String productId, int quantity, MoneyResponse unitPrice, MoneyResponse subtotal) {}
