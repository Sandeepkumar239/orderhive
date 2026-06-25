package com.orderhive.events;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

import java.time.Instant;
import java.util.UUID;

/**
 * Marker for every event published on Kafka. Implementations are immutable records.
 * Jackson polymorphism is configured here so that one library can serialize/deserialize all
 * event types via a single ObjectMapper if needed (e.g. by the outbox publisher).
 */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "eventType")
@JsonSubTypes({
        @JsonSubTypes.Type(value = OrderCreatedEvent.class,        name = "OrderCreated"),
        @JsonSubTypes.Type(value = PaymentAuthorizedEvent.class,   name = "PaymentAuthorized"),
        @JsonSubTypes.Type(value = PaymentFailedEvent.class,       name = "PaymentFailed"),
        @JsonSubTypes.Type(value = StockReservedEvent.class,       name = "StockReserved"),
        @JsonSubTypes.Type(value = OutOfStockEvent.class,          name = "OutOfStock"),
        @JsonSubTypes.Type(value = ShipmentDispatchedEvent.class,  name = "ShipmentDispatched"),
})
public interface DomainEvent {
    UUID    eventId();
    Instant occurredAt();
    int     schemaVersion();
}
