package com.orderhive.events;

import java.time.Instant;
import java.util.UUID;

public record ShipmentDispatchedEvent(
        UUID eventId,
        Instant occurredAt,
        int schemaVersion,

        UUID orderId,
        UUID shipmentId,
        String trackingNumber,
        String carrier
) implements DomainEvent {

    public static ShipmentDispatchedEvent of(UUID orderId, UUID shipmentId,
                                             String trackingNumber, String carrier) {
        return new ShipmentDispatchedEvent(UUID.randomUUID(), Instant.now(), 1,
                orderId, shipmentId, trackingNumber, carrier);
    }
}
