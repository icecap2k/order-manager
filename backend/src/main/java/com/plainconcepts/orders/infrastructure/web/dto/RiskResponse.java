package com.plainconcepts.orders.infrastructure.web.dto;

import com.plainconcepts.orders.application.port.RiskAssessor.Assessment;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record RiskResponse(
        int score, @Schema(allowableValues = {"LOW", "MEDIUM", "HIGH"}) String level, List<String> reasons) {

    public static RiskResponse from(Assessment assessment) {
        return new RiskResponse(assessment.score(), assessment.level().name(), assessment.reasons());
    }
}
