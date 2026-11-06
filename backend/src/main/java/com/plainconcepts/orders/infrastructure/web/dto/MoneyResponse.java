package com.plainconcepts.orders.infrastructure.web.dto;

import java.math.BigDecimal;

public record MoneyResponse(BigDecimal amount, String currency) {}
