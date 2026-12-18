package com.menzo.Product_Service.stock;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public final class StockDtos {

    private StockDtos() {
    }

    public record StockLine(
            @NotNull(message = "itemId is required.")
            UUID itemId,
            @Min(value = 1, message = "Quantity must be at least 1.")
            @Max(value = 1000, message = "Quantity is too large.")
            int quantity
    ) {
    }

    public record ReserveRequest(
            @NotBlank
            @Size(max = 64)
            String checkoutRef,
            @NotEmpty
            @Size(max = 100)
            List<@Valid StockLine> lines
    ) {
    }

    public record RefRequest(
            @NotBlank
            @Size(max = 64)
            String checkoutRef
    ) {
    }

    /** refKey makes the call safe to repeat: the same refKey adds the stock back only once. */
    public record RestockRequest(
            @NotBlank
            @Size(max = 100)
            String refKey,
            @NotEmpty
            @Size(max = 100)
            List<@Valid StockLine> lines
    ) {
    }

    public record ReserveResult(
            String checkoutRef,
            List<StockLine> lines,
            LocalDateTime expiresAt
    ) {
    }
}
