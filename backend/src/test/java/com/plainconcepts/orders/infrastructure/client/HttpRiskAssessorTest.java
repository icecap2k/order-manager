package com.plainconcepts.orders.infrastructure.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.plainconcepts.orders.application.port.RiskAssessor;
import com.plainconcepts.orders.application.port.RiskServiceUnavailableException;
import com.plainconcepts.orders.domain.order.Order;
import com.plainconcepts.orders.domain.order.OrderLine;
import com.plainconcepts.orders.domain.shared.Money;
import java.util.Currency;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** Adapter test: no Python process, the HTTP exchange is simulated and checked. */
class HttpRiskAssessorTest {

    MockRestServiceServer server;
    HttpRiskAssessor assessor;
    Order order;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://risk");
        server = MockRestServiceServer.bindTo(builder).build();
        assessor = new HttpRiskAssessor(builder.build());
        order = Order.create(Currency.getInstance("EUR"));
        order.addLine(new OrderLine("sku-1", 2, Money.of("600.00", "EUR")));
    }

    @Test
    void sendsTheOrderAsCamelCaseJsonAndParsesTheAnswer() {
        server.expect(requestTo("http://risk/risk/assess"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.currency").value("EUR"))
                .andExpect(jsonPath("$.lines[0].productId").value("sku-1"))
                .andExpect(jsonPath("$.lines[0].quantity").value(2))
                .andExpect(jsonPath("$.lines[0].unitPrice").value(600.00))
                .andRespond(withSuccess(
                        "{\"score\":25,\"level\":\"LOW\",\"reasons\":[\"total >= 1000\"]}",
                        MediaType.APPLICATION_JSON));

        RiskAssessor.Assessment result = assessor.assess(order);

        assertThat(result.score()).isEqualTo(25);
        assertThat(result.level()).isEqualTo(RiskAssessor.Level.LOW);
        assertThat(result.reasons()).containsExactly("total >= 1000");
        server.verify();
    }

    @Test
    void serverErrorBecomesRiskServiceUnavailable() {
        server.expect(requestTo("http://risk/risk/assess")).andRespond(withServerError());

        assertThatThrownBy(() -> assessor.assess(order)).isInstanceOf(RiskServiceUnavailableException.class);
    }

    @Test
    void emptyBodyBecomesRiskServiceUnavailable() {
        server.expect(requestTo("http://risk/risk/assess")).andRespond(withSuccess());

        assertThatThrownBy(() -> assessor.assess(order)).isInstanceOf(RiskServiceUnavailableException.class);
    }
}
