package com.plainconcepts.orders.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.plainconcepts.orders.application.port.OrderRepository;
import com.plainconcepts.orders.infrastructure.persistence.jpa.JpaOrderRepository;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ActiveProfiles;

/** Same end-to-end scenarios as the in-memory run, but with the JPA adapter wired in by profile. */
@ActiveProfiles("jpa")
class JpaOrderApiIntegrationTest extends OrderApiIntegrationTest {

    @Autowired
    OrderRepository repository;

    @Test
    void jpaProfileWiresTheJpaAdapter() {
        assertThat(AopUtils.getTargetClass(repository)).isEqualTo(JpaOrderRepository.class);
    }
}
