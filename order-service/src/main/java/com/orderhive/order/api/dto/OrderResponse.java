package com.orderhive.order.api.dto;

import com.orderhive.order.domain.Order;
import com.orderhive.order.domain.OrderStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OrderResponse(
        UUID orderId,
        String customerId,
        OrderStatus status,
        String currency,
        long totalCents,
        List<Line> items,
        Instant createdAt,
        Instant updatedAt
) {
    public record Line(String sku, int quantity, long unitPriceCents) {}

    public static OrderResponse from(Order o) {
        return new OrderResponse(
                o.getId(),
                o.getCustomerId(),
                o.getStatus(),
                o.getCurrency(),
                o.getTotalCents(),
                o.getItems().stream()
                        .map(i -> new Line(i.getSku(), i.getQuantity(), i.getUnitPriceCents()))
                        .toList(),
                o.getCreatedAt(),
                o.getUpdatedAt()
        );
    }
}
