package com.plainconcepts.orders.infrastructure.persistence.jpa;

import com.plainconcepts.orders.application.port.OrderRepository;
import com.plainconcepts.orders.domain.order.Order;
import com.plainconcepts.orders.domain.order.OrderLine;
import com.plainconcepts.orders.domain.shared.Money;
import java.util.Currency;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;

/** Output adapter backed by JPA. Translates between the Order aggregate and its entities. */
@Transactional
public class JpaOrderRepository implements OrderRepository {

    private final SpringDataOrderRepository jpa;

    public JpaOrderRepository(SpringDataOrderRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public void save(Order order) {
        OrderEntity entity = jpa.findById(order.id()).orElseGet(() -> new OrderEntity(order.id(), order.currency().getCurrencyCode()));
        entity.setStatus(order.status());
        entity.getLines().clear();
        order.lines().forEach(l -> entity.getLines().add(
                new OrderLineEntity(l.productId(), l.quantity(), l.unitPrice().amount())));
        jpa.save(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Order> findById(UUID id) {
        return jpa.findById(id).map(JpaOrderRepository::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Order> findAll() {
        return jpa.findAll().stream().map(JpaOrderRepository::toDomain).toList();
    }

    private static Order toDomain(OrderEntity entity) {
        Currency currency = Currency.getInstance(entity.getCurrency());
        List<OrderLine> lines = entity.getLines().stream()
                .map(l -> new OrderLine(l.getProductId(), l.getQuantity(), new Money(l.getUnitPrice(), currency)))
                .toList();
        return Order.restore(entity.getId(), currency, lines, entity.getStatus());
    }
}
