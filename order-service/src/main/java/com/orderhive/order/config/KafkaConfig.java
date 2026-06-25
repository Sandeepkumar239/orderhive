package com.orderhive.order.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.boot.autoconfigure.kafka.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.*;
import org.springframework.kafka.support.serializer.JsonSerializer;
import org.springframework.kafka.support.serializer.JsonDeserializer;

import com.orderhive.events.Topics;

import java.util.Map;

@Configuration
public class KafkaConfig {

    @Bean
    @Primary
    public ObjectMapper objectMapper() {
        return new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .findAndRegisterModules();
    }

    @Bean
    public ProducerFactory<String, String> producerFactory(KafkaProperties props) {
        Map<String, Object> cfg = props.buildProducerProperties(null);
        cfg.put(org.apache.kafka.clients.producer.ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG,
                org.apache.kafka.common.serialization.StringSerializer.class);
        cfg.put(org.apache.kafka.clients.producer.ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG,
                org.apache.kafka.common.serialization.StringSerializer.class);
        return new DefaultKafkaProducerFactory<>(cfg);
    }

    @Bean
    public KafkaTemplate<String, String> kafkaTemplate(ProducerFactory<String, String> pf) {
        return new KafkaTemplate<>(pf);
    }

    // ---- Topic auto-creation in dev (Spring will not delete existing topics) ----
    @Bean public NewTopic orderCreatedTopic()      { return TopicBuilder.name(Topics.ORDER_CREATED).partitions(3).replicas(1).build(); }
    @Bean public NewTopic paymentAuthorizedTopic() { return TopicBuilder.name(Topics.PAYMENT_AUTHORIZED).partitions(3).replicas(1).build(); }
    @Bean public NewTopic paymentFailedTopic()     { return TopicBuilder.name(Topics.PAYMENT_FAILED).partitions(3).replicas(1).build(); }
    @Bean public NewTopic stockReservedTopic()     { return TopicBuilder.name(Topics.STOCK_RESERVED).partitions(3).replicas(1).build(); }
    @Bean public NewTopic outOfStockTopic()        { return TopicBuilder.name(Topics.OUT_OF_STOCK).partitions(3).replicas(1).build(); }
    @Bean public NewTopic shipmentDispatchedTopic(){ return TopicBuilder.name(Topics.SHIPMENT_DISPATCHED).partitions(3).replicas(1).build(); }
}
