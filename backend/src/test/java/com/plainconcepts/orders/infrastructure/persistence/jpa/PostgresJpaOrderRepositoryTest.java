package com.plainconcepts.orders.infrastructure.persistence.jpa;

import static org.assertj.core.api.Assertions.assertThat;

import com.plainconcepts.orders.support.PostgresContainers;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Reruns every persistence test against a real PostgreSQL started by Testcontainers instead of H2.
 * Skipped automatically when Docker is not available.
 */
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=create")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers(disabledWithoutDocker = true)
class PostgresJpaOrderRepositoryTest extends JpaOrderRepositoryTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = PostgresContainers.newPostgres();

    @Autowired
    DataSource dataSource;

    @Test
    void runsAgainstPostgresNotH2() throws Exception {
        try (var connection = dataSource.getConnection()) {
            assertThat(connection.getMetaData().getDatabaseProductName()).isEqualTo("PostgreSQL");
        }
    }
}
