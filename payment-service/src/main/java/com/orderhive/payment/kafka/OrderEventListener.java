package com.orderhive.payment.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.orderhive.events.OrderCreatedEvent;
import com.orderhive.events.Topics;
import com.orderhive.payment.domain.ProcessedEvent;
import com.orderhive.payment.repo.ProcessedEventRepository;
import com.orderhive.payment.service.PaymentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
public class OrderEventListener {

    private static final String CONSUMER_GROUP = "payment-service";

    private final PaymentService paymentService;
    private final ProcessedEventRepository processedRepo;
    private final ObjectMapper mapper;

    @KafkaListener(topics = Topics.ORDER_CREATED, groupId = CONSUMER_GROUP)
    @Transactional
    public void onOrderCreated(String payload) throws Exception {
        OrderCreatedEvent event = mapper.readValue(payload, OrderCreatedEvent.class);
        if (processedRepo.existsById(new ProcessedEvent.Pk(CONSUMER_GROUP, event.eventId()))) {
            log.debug("Duplicate OrderCreated eventId={} ignored", event.eventId());
            return;
        }
        log.info("Received OrderCreated orderId={} amount={} {}",
                event.orderId(), event.totalCents(), event.currency());
        paymentService.handleOrderCreated(event);
        processedRepo.save(ProcessedEvent.builder()
                .consumerGroup(CONSUMER_GROUP)
                .eventId(event.eventId())
                .build());
    }
}
