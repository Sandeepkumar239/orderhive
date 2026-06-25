package com.orderhive.shipping;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.orderhive.events.PaymentAuthorizedEvent;
import com.orderhive.events.StockReservedEvent;
import com.orderhive.events.Topics;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@SpringBootApplication
public class ShippingServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ShippingServiceApplication.class, args);
    }

    @Bean
    @Primary
    public ObjectMapper objectMapper() {
        return new ObjectMapper().registerModule(new JavaTimeModule()).findAndRegisterModules();
    }

    /**
     * Skeleton listener — Week 2 will combine PaymentAuthorized + StockReserved as preconditions
     * (saga_state table) before dispatching a shipment and emitting ShipmentDispatched.
     */
    @Component
    static class ShippingListener {

        private final ObjectMapper mapper;
        ShippingListener(ObjectMapper mapper) { this.mapper = mapper; }

        @KafkaListener(topics = Topics.PAYMENT_AUTHORIZED, groupId = "shipping-service")
        public void onPaymentAuthorized(String payload) throws Exception {
            PaymentAuthorizedEvent e = mapper.readValue(payload, PaymentAuthorizedEvent.class);
            log.info("[skeleton] payment authorized for orderId={} (awaiting StockReserved)", e.orderId());
        }

        @KafkaListener(topics = Topics.STOCK_RESERVED, groupId = "shipping-service")
        public void onStockReserved(String payload) throws Exception {
            StockReservedEvent e = mapper.readValue(payload, StockReservedEvent.class);
            log.info("[skeleton] stock reserved for orderId={} (awaiting PaymentAuthorized)", e.orderId());
        }
    }
}
