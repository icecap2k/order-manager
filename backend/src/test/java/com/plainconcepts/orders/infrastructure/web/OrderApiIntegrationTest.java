package com.plainconcepts.orders.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Full application context: real controller, use cases and in-memory repository wired by OrdersConfig. */
@SpringBootTest
@AutoConfigureMockMvc
class OrderApiIntegrationTest {

    @Autowired
    MockMvc mvc;

    private String createOrder() throws Exception {
        String json = mvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currency\":\"EUR\"}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(json, "$.id");
    }

    private void addLine(String id, String sku) throws Exception {
        mvc.perform(post("/orders/{id}/lines", id)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"productId\":\"" + sku + "\",\"quantity\":2,\"unitPrice\":9.99,\"currency\":\"EUR\"}"));
    }

    @Test
    void fullOrderLifecycle() throws Exception {
        String id = createOrder();

        mvc.perform(post("/orders/{id}/lines", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":\"A\",\"quantity\":2,\"unitPrice\":9.99,\"currency\":\"EUR\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total.amount").value(19.98));

        mvc.perform(post("/orders/{id}/confirm", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        mvc.perform(get("/orders/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.lines.length()").value(1));
    }

    @Test
    void confirmedOrderRejectsNewLines() throws Exception {
        String id = createOrder();
        addLine(id, "A");
        mvc.perform(post("/orders/{id}/confirm", id)).andExpect(status().isOk());

        mvc.perform(post("/orders/{id}/lines", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":\"B\",\"quantity\":1,\"unitPrice\":1,\"currency\":\"EUR\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void lineInAnotherCurrencyIsRejected() throws Exception {
        String id = createOrder();

        mvc.perform(post("/orders/{id}/lines", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":\"A\",\"quantity\":1,\"unitPrice\":1,\"currency\":\"USD\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void cancelledOrderStaysListed() throws Exception {
        String id = createOrder();
        mvc.perform(post("/orders/{id}/cancel", id)).andExpect(status().isOk());

        String list = mvc.perform(get("/orders")).andReturn().getResponse().getContentAsString();

        assertThat(list).contains(id).contains("CANCELLED");
    }
}
