package com.plainconcepts.orders.infrastructure.web;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.plainconcepts.orders.application.AddLineToOrder;
import com.plainconcepts.orders.application.AssessOrderRisk;
import com.plainconcepts.orders.application.port.RiskAssessor;
import com.plainconcepts.orders.application.port.RiskServiceUnavailableException;
import com.plainconcepts.orders.application.CancelOrder;
import com.plainconcepts.orders.application.ConfirmOrder;
import com.plainconcepts.orders.application.CreateOrder;
import com.plainconcepts.orders.application.GetOrder;
import com.plainconcepts.orders.application.ListOrders;
import com.plainconcepts.orders.application.OrderNotFoundException;
import com.plainconcepts.orders.domain.order.Order;
import com.plainconcepts.orders.domain.order.OrderLine;
import com.plainconcepts.orders.domain.shared.DomainException;
import com.plainconcepts.orders.domain.shared.Money;
import java.util.Currency;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Web slice: only the controller and advice are loaded; use cases are mocks. Tests HTTP translation only. */
@WebMvcTest(OrderController.class)
class OrderControllerTest {

    private static final Currency EUR = Currency.getInstance("EUR");

    @Autowired
    MockMvc mvc;

    @MockitoBean
    CreateOrder createOrder;

    @MockitoBean
    AddLineToOrder addLineToOrder;

    @MockitoBean
    ConfirmOrder confirmOrder;

    @MockitoBean
    CancelOrder cancelOrder;

    @MockitoBean
    GetOrder getOrder;

    @MockitoBean
    ListOrders listOrders;

    @MockitoBean
    AssessOrderRisk assessOrderRisk;

    @Test
    void createReturns201WithLocationAndBody() throws Exception {
        Order order = Order.create(EUR);
        when(createOrder.execute(EUR)).thenReturn(order);

        mvc.perform(post("/orders").contentType(MediaType.APPLICATION_JSON).content("{\"currency\":\"EUR\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/orders/" + order.id()))
                .andExpect(jsonPath("$.id").value(order.id().toString()))
                .andExpect(jsonPath("$.status").value("CREATED"))
                .andExpect(jsonPath("$.total.amount").value(0.00))
                .andExpect(jsonPath("$.total.currency").value("EUR"));
    }

    @Test
    void createWithBadCurrencyReturns400WithFieldErrors() throws Exception {
        mvc.perform(post("/orders").contentType(MediaType.APPLICATION_JSON).content("{\"currency\":\"euro\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Validation failed"))
                .andExpect(jsonPath("$.errors.currency").exists());
    }

    @Test
    void malformedJsonReturns400() throws Exception {
        mvc.perform(post("/orders").contentType(MediaType.APPLICATION_JSON).content("{nope"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getReturnsOrderWithLinesAndTotal() throws Exception {
        Order order = Order.create(EUR);
        order.addLine(new OrderLine("A", 2, Money.of("10.50", "EUR")));
        when(getOrder.execute(order.id())).thenReturn(order);

        mvc.perform(get("/orders/{id}", order.id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lines[0].productId").value("A"))
                .andExpect(jsonPath("$.lines[0].subtotal.amount").value(21.00))
                .andExpect(jsonPath("$.total.amount").value(21.00));
    }

    @Test
    void getUnknownOrderReturns404ProblemDetail() throws Exception {
        UUID id = UUID.randomUUID();
        when(getOrder.execute(id)).thenThrow(new OrderNotFoundException(id));

        mvc.perform(get("/orders/{id}", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Order not found"))
                .andExpect(jsonPath("$.detail").value("order not found: " + id));
    }

    @Test
    void invalidUuidReturns400() throws Exception {
        mvc.perform(get("/orders/not-a-uuid")).andExpect(status().isBadRequest());
    }

    @Test
    void listReturnsAllOrders() throws Exception {
        when(listOrders.execute()).thenReturn(List.of(Order.create(EUR), Order.create(EUR)));

        mvc.perform(get("/orders")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void addLineWithInvalidFieldsReturns400() throws Exception {
        String body = "{\"productId\":\"\",\"quantity\":0,\"unitPrice\":-1,\"currency\":\"EUR\"}";

        mvc.perform(post("/orders/{id}/lines", UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.productId").exists())
                .andExpect(jsonPath("$.errors.quantity").exists())
                .andExpect(jsonPath("$.errors.unitPrice").exists());
    }

    @Test
    void businessRuleViolationReturns409() throws Exception {
        UUID id = UUID.randomUUID();
        when(confirmOrder.execute(id)).thenThrow(new DomainException("cannot confirm an empty order"));

        mvc.perform(post("/orders/{id}/confirm", id))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Business rule violated"))
                .andExpect(jsonPath("$.detail").value("cannot confirm an empty order"));
    }

    @Test
    void riskReturnsAssessment() throws Exception {
        UUID id = UUID.randomUUID();
        when(assessOrderRisk.execute(id))
                .thenReturn(new RiskAssessor.Assessment(70, RiskAssessor.Level.HIGH, List.of("total >= 10000")));

        mvc.perform(get("/orders/" + id + "/risk"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.score").value(70))
                .andExpect(jsonPath("$.level").value("HIGH"))
                .andExpect(jsonPath("$.reasons[0]").value("total >= 10000"));
    }

    @Test
    void riskReturns404ForUnknownOrder() throws Exception {
        UUID id = UUID.randomUUID();
        when(assessOrderRisk.execute(id)).thenThrow(new OrderNotFoundException(id));

        mvc.perform(get("/orders/" + id + "/risk")).andExpect(status().isNotFound());
    }

    @Test
    void riskReturns503WhenServiceIsDown() throws Exception {
        UUID id = UUID.randomUUID();
        when(assessOrderRisk.execute(id)).thenThrow(new RiskServiceUnavailableException("down", null));

        mvc.perform(get("/orders/" + id + "/risk"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.title").value("Risk service unavailable"));
    }
}
