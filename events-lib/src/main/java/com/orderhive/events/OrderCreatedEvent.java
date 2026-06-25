package com.orderhive.events;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OrderCreatedEvent(
        UUID eventId,
        Instant occurredAt,
        int schemaVersion,

        UUID orderId,
        String customerId,
        long totalCents,
        String currency,
        List<Line> items
) implements DomainEvent {

    public record Line(String sku, int quantity, long unitPriceCents) {}

    public static OrderCreatedEvent of(UUID orderId, String customerId, long totalCents,
                                       String currency, List<Line> items) {
        return new OrderCreatedEvent(UUID.randomUUID(), Instant.now(), 1,
                orderId, customerId, totalCents, currency, items);
    }
}
