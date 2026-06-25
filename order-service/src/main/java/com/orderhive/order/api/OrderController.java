package com.orderhive.order.api;

import com.orderhive.order.api.dto.CreateOrderRequest;
import com.orderhive.order.api.dto.OrderResponse;
import com.orderhive.order.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
@Tag(name = "Orders", description = "Place and inspect orders")
public class OrderController {

    private final OrderService orderService;

    @PostMapping
    @Operation(summary = "Place a new order",
            description = "Creates an order, persists it in PENDING_PAYMENT state and emits OrderCreated via the outbox.")
    public ResponseEntity<OrderResponse> create(
            @Parameter(description = "Optional UUID-style idempotency key; replays return the cached response")
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody CreateOrderRequest req) {
        OrderResponse resp = orderService.placeOrder(idempotencyKey, req);
        return ResponseEntity
                .created(URI.create("/api/orders/" + resp.orderId()))
                .body(resp);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get an order by id")
    public OrderResponse get(@PathVariable UUID id) {
        return orderService.get(id);
    }
}
