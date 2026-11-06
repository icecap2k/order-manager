package com.plainconcepts.orders.application;

import com.plainconcepts.orders.application.port.OrderRepository;
import com.plainconcepts.orders.application.port.RiskAssessor;
import com.plainconcepts.orders.application.port.RiskAssessor.Assessment;
import java.util.UUID;

public class AssessOrderRisk {

    private final OrderRepository repository;
    private final RiskAssessor assessor;

    public AssessOrderRisk(OrderRepository repository, RiskAssessor assessor) {
        this.repository = repository;
        this.assessor = assessor;
    }

    public Assessment execute(UUID orderId) {
        var order = repository.findById(orderId).orElseThrow(() -> new OrderNotFoundException(orderId));
        return assessor.assess(order);
    }
}
