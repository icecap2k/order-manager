package com.plainconcepts.orders.application.port;

import com.plainconcepts.orders.domain.order.Order;
import java.util.List;

/** Output port: asks an external service how risky an order is. */
public interface RiskAssessor {

    enum Level {
        LOW,
        MEDIUM,
        HIGH
    }

    record Assessment(int score, Level level, List<String> reasons) {}

    /** @throws RiskServiceUnavailableException if the external service cannot answer */
    Assessment assess(Order order);
}
