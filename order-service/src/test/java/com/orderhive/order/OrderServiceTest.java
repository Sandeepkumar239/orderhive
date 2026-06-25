package com.orderhive.order;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.orderhive.order.api.dto.CreateOrderRequest;
import com.orderhive.order.api.dto.OrderResponse;
import com.orderhive.order.domain.Order;
import com.orderhive.order.domain.OrderStatus;
import com.orderhive.order.domain.OutboxEvent;
import com.orderhive.order.repo.IdempotencyKeyRepository;
import com.orderhive.order.repo.OrderRepository;
import com.orderhive.order.repo.OutboxRepository;
import com.orderhive.order.service.OrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class OrderServiceTest {

    private OrderRepository orderRepo;
    private OutboxRepository outboxRepo;
    private IdempotencyKeyRepository idempotencyRepo;
    private OrderService service;

    @BeforeEach
    void setUp() {
        orderRepo = mock(OrderRepository.class);
        outboxRepo = mock(OutboxRepository.class);
        idempotencyRepo = mock(IdempotencyKeyRepository.class);
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        service = new OrderService(orderRepo, outboxRepo, idempotencyRepo, mapper);

        when(orderRepo.saveAndFlush(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void placeOrder_persistsOrderAndOutboxEvent() {
        CreateOrderRequest req = new CreateOrderRequest(
                "cust-001", "USD",
                List.of(new CreateOrderRequest.Line("BOOK-42", 2, 1599L))
        );

        OrderResponse resp = service.placeOrder(null, req);

        assertThat(resp.status()).isEqualTo(OrderStatus.PENDING_PAYMENT);
        assertThat(resp.totalCents()).isEqualTo(2 * 1599L);
        assertThat(resp.items()).hasSize(1);

        ArgumentCaptor<OutboxEvent> captor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxRepo).save(captor.capture());
        OutboxEvent saved = captor.getValue();
        assertThat(saved.getTopic()).isEqualTo("orders.OrderCreated");
        assertThat(saved.getEventType()).isEqualTo("OrderCreated");
        assertThat(saved.getPayload()).contains("BOOK-42");
    }

    @Test
    void placeOrder_idempotencyHitShortCircuits() {
        CreateOrderRequest req = new CreateOrderRequest(
                "cust-001", "USD",
                List.of(new CreateOrderRequest.Line("BOOK-42", 1, 100L))
        );

        OrderResponse first = service.placeOrder("idem-1", req);

        when(idempotencyRepo.findById("idem-1")).thenReturn(java.util.Optional.of(
                com.orderhive.order.domain.IdempotencyKey.builder()
                        .key("idem-1")
                        .responseStatus(201)
                        .responseBody(new ObjectMapper().registerModule(new JavaTimeModule())
                                .valueToTree(first).toString())
                        .expiresAt(java.time.Instant.now().plusSeconds(60))
                        .build()
        ));

        OrderResponse second = service.placeOrder("idem-1", req);

        assertThat(second.orderId()).isEqualTo(first.orderId());
        verify(orderRepo, times(1)).saveAndFlush(any(Order.class));
        verify(outboxRepo, times(1)).save(any(OutboxEvent.class));
    }
}
