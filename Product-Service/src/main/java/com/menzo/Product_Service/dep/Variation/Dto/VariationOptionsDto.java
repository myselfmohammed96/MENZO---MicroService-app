package com.menzo.Product_Service.dep.Variation.Dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Set;
import java.util.UUID;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class VariationOptionsDto {

    private UUID variationId;

    private String variationName;

    private Set<OptionDto> options;

}
