package com.orderhive.payment.domain;

import jakarta.persistence.*;
import lombok.*;

import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "processed_event")
@IdClass(ProcessedEvent.Pk.class)
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
public class ProcessedEvent {

    @Id
    @Column(name = "consumer_group", length = 64)
    private String consumerGroup;

    @Id
    @Column(name = "event_id")
    private UUID eventId;

    @Column(name = "processed_at", nullable = false)
    private Instant processedAt;

    @PrePersist
    void onCreate() {
        if (processedAt == null) processedAt = Instant.now();
    }

    @Getter @Setter
    @NoArgsConstructor @AllArgsConstructor
    public static class Pk implements Serializable {
        private String consumerGroup;
        private UUID eventId;

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Pk that)) return false;
            return Objects.equals(consumerGroup, that.consumerGroup)
                    && Objects.equals(eventId, that.eventId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(consumerGroup, eventId);
        }
    }
}
