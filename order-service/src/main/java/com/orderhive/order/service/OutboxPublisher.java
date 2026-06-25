package com.orderhive.order.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orderhive.events.EventHeaders;
import com.orderhive.order.domain.OutboxEvent;
import com.orderhive.order.repo.OutboxRepository;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Drains the {@code outbox_event} table to Kafka. Started simple as a scheduled poller for
 * Week 1; in Week 2 this will be replaced by Debezium CDC streaming the same table to Kafka
 * Connect, which removes the polling delay entirely.
 */
@Slf4j
@Component
public class OutboxPublisher {

    private final OutboxRepository outboxRepo;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper mapper;
    private final Counter publishedCounter;
    private final Counter failedCounter;

    @Value("${orderhive.outbox.batch-size:50}")
    private int batchSize;

    public OutboxPublisher(OutboxRepository outboxRepo,
                           KafkaTemplate<String, String> kafkaTemplate,
                           ObjectMapper mapper,
                           MeterRegistry meterRegistry) {
        this.outboxRepo = outboxRepo;
        this.kafkaTemplate = kafkaTemplate;
        this.mapper = mapper;
        this.publishedCounter = Counter.builder("orderhive.outbox.published")
                .description("Outbox events successfully published to Kafka")
                .register(meterRegistry);
        this.failedCounter = Counter.builder("orderhive.outbox.failed")
                .description("Outbox events that failed to publish")
                .register(meterRegistry);
    }

    @Scheduled(fixedDelayString = "${orderhive.outbox.poll-interval-ms:1000}")
    @Transactional
    public void drain() {
        List<OutboxEvent> batch = outboxRepo.findUnpublished(PageRequest.of(0, batchSize));
        if (batch.isEmpty()) return;

        log.debug("Draining {} outbox events", batch.size());

        for (OutboxEvent ev : batch) {
            try {
                Map<String, String> hdrs = parseHeaders(ev.getHeaders());

                ProducerRecord<String, String> record = new ProducerRecord<>(
                        ev.getTopic(), null, ev.getAggregateId(), ev.getPayload());

                record.headers().add(new RecordHeader(EventHeaders.EVENT_ID,
                        ev.getId().toString().getBytes(StandardCharsets.UTF_8)));
                record.headers().add(new RecordHeader(EventHeaders.EVENT_TYPE,
                        ev.getEventType().getBytes(StandardCharsets.UTF_8)));
                record.headers().add(new RecordHeader(EventHeaders.OCCURRED_AT,
                        ev.getOccurredAt().toString().getBytes(StandardCharsets.UTF_8)));
                hdrs.forEach((k, v) -> record.headers().add(new RecordHeader(k,
                        v.getBytes(StandardCharsets.UTF_8))));

                kafkaTemplate.send(record).get();

                ev.setPublishedAt(Instant.now());
                publishedCounter.increment();
            } catch (InterruptedException e) {
                failedCounter.increment();
                log.error("Interrupted publishing outbox event id={} topic={}: {}",
                        ev.getId(), ev.getTopic(), e.getMessage());
                Thread.currentThread().interrupt();
                return;
            } catch (Exception e) {
                failedCounter.increment();
                log.error("Failed to publish outbox event id={} topic={} (will retry next poll): {}",
                        ev.getId(), ev.getTopic(), e.getMessage());
            }
        }
    }

    private Map<String, String> parseHeaders(String json) {
        try {
            if (json == null || json.isBlank()) return new HashMap<>();
            return mapper.readValue(json,
                    mapper.getTypeFactory().constructMapType(HashMap.class, String.class, String.class));
        } catch (JsonProcessingException e) {
            log.warn("Could not parse outbox headers (treating as empty): {}", e.getMessage());
            return new HashMap<>();
        }
    }
}
