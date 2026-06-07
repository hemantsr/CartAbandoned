package com.example.cartabandoned.cart;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public class CartDtos {
    public record CreateCartRequest(@NotBlank String userId, @NotEmpty List<@Valid CartItemDto> items) {}

    public record UpdateCartItemsRequest(@NotNull List<@Valid CartItemDto> items) {}

    public record CartItemDto(
            @NotBlank String sku,
            @NotBlank String name,
            @Min(1) int quantity,
            @DecimalMin("0.0") BigDecimal unitPrice
    ) {}

    public record CartResponse(
            String id,
            String userId,
            CartStatus status,
            List<CartItemDto> items,
            Instant lastUpdatedAt,
            Instant createdAt
    ) {}
}
