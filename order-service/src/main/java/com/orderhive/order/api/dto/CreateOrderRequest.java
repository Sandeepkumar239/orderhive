package com.orderhive.order.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.util.List;

public record CreateOrderRequest(
        @NotBlank @Size(max = 64) String customerId,
        @Size(min = 3, max = 3) String currency,
        @NotEmpty @Valid List<Line> items
) {
    public record Line(
            @NotBlank @Size(max = 64) String sku,
            @Min(1) int quantity,
            @Min(0) long unitPriceCents
    ) {}
}
