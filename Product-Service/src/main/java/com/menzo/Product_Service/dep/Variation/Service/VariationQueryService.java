package com.menzo.Product_Service.dep.Variation.Service;

import com.menzo.Product_Service.dep.Enum.Components;
import com.menzo.Product_Service.dep.GlobalComponents.CustomAnnotations.Annotations.EnableOptionFilter;
import com.menzo.Product_Service.dep.GlobalComponents.CustomAnnotations.Annotations.EnableVariationFilter;
import com.menzo.Product_Service.dep.GlobalComponents.Constants.DbConstant;
import com.menzo.Product_Service.Variation.Dto.*;
import com.menzo.Product_Service.dep.Variation.Dto.OptionDto;
import com.menzo.Product_Service.dep.Variation.Dto.VariationDto;
import com.menzo.Product_Service.dep.Variation.Dto.VariationOptionsDto;
import com.menzo.Product_Service.dep.Variation.Entity.Variation;
import com.menzo.Product_Service.dep.Variation.Entity.VariationOption;
import com.menzo.Product_Service.dep.Variation.Repository.VariationOptionsRepository;
import com.menzo.Product_Service.dep.Variation.Repository.VariationsRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.PersistenceContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class VariationQueryService {

    private static final Logger logger = LoggerFactory.getLogger(VariationQueryService.class);

    @Autowired
    private VariationsRepository variationsRepo;

    @Autowired
    private VariationOptionsRepository optionsRepo;

    @PersistenceContext
    private EntityManager entityManager;


    /*
     *
     *   Get all variations
     *   With variation options
     *
     */
    @Transactional
    @EnableVariationFilter
    @EnableOptionFilter
    public List<VariationOptionsDto> getAllVariationsWithOptions() {

        //  fetch all variations
        List<Variation> variations = variationsRepo.findAll();

        //  enabling filter to exclude soft deleted options
//        Session session = entityManager.unwrap(Session.class);
//        session.enableFilter("optionActiveFilter")
//                .setParameter("isDeleted", false);

        //  build variations list with options
        List<VariationOptionsDto> variationsList = new ArrayList<>();
        for (Variation v : variations) {
            Set<OptionDto> options = new HashSet<>();
            for (VariationOption option : v.getOptions()) {
                OptionDto optionDto = OptionDto.builder()
                        .optionId(option.getOptionId())
                        .optionValue(option.getOptionValue())
                        .build();
                options.add(optionDto);
            }
            VariationOptionsDto variationDto = VariationOptionsDto.builder()
                    .variationId(v.getVariationId())
                    .variationName(v.getVariationName())
                    .options(options)
                    .build();
            variationsList.add(variationDto);
        }
        return variationsList;
    }


    /*
     *
     *   Get all variations
     *   Without variation options
     *
     */
    @Transactional
    @EnableVariationFilter
    public List<VariationDto> getAllVariationsWithoutOptions() {
//        Session session = entityManager.unwrap(Session.class);
//        session.enableFilter("variationActiveFilter")
//                .setParameter("isDeleted", false);

        //  fetch variations
        List<Variation> variations = variationsRepo.findAll();

        return variations.stream()
                .map(v -> new VariationDto(
                        v.getVariationId(),
                        v.getVariationName(),
                        v.getCreatedAt())
                ).collect(Collectors.toList());
    }


    /*
     *
     *   Get all variations and options
     *   Associated with sub-category
     *   Identified by sub-category ID
     *
     *
     */
    @Transactional
    public List<VariationOptionsDto> getAllVariationsWithOptionsByCategory(Components componentType,
                                                                           UUID componentId) {
        Map<UUID, VariationOptionsDto> variationMap = new HashMap<>();

        //  fetching data with sub-category ID
        List<Object[]> rows;
        if (componentType.equals(Components.CATEGORY)) {
            rows = variationsRepo.findAllByCategoryId(
                    DbConstant.TRUE,
                    DbConstant.FALSE,
                    DbConstant.TRUE,
                    DbConstant.FALSE,
                    DbConstant.TRUE,
                    DbConstant.FALSE,
                    DbConstant.TRUE,
                    DbConstant.FALSE,
                    true,
                    componentId
            );
        } else if (componentType.equals(Components.SUB_CATEGORY)) {
            rows = variationsRepo.findAllByCategoryId(
                    DbConstant.TRUE,
                    DbConstant.FALSE,
                    DbConstant.TRUE,
                    DbConstant.FALSE,
                    DbConstant.TRUE,
                    DbConstant.FALSE,
                    DbConstant.TRUE,
                    DbConstant.FALSE,
                    false,
                    componentId
            );
        } else {
            throw new IllegalArgumentException("Invalid componentType. must be 'CATEGORY' or 'SUB-CATEGORY': " + componentType);
        }

        //  organizing data in dto
        rows.stream()
                .filter(row -> {
                    String variationName = (String) row[1];
                    return (!variationName.equals("Colors") && !variationName.equals("Size"));
                })
                .forEach(row -> {
                    UUID variationId = (UUID) row[0];
                    String variationName = (String) row[1];
                    UUID optionId = (UUID) row[2];
                    String optionValue = (String) row[3];

                    VariationOptionsDto variation = variationMap.computeIfAbsent(variationId, id -> {
                        VariationOptionsDto v = VariationOptionsDto.builder()
                                .variationId(id)
                                .variationName(variationName)
                                .build();
                        return v;
                    });
                    OptionDto option = OptionDto.builder()
                            .optionId(optionId)
                            .optionValue(optionValue)
                            .build();
                    Set<OptionDto> opt = variation.getOptions() != null
                            ? variation.getOptions()
                            : new HashSet<OptionDto>();
                    opt.add(option);
                    variation.setOptions(opt);
                });
        return new ArrayList<>(variationMap.values());
    }


    /*
     *
     *   Get sizes or colors
     *   ## better to make this as a supplier.. fetching variation for "Size" explicitly
     *   ## filter for isDeleted false content
     *
     */
    @Transactional
    @EnableVariationFilter
    @EnableOptionFilter
    public VariationOptionsDto getVariationWithOptionsByVariationName(String variationName) {

        //  fetching variation by variation name
        Variation variation = variationsRepo.findByVariationNameIgnoreCase(variationName)
                .orElseThrow(() -> new EntityNotFoundException("Entity not found for variation: " + variationName));

        //  building nested object for variation & the options
        VariationOptionsDto variationWithSizeList = VariationOptionsDto.builder()
                .variationId(variation.getVariationId())
                .variationName(variation.getVariationName())
                .build();

        //  extracting options
        if (variation.getVariationName().equals("Colors")) {
            Set<OptionDto> options = variation.getOptions().stream()
                    .map(opt -> OptionDto.builder()
                            .optionId(opt.getOptionId())
                            .optionValue(opt.getOptionValue())
                            .colorCodeHex(opt.getColorCode().getColorHexCode())
                            .build()
                    ).collect(Collectors.toSet());
            variationWithSizeList.setOptions(options);
        } else {
            Set<OptionDto> options = variation.getOptions().stream()
                    .map(opt -> OptionDto.builder()
                            .optionId(opt.getOptionId())
                            .optionValue(opt.getOptionValue())
                            .build()
                    ).collect(Collectors.toSet());
            variationWithSizeList.setOptions(options);
        }
        return variationWithSizeList;
    }


    /*
     *
     *   Get set of variations
     *   Variations identified by set of variation IDs
     *
     */
    @Transactional
    @EnableVariationFilter
    public Set<Variation> getVariationSetByIds(Set<UUID> ids) {
        List<Variation> variations = variationsRepo.findAllById(ids);
        return new HashSet<>(variations);
    }
}
