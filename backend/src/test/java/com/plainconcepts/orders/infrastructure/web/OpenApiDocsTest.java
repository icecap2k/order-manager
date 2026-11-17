package com.plainconcepts.orders.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
class OpenApiDocsTest {

    @Autowired
    MockMvc mvc;

    @Test
    void apiDocsDescribeTheOrderEndpoints() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Order Manager API"))
                .andExpect(jsonPath("$.paths['/orders']").exists())
                .andExpect(jsonPath("$.paths['/orders/{id}/confirm']").exists())
                .andExpect(jsonPath("$.paths['/orders/{id}/lines']").exists());
    }

    /**
     * The committed contract (contract/openapi.json) must equal what the code publishes. Regenerate on purpose with
     * {@code ./mvnw test -Dtest=OpenApiDocsTest -Dcontract.update=true}.
     */
    @Test
    void publishedContractMatchesTheCommittedFile() throws Exception {
        JsonMapper mapper = JsonMapper.builder()
                .enable(SerializationFeature.INDENT_OUTPUT)
                .build();
        String body = mvc.perform(get("/v3/api-docs")).andReturn().getResponse().getContentAsString();
        JsonNode published = mapper.readTree(body);
        Path file = Path.of("..", "contract", "openapi.json");

        if (Boolean.getBoolean("contract.update")) {
            Files.writeString(file, mapper.writeValueAsString(published) + "\n", StandardCharsets.UTF_8);
        }

        JsonNode committed = mapper.readTree(Files.readString(file, StandardCharsets.UTF_8));
        assertThat(published).isEqualTo(committed);
    }
}
