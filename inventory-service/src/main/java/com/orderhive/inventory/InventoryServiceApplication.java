package com.orderhive.inventory;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.orderhive.events.OrderCreatedEvent;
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
public class InventoryServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(InventoryServiceApplication.class, args);
    }

    @Bean
    @Primary
    public ObjectMapper objectMapper() {
        return new ObjectMapper().registerModule(new JavaTimeModule()).findAndRegisterModules();
    }

    /**
     * Skeleton listener — Week 2 will:
     *  - look up stock for each SKU with SELECT ... FOR UPDATE
     *  - reserve atomically and emit StockReserved
     *  - emit OutOfStock + skip reservation if any line is short
     *  - listen on PaymentFailed to compensate (release reservation)
     */
    @Component
    static class OrderListener {

        private final ObjectMapper mapper;
        OrderListener(ObjectMapper mapper) { this.mapper = mapper; }

        @KafkaListener(topics = Topics.ORDER_CREATED, groupId = "inventory-service")
        public void onOrderCreated(String payload) throws Exception {
            OrderCreatedEvent event = mapper.readValue(payload, OrderCreatedEvent.class);
            log.info("[skeleton] would reserve stock for orderId={} lines={}",
                    event.orderId(), event.items().size());
        }
    }
}
