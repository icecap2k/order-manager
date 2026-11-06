package com.plainconcepts.orders.infrastructure.persistence.jpa;

import static org.assertj.core.api.Assertions.assertThat;

import com.plainconcepts.orders.domain.order.Order;
import com.plainconcepts.orders.domain.order.OrderLine;
import com.plainconcepts.orders.domain.order.OrderStatus;
import com.plainconcepts.orders.domain.shared.Money;
import java.util.Currency;
import java.util.List;
import java.util.UUID;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

/** JPA slice: real Hibernate against an embedded H2, no web layer. Each test runs in a rolled-back transaction. */
@DataJpaTest
class JpaOrderRepositoryTest {

    private static final Currency EUR = Currency.getInstance("EUR");

    @Autowired
    SpringDataOrderRepository springData;

    @Autowired
    TestEntityManager em;

    JpaOrderRepository repository;

    @BeforeEach
    void setUp() {
        repository = new JpaOrderRepository(springData);
    }

    private static OrderLine line(String sku, int qty, String price) {
        return new OrderLine(sku, qty, Money.of(price, "EUR"));
    }

    /** Push pending SQL to the DB and empty the first-level cache, so the next read really hits the database. */
    private void flushAndClear() {
        em.flush();
        em.clear();
    }

    private Order savedOrderWithLines(int lineCount) {
        Order order = Order.create(EUR);
        for (int i = 0; i < lineCount; i++) {
            order.addLine(line("SKU-" + i, i + 1, "10.50"));
        }
        repository.save(order);
        return order;
    }

    @Test
    void roundTripKeepsIdLinesStatusAndTotal() {
        Order order = savedOrderWithLines(3);
        order.confirm();
        repository.save(order);
        flushAndClear();

        Order loaded = repository.findById(order.id()).orElseThrow();

        assertThat(loaded).isNotSameAs(order);
        assertThat(loaded.id()).isEqualTo(order.id());
        assertThat(loaded.currency()).isEqualTo(EUR);
        assertThat(loaded.status()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(loaded.lines()).containsExactlyElementsOf(order.lines());
        assertThat(loaded.total()).isEqualTo(order.total());
    }

    @Test
    void unknownIdIsEmpty() {
        assertThat(repository.findById(UUID.randomUUID())).isEmpty();
    }

    @Test
    void savingAgainReplacesLinesInsteadOfDuplicatingThem() {
        Order order = savedOrderWithLines(2);
        flushAndClear();

        Order loaded = repository.findById(order.id()).orElseThrow();
        loaded.removeLine("SKU-0");
        loaded.addLine(line("NEW", 1, "1.00"));
        repository.save(loaded);
        flushAndClear();

        Order reloaded = repository.findById(order.id()).orElseThrow();
        assertThat(reloaded.lines()).extracting(OrderLine::productId).containsExactly("SKU-1", "NEW");
        assertThat(repository.findAll()).hasSize(1);
    }

    @Test
    void findAllReturnsEveryOrder() {
        savedOrderWithLines(1);
        savedOrderWithLines(2);
        flushAndClear();

        assertThat(repository.findAll()).extracting(o -> o.lines().size()).containsExactlyInAnyOrder(1, 2);
    }

    @Test
    void naiveQueryHitsTheDatabaseOnceForEachOrderToLoadItsLines() {
        int orders = 3;
        for (int i = 0; i < orders; i++) {
            savedOrderWithLines(2);
        }
        flushAndClear();
        Statistics stats = statistics();

        List<OrderEntity> entities = em.getEntityManager()
                .createQuery("select o from OrderEntity o", OrderEntity.class)
                .getResultList();
        entities.forEach(o -> o.getLines().size()); // touching the lazy collection triggers one query per order

        assertThat(stats.getPrepareStatementCount()).isEqualTo(1 + orders); // the N+1 problem
    }

    @Test
    void findAllLoadsOrdersAndTheirLinesInASingleQuery() {
        for (int i = 0; i < 3; i++) {
            savedOrderWithLines(2);
        }
        flushAndClear();
        Statistics stats = statistics();

        List<Order> all = repository.findAll();

        assertThat(all).hasSize(3).allSatisfy(o -> assertThat(o.lines()).hasSize(2));
        assertThat(stats.getPrepareStatementCount()).isEqualTo(1);
    }

    private Statistics statistics() {
        Statistics stats = em.getEntityManager().getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);
        stats.clear();
        return stats;
    }
}
