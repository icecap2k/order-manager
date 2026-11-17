package com.plainconcepts.orders.infrastructure.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.UUID;

public record OrderResponse(
        UUID id,
        String currency,
        @Schema(allowableValues = {"CREATED", "CONFIRMED", "SHIPPED", "CANCELLED"}) String status,
        List<LineResponse> lines,
        MoneyResponse total) {}
