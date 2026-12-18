package com.menzo.Product_Service.discount;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public final class DiscountDtos {

    private DiscountDtos() {
    }

    /**
     * scope + targetIds: GLOBAL (no targets) | CATEGORY | SUB_CATEGORY | COLOR | SIZE (colour / size option ids) | PRODUCT | ITEM.
     * PERCENT: value 1-80 (configurable); maxDiscountAmount caps the rupees taken off one unit. FLAT: value = rupees off one unit.
     */
    public record DiscountRequest(
            @NotBlank(message = "Name is required.") @Size(max = 100, message = "Too long.") String name,
            @NotBlank(message = "Label is required.") @Size(min = 2, max = 60, message = "Label must be 2-60 characters.") String label,
            @Size(max = 500, message = "Description is too long.") String description,
            DiscountKind kind,
            @NotNull(message = "Type is required.") DiscountType type,
            @NotNull(message = "Value is required.") @DecimalMin(value = "0.01", message = "Value must be greater than 0.") @Digits(integer = 10, fraction = 2, message = "At most 2 decimals.") BigDecimal value,
            @DecimalMin(value = "0.01", message = "Cap must be greater than 0.") @Digits(integer = 10, fraction = 2, message = "At most 2 decimals.") BigDecimal maxDiscountAmount,
            @NotNull(message = "Scope is required.") DiscountScope scope,
            @Size(max = 200, message = "Too many targets.") List<UUID> targetIds,
            LocalDateTime startAt,
            LocalDateTime endAt,
            @Min(value = 0, message = "Priority must be 0-100.") @Max(value = 100, message = "Priority must be 0-100.") Integer priority,
            Boolean active) {
    }

    public record TargetInfo(UUID id, String name) {
    }

    public record DiscountResponse(
            UUID discountId, String name, String label, String description, String kind, String type, BigDecimal value, BigDecimal maxDiscountAmount,
            String scope, List<TargetInfo> targets,
            @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "dd-MM-yyyy HH:mm:ss") LocalDateTime startAt,
            @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "dd-MM-yyyy HH:mm:ss") LocalDateTime endAt,
            int priority, boolean active, String status, Long version,
            @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "dd-MM-yyyy HH:mm:ss") LocalDateTime createdAt) {
    }

    public record StatusRequest(@NotNull(message = "active is required.") Boolean active) {
    }

    /** What the discount would do today, before it goes live. */
    public record PreviewResponse(long itemsChecked, boolean sampled, long itemsDiscounted, long itemsClippedByFloor, long itemsWithNoRoom, double averagePercentOff,
                                  List<String> warnings) {
    }

    public record ItemExplain(UUID itemId, BigDecimal mrp, BigDecimal listPrice, BigDecimal minSellingPrice, BigDecimal floor, BigDecimal unitPrice, int percentOffMrp,
                              String appliedLabel, UUID appliedDiscountId) {
    }
}
