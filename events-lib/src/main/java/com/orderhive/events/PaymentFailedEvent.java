package com.orderhive.events;

import java.time.Instant;
import java.util.UUID;

public record PaymentFailedEvent(
        UUID eventId,
        Instant occurredAt,
        int schemaVersion,

        UUID orderId,
        UUID paymentId,
        long amountCents,
        String currency,
        String failureReason
) implements DomainEvent {

    public static PaymentFailedEvent of(UUID orderId, UUID paymentId, long amountCents,
                                        String currency, String failureReason) {
        return new PaymentFailedEvent(UUID.randomUUID(), Instant.now(), 1,
                orderId, paymentId, amountCents, currency, failureReason);
    }
}
