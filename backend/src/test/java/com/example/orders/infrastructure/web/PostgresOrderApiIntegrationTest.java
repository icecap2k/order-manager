package com.example.orders.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.orders.application.port.OrderRepository;
import com.example.orders.infrastructure.persistence.JpaOrderRepository;
import com.example.orders.support.PostgresContainers;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** The whole API against a real PostgreSQL, through the JPA adapter. Skipped when Docker is not available. */
@ActiveProfiles("jpa")
@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=create")
@Testcontainers(disabledWithoutDocker = true)
class PostgresOrderApiIntegrationTest extends OrderApiIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = PostgresContainers.newPostgres();

    @Autowired
    OrderRepository repository;

    @Test
    void usesPostgresThroughTheJpaAdapter() {
        assertThat(AopUtils.getTargetClass(repository)).isEqualTo(JpaOrderRepository.class);
        assertThat(postgres.isRunning()).isTrue();
    }
}
