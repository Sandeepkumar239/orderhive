package com.orderhive.events;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;

/**
 * Centralized Kafka topic provisioning for all OrderHive services.
 *
 * <p>Lives in {@code events-lib} so every service (producer <em>and</em> consumer) declares the
 * same partition count and replication factor. Without this, the first service to start would
 * auto-create the topic with the broker's default (1 partition), and a later producer applying a
 * 3-partition {@link NewTopic} would only get a partition expansion — leaving any already-joined
 * consumer subscribed to a single partition until its metadata refresh (5 min default).
 *
 * <p>Auto-discovered via {@code META-INF/spring/...AutoConfiguration.imports}; no
 * {@code @Import} required by individual services.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnClass({ KafkaAdmin.class, NewTopic.class })
public class KafkaTopicsConfig {

    private static final int DEFAULT_PARTITIONS = 3;
    private static final short DEFAULT_REPLICAS = 1;

    private static NewTopic topic(String name) {
        return TopicBuilder.name(name)
                .partitions(DEFAULT_PARTITIONS)
                .replicas(DEFAULT_REPLICAS)
                .build();
    }

    @Bean public NewTopic orderCreatedTopic()       { return topic(Topics.ORDER_CREATED); }
    @Bean public NewTopic paymentAuthorizedTopic()  { return topic(Topics.PAYMENT_AUTHORIZED); }
    @Bean public NewTopic paymentFailedTopic()      { return topic(Topics.PAYMENT_FAILED); }
    @Bean public NewTopic stockReservedTopic()      { return topic(Topics.STOCK_RESERVED); }
    @Bean public NewTopic outOfStockTopic()         { return topic(Topics.OUT_OF_STOCK); }
    @Bean public NewTopic shipmentDispatchedTopic() { return topic(Topics.SHIPMENT_DISPATCHED); }
}
