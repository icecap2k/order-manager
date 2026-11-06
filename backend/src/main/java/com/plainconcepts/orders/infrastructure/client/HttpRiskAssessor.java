package com.plainconcepts.orders.infrastructure.client;

import com.plainconcepts.orders.application.port.RiskAssessor;
import com.plainconcepts.orders.application.port.RiskServiceUnavailableException;
import com.plainconcepts.orders.domain.order.Order;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Output adapter: implements the port by calling the Python FastAPI service over HTTP. */
public class HttpRiskAssessor implements RiskAssessor {

    record LineBody(String productId, int quantity, BigDecimal unitPrice) {}

    record RequestBody(String currency, List<LineBody> lines) {}

    record ResponseBody(int score, Level level, List<String> reasons) {}

    private final RestClient client;

    public HttpRiskAssessor(RestClient client) {
        this.client = client;
    }

    @Override
    public Assessment assess(Order order) {
        var lines = order.lines().stream()
                .map(l -> new LineBody(l.productId(), l.quantity(), l.unitPrice().amount()))
                .toList();
        var body = new RequestBody(order.currency().getCurrencyCode(), lines);
        try {
            var response = client.post().uri("/risk/assess").body(body).retrieve().body(ResponseBody.class);
            return new Assessment(response.score(), response.level(), response.reasons());
        } catch (RestClientException | NullPointerException ex) {
            throw new RiskServiceUnavailableException("risk service failed: " + ex.getMessage(), ex);
        }
    }
}
