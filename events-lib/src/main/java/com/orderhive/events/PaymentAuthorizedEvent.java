package com.orderhive.events;

import java.time.Instant;
import java.util.UUID;

public record PaymentAuthorizedEvent(
        UUID eventId,
        Instant occurredAt,
        int schemaVersion,

        UUID orderId,
        UUID paymentId,
        long amountCents,
        String currency,
        String authorizationCode
) implements DomainEvent {

    public static PaymentAuthorizedEvent of(UUID orderId, UUID paymentId, long amountCents,
                                            String currency, String authorizationCode) {
        return new PaymentAuthorizedEvent(UUID.randomUUID(), Instant.now(), 1,
                orderId, paymentId, amountCents, currency, authorizationCode);
    }
}
