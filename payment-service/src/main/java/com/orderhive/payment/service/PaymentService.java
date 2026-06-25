package com.orderhive.payment.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orderhive.events.OrderCreatedEvent;
import com.orderhive.events.PaymentAuthorizedEvent;
import com.orderhive.events.PaymentFailedEvent;
import com.orderhive.events.Topics;
import com.orderhive.payment.domain.Payment;
import com.orderhive.payment.domain.PaymentStatus;
import com.orderhive.payment.repo.PaymentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Mock payment processor. In Week 2 this will be replaced by a Resilience4j-wrapped HTTP call to
 * a mock external payment gateway, with circuit breaker + retry semantics.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository paymentRepo;
    private final KafkaTemplate<String, String> kafka;
    private final ObjectMapper mapper;

    @Value("${payment.decline-probability:0.0}")
    private double declineProbability;

    @Transactional
    public void handleOrderCreated(OrderCreatedEvent event) {
        if (paymentRepo.findByOrderId(event.orderId()).isPresent()) {
            log.debug("Payment already exists for orderId={}, skipping", event.orderId());
            return;
        }

        boolean approve = ThreadLocalRandom.current().nextDouble() >= declineProbability;
        Payment payment;
        if (approve) {
            payment = Payment.builder()
                    .id(UUID.randomUUID())
                    .orderId(event.orderId())
                    .amountCents(event.totalCents())
                    .currency(event.currency())
                    .status(PaymentStatus.AUTHORIZED)
                    .authorizationCode("AUTH-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                    .build();
            paymentRepo.save(payment);
            publish(Topics.PAYMENT_AUTHORIZED, event.orderId().toString(),
                    PaymentAuthorizedEvent.of(event.orderId(), payment.getId(),
                            event.totalCents(), event.currency(), payment.getAuthorizationCode()));
            log.info("Payment AUTHORIZED orderId={} auth={}", event.orderId(), payment.getAuthorizationCode());
        } else {
            payment = Payment.builder()
                    .id(UUID.randomUUID())
                    .orderId(event.orderId())
                    .amountCents(event.totalCents())
                    .currency(event.currency())
                    .status(PaymentStatus.DECLINED)
                    .failureReason("insufficient_funds")
                    .build();
            paymentRepo.save(payment);
            publish(Topics.PAYMENT_FAILED, event.orderId().toString(),
                    PaymentFailedEvent.of(event.orderId(), payment.getId(),
                            event.totalCents(), event.currency(), payment.getFailureReason()));
            log.warn("Payment DECLINED orderId={} reason={}", event.orderId(), payment.getFailureReason());
        }
    }

    private void publish(String topic, String key, Object value) {
        try {
            kafka.send(topic, key, mapper.writeValueAsString(value));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize payment event", e);
        }
    }
}
