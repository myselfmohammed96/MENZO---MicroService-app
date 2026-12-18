package com.menzo.Product_Service.product.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public final class DraftDtos {

    private DraftDtos() {
    }

    /**
     * payload = the wizard's state exactly as the front end keeps it (any JSON object). step = wizard step the admin was on.
     */
    public record DraftRequest(
            @NotNull(message = "payload is required.")
            JsonNode payload,

            @Min(value = 1, message = "Step must be 1-5.")
            @Max(value = 5, message = "Step must be 1-5.")
            Integer step,

            @Size(max = 150, message = "Title is too long.")
            String title,

            @Size(max = 100, message = "Too many images.")
            List<UUID> stagedImageIds,

            Long version
    ) {
    }

    public record DraftSummary(
            UUID draftId,
            String title,
            int step,
            @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "dd-MM-yyyy HH:mm:ss")
            LocalDateTime updatedAt,
            @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "dd-MM-yyyy HH:mm:ss")
            LocalDateTime expiresAt
    ) {
    }

    /**
     * missingStagedImageIds: referenced images that expired or were removed; the form must ask for them again.
     */
    public record DraftResponse(
            UUID draftId,
            String title,
            int step,
            JsonNode payload,
            List<UUID> stagedImageIds,
            List<UUID> missingStagedImageIds,
            Long version,
            @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "dd-MM-yyyy HH:mm:ss")
            LocalDateTime updatedAt,
            @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "dd-MM-yyyy HH:mm:ss")
            LocalDateTime expiresAt
    ) {
    }
}
