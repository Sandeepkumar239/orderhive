package com.orderhive.events;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OutOfStockEvent(
        UUID eventId,
        Instant occurredAt,
        int schemaVersion,

        UUID orderId,
        List<UnavailableLine> unavailableLines
) implements DomainEvent {

    public record UnavailableLine(String sku, int requested, int available) {}

    public static OutOfStockEvent of(UUID orderId, List<UnavailableLine> unavailableLines) {
        return new OutOfStockEvent(UUID.randomUUID(), Instant.now(), 1,
                orderId, unavailableLines);
    }
}
