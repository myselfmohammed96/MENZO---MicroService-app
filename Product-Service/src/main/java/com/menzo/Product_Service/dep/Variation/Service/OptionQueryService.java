package com.menzo.Product_Service.dep.Variation.Service;

import com.menzo.Product_Service.dep.GlobalComponents.CustomAnnotations.Annotations.EnableOptionFilter;
import com.menzo.Product_Service.dep.GlobalComponents.CustomAnnotations.Annotations.EnableVariationFilter;
import com.menzo.Product_Service.dep.Variation.Dto.OptionDto;
import com.menzo.Product_Service.dep.Variation.Dto.VariationOptionsDto;
import com.menzo.Product_Service.dep.Variation.Entity.Variation;
import com.menzo.Product_Service.dep.Variation.Entity.VariationOption;
import com.menzo.Product_Service.dep.Variation.Repository.VariationOptionsRepository;
import com.menzo.Product_Service.dep.Variation.Repository.VariationsRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class OptionQueryService {

    private static final Logger logger = LoggerFactory.getLogger(OptionQueryService.class);

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private VariationsRepository variationsRepo;

    @Autowired
    private VariationOptionsRepository optionsRepo;

    @Autowired
    private VariationQueryService variationQueryService;


    /*
     *
     *   Get options by variation name
     *
     */
    public List<String> getOptionsByVariationName(Long categoryId, String variationName) {
        if (categoryId == null) {
            List<OptionDto> optionsDtoList = variationsRepo.findOptionsByVariationName(variationName);
            return optionsDtoList.stream()
                    .map(OptionDto::getOptionValue)
                    .collect(Collectors.toList());
        } else {
            return null;
        }
    }


    /*
     *
     *   Get options by list of IDs
     *
     */
    public List<VariationOption> getOptionsByIds(List<UUID> idList) {
        return optionsRepo.findByOptionIdIn(idList);
    }


    /*
     *
     *   Get option by ID
     *
     */
//    public VariationOption getOptionById(Long id) {
//        return optionsRepo.findById(id)
//                .orElseThrow(() -> new EntityNotFoundException("No variation option found for Option ID: " + id));
//    }


    /*
     *
     *   Get variation option by ID - with validating the variation name
     *   used to get color option by ID - with validating that it is indeed a color option
     *
     */
    public VariationOption getOptionByIdAndVariationName(UUID optionId, String variationName) {

        //  fetch variation
        Variation variation = variationsRepo.findByVariationNameIgnoreCase(variationName)
                .orElseThrow(() -> new EntityNotFoundException("Variation not found with name: " + variationName));

        logger.info("Returning '{}' variation option for option ID: {}", variationName, optionId);
        return variation.getOptions().stream()
                .filter(opt -> Objects.equals(opt.getOptionId(), optionId))
                .findFirst()
                .orElseThrow(() -> new EntityNotFoundException("'" + variationName + "' option not found with ID: " + optionId));
    }


    /*
     *
     *  Get list of variation options by variation ID
     *
     */
    @Transactional
    @EnableVariationFilter
    @EnableOptionFilter
    public VariationOptionsDto getOptionsByVariationId(UUID variationId) {

        //  fetching variation
        Variation variation = variationsRepo.findById(variationId)
                .orElseThrow(() -> new EntityNotFoundException("Variation not found with ID: " + variationId));

        //  enabling filter to exclude soft deleted options
//        Session session = entityManager.unwrap(Session.class);
//        session.enableFilter("optionActiveFilter")
//                .setParameter("isDeleted", false);

        //  fetching options
        List<VariationOption> options = optionsRepo.findByVariation_VariationId(variationId);
        if (variation.getVariationName().equals("Colors")) {
            Set<OptionDto> optionDtos = options.stream().map(opt ->
                    OptionDto.builder()
                            .optionId(opt.getOptionId())
                            .optionValue(opt.getOptionValue())
                            .colorCodeHex(opt.getColorCode().getColorHexCode())
                            .build()
            ).collect(Collectors.toSet());

            return VariationOptionsDto.builder()
                    .variationName(variation.getVariationName())
                    .options(optionDtos)
                    .build();

        } else {
            Set<OptionDto> optionDtos = options.stream().map(opt ->
                    OptionDto.builder()
                            .optionId(opt.getOptionId())
                            .optionValue(opt.getOptionValue())
                            .build()
            ).collect(Collectors.toSet());

            return VariationOptionsDto.builder()
                    .variationName(variation.getVariationName())
                    .options(optionDtos)
                    .build();
        }
    }


    /*
     *
     *   Get list of option IDs by variation name
     *
     */
    @Transactional
    public List<UUID> getOptionIdsByVariation(String variationName) {
        return variationQueryService.getVariationWithOptionsByVariationName(variationName).getOptions()
                .stream()
                .map(OptionDto::getOptionId)
                .collect(Collectors.toList());
    }

}
