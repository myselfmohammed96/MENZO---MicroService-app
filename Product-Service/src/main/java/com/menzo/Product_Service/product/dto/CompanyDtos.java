package com.menzo.Product_Service.product.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.UUID;

public final class CompanyDtos {

    private CompanyDtos() {
    }

    public record CompanyRequest(
            @NotBlank(message = "Company name is required.")
            @Size(max = 120, message = "Too long.")
            String name,

            @Size(max = 300, message = "Address must be at most 300 characters.")
            String address
    ) {
    }

    public record CompanyResponse(
            UUID companyId,
            String name,
            String address,
            boolean active,
            @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "dd-MM-yyyy HH:mm:ss")
            LocalDateTime createdAt
    ) {
    }

    public record CountryRequest(
            @NotBlank(message = "Country name is required.")
            @Size(max = 100, message = "Too long.")
            String name
    ) {
    }
}
