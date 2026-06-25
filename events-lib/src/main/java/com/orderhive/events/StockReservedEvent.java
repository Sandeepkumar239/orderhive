package com.orderhive.events;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record StockReservedEvent(
        UUID eventId,
        Instant occurredAt,
        int schemaVersion,

        UUID orderId,
        UUID reservationId,
        List<ReservedLine> lines
) implements DomainEvent {

    public record ReservedLine(String sku, int quantity) {}

    public static StockReservedEvent of(UUID orderId, UUID reservationId, List<ReservedLine> lines) {
        return new StockReservedEvent(UUID.randomUUID(), Instant.now(), 1,
                orderId, reservationId, lines);
    }
}
