package com.orderhive.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.orderhive.events.PaymentAuthorizedEvent;
import com.orderhive.events.PaymentFailedEvent;
import com.orderhive.events.ShipmentDispatchedEvent;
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
public class NotificationServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(NotificationServiceApplication.class, args);
    }

    @Bean
    @Primary
    public ObjectMapper objectMapper() {
        return new ObjectMapper().registerModule(new JavaTimeModule()).findAndRegisterModules();
    }

    /**
     * Skeleton listener — Week 2 will route terminal-state events to MailHog (dev) or SES (prod),
     * with templated subject + body, retries, and a `notification_outbox` for delivery durability.
     */
    @Component
    static class NotificationListener {

        private final ObjectMapper mapper;
        NotificationListener(ObjectMapper mapper) { this.mapper = mapper; }

        @KafkaListener(topics = Topics.PAYMENT_AUTHORIZED, groupId = "notification-service")
        public void onPaymentAuthorized(String payload) throws Exception {
            PaymentAuthorizedEvent e = mapper.readValue(payload, PaymentAuthorizedEvent.class);
            log.info("[skeleton] would email customer: payment received for orderId={}", e.orderId());
        }

        @KafkaListener(topics = Topics.PAYMENT_FAILED, groupId = "notification-service")
        public void onPaymentFailed(String payload) throws Exception {
            PaymentFailedEvent e = mapper.readValue(payload, PaymentFailedEvent.class);
            log.info("[skeleton] would email customer: payment failed for orderId={} reason={}",
                    e.orderId(), e.failureReason());
        }

        @KafkaListener(topics = Topics.SHIPMENT_DISPATCHED, groupId = "notification-service")
        public void onShipmentDispatched(String payload) throws Exception {
            ShipmentDispatchedEvent e = mapper.readValue(payload, ShipmentDispatchedEvent.class);
            log.info("[skeleton] would email customer: shipment {} dispatched for orderId={}",
                    e.trackingNumber(), e.orderId());
        }
    }
}
