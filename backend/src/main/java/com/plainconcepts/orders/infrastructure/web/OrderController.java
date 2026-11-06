package com.plainconcepts.orders.infrastructure.web;

import com.plainconcepts.orders.application.AddLineToOrder;
import com.plainconcepts.orders.application.AssessOrderRisk;
import com.plainconcepts.orders.application.CancelOrder;
import com.plainconcepts.orders.application.ConfirmOrder;
import com.plainconcepts.orders.application.CreateOrder;
import com.plainconcepts.orders.application.GetOrder;
import com.plainconcepts.orders.application.ListOrders;
import com.plainconcepts.orders.domain.order.Order;
import com.plainconcepts.orders.infrastructure.web.dto.AddLineRequest;
import com.plainconcepts.orders.infrastructure.web.dto.CreateOrderRequest;
import com.plainconcepts.orders.infrastructure.web.dto.OrderResponse;
import com.plainconcepts.orders.infrastructure.web.dto.RiskResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.Currency;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Input adapter: translates HTTP into use case calls and nothing else. */
@RestController
@RequestMapping("/orders")
public class OrderController {

    private final CreateOrder createOrder;
    private final AddLineToOrder addLineToOrder;
    private final ConfirmOrder confirmOrder;
    private final CancelOrder cancelOrder;
    private final GetOrder getOrder;
    private final ListOrders listOrders;
    private final AssessOrderRisk assessOrderRisk;

    public OrderController(
            CreateOrder createOrder,
            AddLineToOrder addLineToOrder,
            ConfirmOrder confirmOrder,
            CancelOrder cancelOrder,
            GetOrder getOrder,
            ListOrders listOrders,
            AssessOrderRisk assessOrderRisk) {
        this.createOrder = createOrder;
        this.addLineToOrder = addLineToOrder;
        this.confirmOrder = confirmOrder;
        this.cancelOrder = cancelOrder;
        this.getOrder = getOrder;
        this.listOrders = listOrders;
        this.assessOrderRisk = assessOrderRisk;
    }

    @PostMapping
    public ResponseEntity<OrderResponse> create(@Valid @RequestBody CreateOrderRequest request) {
        Order order = createOrder.execute(Currency.getInstance(request.currency()));
        return ResponseEntity.created(URI.create("/orders/" + order.id())).body(OrderMapper.toResponse(order));
    }

    @GetMapping
    public List<OrderResponse> list() {
        return listOrders.execute().stream().map(OrderMapper::toResponse).toList();
    }

    @GetMapping("/{id}")
    public OrderResponse get(@PathVariable UUID id) {
        return OrderMapper.toResponse(getOrder.execute(id));
    }

    @PostMapping("/{id}/lines")
    public OrderResponse addLine(@PathVariable UUID id, @Valid @RequestBody AddLineRequest request) {
        return OrderMapper.toResponse(addLineToOrder.execute(id, OrderMapper.toDomain(request)));
    }

    @PostMapping("/{id}/confirm")
    public OrderResponse confirm(@PathVariable UUID id) {
        return OrderMapper.toResponse(confirmOrder.execute(id));
    }

    @PostMapping("/{id}/cancel")
    public OrderResponse cancel(@PathVariable UUID id) {
        return OrderMapper.toResponse(cancelOrder.execute(id));
    }

    @GetMapping("/{id}/risk")
    public RiskResponse risk(@PathVariable UUID id) {
        return RiskResponse.from(assessOrderRisk.execute(id));
    }
}
