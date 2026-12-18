package com.menzo.Product_Service.product.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public final class ImageDtos {

    private ImageDtos() {
    }

    public record StagedImageResponse(
            UUID stagedImageId,
            String url,
            String thumbUrl,
            Integer width,
            Integer height
    ) {
    }

    /** stagedImageId from the staging upload; primary: at most one true (the first image is primary if none is marked). */
    public record ImageRef(
            @NotNull(message = "stagedImageId is required.")
            UUID stagedImageId,
            Boolean primary
    ) {
    }

    public record AddImagesRequest(
            @NotEmpty(message = "Choose at least one image.")
            @Size(max = 9, message = "At most 9 images.")
            List<@Valid ImageRef> images
    ) {
    }

    /** Full new order (all image ids of the variant, first = shown first) and which one is primary. */
    public record ReorderRequest(
            @NotEmpty(message = "orderedImageIds is required.")
            List<UUID> orderedImageIds,
            UUID primaryImageId
    ) {
    }

    public record ImageResponse(
            UUID imageId,
            String url,
            String thumbUrl,
            int order,
            boolean primary,
            Integer width,
            Integer height
    ) {
    }
}
