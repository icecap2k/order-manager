package com.plainconcepts.orders.infrastructure.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;

public record AddLineRequest(
        @NotBlank String productId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @Positive int quantity,
        @NotNull @PositiveOrZero BigDecimal unitPrice,
        @NotBlank @Pattern(regexp = "[A-Z]{3}", message = "must be a 3-letter ISO currency code") String currency) {}
