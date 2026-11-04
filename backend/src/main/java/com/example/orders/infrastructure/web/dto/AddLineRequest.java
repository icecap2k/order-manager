package com.example.orders.infrastructure.web.dto;

import java.math.BigDecimal;

public record AddLineRequest(String productId, int quantity, BigDecimal unitPrice, String currency) {}
