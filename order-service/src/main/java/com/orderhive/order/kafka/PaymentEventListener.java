package com.orderhive.order.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.orderhive.events.PaymentAuthorizedEvent;
import com.orderhive.events.PaymentFailedEvent;
import com.orderhive.events.Topics;
import com.orderhive.order.domain.ProcessedEvent;
import com.orderhive.order.repo.ProcessedEventRepository;
import com.orderhive.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentEventListener {

    private static final String CONSUMER_GROUP = "order-service";

    private final OrderService orderService;
    private final ProcessedEventRepository processedRepo;
    private final ObjectMapper mapper;

    @KafkaListener(topics = Topics.PAYMENT_AUTHORIZED, groupId = CONSUMER_GROUP)
    @Transactional
    public void onPaymentAuthorized(String payload) throws Exception {
        PaymentAuthorizedEvent e = mapper.readValue(payload, PaymentAuthorizedEvent.class);
        if (alreadyProcessed(e.eventId().toString())) {
            log.debug("Skip duplicate PaymentAuthorized eventId={}", e.eventId());
            return;
        }
        log.info("Received PaymentAuthorized orderId={} amount={}", e.orderId(), e.amountCents());
        orderService.markPaid(e.orderId());
        recordProcessed(e.eventId());
    }

    @KafkaListener(topics = Topics.PAYMENT_FAILED, groupId = CONSUMER_GROUP)
    @Transactional
    public void onPaymentFailed(String payload) throws Exception {
        PaymentFailedEvent e = mapper.readValue(payload, PaymentFailedEvent.class);
        if (alreadyProcessed(e.eventId().toString())) {
            log.debug("Skip duplicate PaymentFailed eventId={}", e.eventId());
            return;
        }
        log.warn("Received PaymentFailed orderId={} reason={}", e.orderId(), e.failureReason());
        orderService.markCancelled(e.orderId(), "payment_failed: " + e.failureReason());
        recordProcessed(e.eventId());
    }

    private boolean alreadyProcessed(String eventId) {
        return processedRepo.existsById(
                new ProcessedEvent.Pk(CONSUMER_GROUP, java.util.UUID.fromString(eventId)));
    }

    private void recordProcessed(java.util.UUID eventId) {
        processedRepo.save(ProcessedEvent.builder()
                .consumerGroup(CONSUMER_GROUP)
                .eventId(eventId)
                .build());
    }
}
