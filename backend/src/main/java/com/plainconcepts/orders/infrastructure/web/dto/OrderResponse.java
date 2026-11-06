package com.plainconcepts.orders.infrastructure.web.dto;

import java.util.List;
import java.util.UUID;

public record OrderResponse(
        UUID id, String currency, String status, List<LineResponse> lines, MoneyResponse total) {}
