package com.plainconcepts.orders.infrastructure.persistence.jpa;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data generates the implementation. Internal detail of the JPA adapter. */
public interface SpringDataOrderRepository extends JpaRepository<OrderEntity, UUID> {

    @Override
    @EntityGraph(attributePaths = "lines")
    Optional<OrderEntity> findById(UUID id);

    @Override
    @EntityGraph(attributePaths = "lines")
    List<OrderEntity> findAll();
}
