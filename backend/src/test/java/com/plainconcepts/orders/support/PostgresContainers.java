package com.plainconcepts.orders.support;

import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Single definition of the Postgres used by the container-based tests. */
public final class PostgresContainers {

    private PostgresContainers() {}

    public static PostgreSQLContainer newPostgres() {
        // Wait until the mapped port answers from the host, not just until Postgres logs "ready".
        // Docker setups that forward ports with a delay (e.g. Rancher Desktop) would otherwise refuse the first connection.
        return new PostgreSQLContainer("postgres:16-alpine").waitingFor(Wait.forListeningPort());
    }
}
