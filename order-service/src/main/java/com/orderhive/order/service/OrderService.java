package com.orderhive.order.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orderhive.events.OrderCreatedEvent;
import com.orderhive.events.Topics;
import com.orderhive.order.api.dto.CreateOrderRequest;
import com.orderhive.order.api.dto.OrderResponse;
import com.orderhive.order.domain.*;
import com.orderhive.order.repo.IdempotencyKeyRepository;
import com.orderhive.order.repo.OrderRepository;
import com.orderhive.order.repo.OutboxRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private static final Duration IDEMPOTENCY_TTL = Duration.ofHours(24);

    private final OrderRepository orderRepo;
    private final OutboxRepository outboxRepo;
    private final IdempotencyKeyRepository idempotencyRepo;
    private final ObjectMapper mapper;

    /**
     * Place an order with idempotency protection.
     *
     * <p>Within a single JPA transaction we:
     * <ul>
     *   <li>look up the idempotency key (return cached body if present);</li>
     *   <li>persist the new {@link Order} aggregate;</li>
     *   <li>persist an {@link OutboxEvent} carrying the {@link OrderCreatedEvent};</li>
     *   <li>persist the {@link IdempotencyKey} so retries are short-circuited.</li>
     * </ul>
     * The outbox row is later drained to Kafka by {@link OutboxPublisher}, eliminating
     * the dual-write problem (DB committed but broker publish failed, or vice versa).
     */
    @Transactional
    public OrderResponse placeOrder(String idempotencyKey, CreateOrderRequest req) {
        if (idempotencyKey != null) {
            var existing = idempotencyRepo.findById(idempotencyKey).orElse(null);
            if (existing != null) {
                log.debug("Idempotency hit for key={}", idempotencyKey);
                return readResponse(existing.getResponseBody());
            }
        }

        long total = req.items().stream()
                .mapToLong(l -> (long) l.quantity() * l.unitPriceCents())
                .sum();

        Order order = Order.builder()
                .id(UUID.randomUUID())
                .customerId(req.customerId())
                .status(OrderStatus.PENDING_PAYMENT)
                .currency(req.currency() == null ? "USD" : req.currency())
                .totalCents(total)
                .build();

        for (CreateOrderRequest.Line l : req.items()) {
            order.addItem(OrderItem.builder()
                    .sku(l.sku())
                    .quantity(l.quantity())
                    .unitPriceCents(l.unitPriceCents())
                    .build());
        }
        // saveAndFlush so the @PrePersist hook fires now and createdAt/updatedAt
        // are populated on the entity before we map it into the response DTO.
        orderRepo.saveAndFlush(order);

        OrderCreatedEvent event = OrderCreatedEvent.of(
                order.getId(),
                order.getCustomerId(),
                order.getTotalCents(),
                order.getCurrency(),
                order.getItems().stream()
                        .map(i -> new OrderCreatedEvent.Line(i.getSku(), i.getQuantity(), i.getUnitPriceCents()))
                        .toList()
        );

        outboxRepo.save(OutboxEvent.builder()
                .aggregateType("Order")
                .aggregateId(order.getId().toString())
                .eventType("OrderCreated")
                .topic(Topics.ORDER_CREATED)
                .payload(writeAsJson(event))
                .headers("{}")
                .occurredAt(event.occurredAt())
                .build());

        OrderResponse response = OrderResponse.from(order);

        if (idempotencyKey != null) {
            idempotencyRepo.save(IdempotencyKey.builder()
                    .key(idempotencyKey)
                    .responseStatus(201)
                    .responseBody(writeAsJson(response))
                    .createdAt(Instant.now())
                    .expiresAt(Instant.now().plus(IDEMPOTENCY_TTL))
                    .build());
        }

        log.info("Order placed orderId={} total={} {} items={}",
                order.getId(), order.getTotalCents(), order.getCurrency(), order.getItems().size());
        return response;
    }

    @Transactional(readOnly = true)
    public OrderResponse get(UUID orderId) {
        Order o = orderRepo.findById(orderId)
                .orElseThrow(() -> new OrderNotFoundException(orderId));
        return OrderResponse.from(o);
    }

    @Transactional
    public void markPaid(UUID orderId) {
        Order o = orderRepo.findById(orderId)
                .orElseThrow(() -> new OrderNotFoundException(orderId));
        o.markPaid();
        log.info("Order marked PAID orderId={}", orderId);
    }

    @Transactional
    public void markCancelled(UUID orderId, String reason) {
        Order o = orderRepo.findById(orderId)
                .orElseThrow(() -> new OrderNotFoundException(orderId));
        o.markCancelled();
        log.warn("Order CANCELLED orderId={} reason={}", orderId, reason);
    }

    private String writeAsJson(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize event/response", e);
        }
    }

    private OrderResponse readResponse(String json) {
        try {
            return mapper.readValue(json, OrderResponse.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to deserialize cached idempotent response", e);
        }
    }

    public static class OrderNotFoundException extends RuntimeException {
        public OrderNotFoundException(UUID id) { super("Order not found: " + id); }
    }
}
