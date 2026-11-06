package com.plainconcepts.orders.infrastructure.web.dto;

import com.plainconcepts.orders.application.port.RiskAssessor.Assessment;
import java.util.List;

public record RiskResponse(int score, String level, List<String> reasons) {

    public static RiskResponse from(Assessment assessment) {
        return new RiskResponse(assessment.score(), assessment.level().name(), assessment.reasons());
    }
}
