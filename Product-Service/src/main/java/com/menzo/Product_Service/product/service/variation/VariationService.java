package com.menzo.Product_Service.product.service.variation;

import com.menzo.Product_Service.global.exception.CatalogException;
import com.menzo.Product_Service.global.exception.ErrorCode;
import com.menzo.Product_Service.product.common.Jpql;
import com.menzo.Product_Service.product.common.Text;
import com.menzo.Product_Service.product.common.Validators;
import com.menzo.Product_Service.product.dto.PageData;
import com.menzo.Product_Service.product.dto.variation.VariationRequests.VariationRequest;
import com.menzo.Product_Service.product.dto.variation.VariationResponses.VariationDetailResponse;
import com.menzo.Product_Service.product.dto.variation.VariationResponses.VariationResponse;
import com.menzo.Product_Service.product.dto.variation.VariationResponses.OptionResponse;
import com.menzo.Product_Service.product.entity.variation.Variation;
import com.menzo.Product_Service.product.entity.variation.VariationOption;
import com.menzo.Product_Service.repository.product.AttributeRepository;
import com.menzo.Product_Service.repository.product.CategoryRepository;
import com.menzo.Product_Service.repository.product.VariationOptionRepository;
import com.menzo.Product_Service.repository.product.VariationRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class VariationService {

    private final VariationUtilProvider util;
    private final VariationRepository variationRepo;
    private final VariationOptionRepository optionRepo;
    private final CategoryRepository categoryRepo;
    private final AttributeRepository attributeRepo;

    @PersistenceContext
    private EntityManager manager;


    //  ------------------------------------------------- command methods

    /**
     * Create new variation
     */
    @Transactional
    public VariationResponse createVariation(VariationRequest request) {
        //  sanitize & normalize variation name
        String name = Validators.name(
                "name",
                "Variation name",
                request.name(),
                2,
                40
        );
        String key = Text.normalizeKey(name);
        if (variationRepo.existsLiveName(key, OptionService.NONE)) {
            throw new CatalogException(ErrorCode.DUPLICATE_NAME, "'" + name + "' already exists.");
        }
        //  create & save new variation
        Variation variation = new Variation();
        variation.setVariationName(name);
        variation.setNameKey(key);
        variation.setActive(request.active() == null || request.active());
        saveVariation(variation);
        return util.toVariationResponse(variation, 0);
    }


    /**
     * Update variation
     */
    @Transactional
    public VariationResponse updateVariation(UUID vId, VariationRequest request) {
        Variation variation = util.isEditable(vId);
        String name = Validators.name(
                "name",
                "Variation name",
                request.name(),
                2,
                40
        );
        String key = Text.normalizeKey(name);
        if (variationRepo.existsLiveName(key, vId)) {
            throw new CatalogException(ErrorCode.DUPLICATE_NAME, "'" + name + "' already exists.");
        }
        variation.setVariationName(name);
        variation.setNameKey(key);
        if (request.active() != null) {
            variation.setActive(request.active());
        }
        saveVariation(variation);
        return util.toVariationResponse(variation, countOptions(vId));
    }


    /**
     * Update variation status
     */
    @Transactional
    public VariationResponse setVariationStatus(UUID vId, boolean active) {
        Variation variation = util.isEditable(vId);
        variation.setActive(active);
        return util.toVariationResponse(variation, countOptions(vId));
    }


    /**
     * Delete variation (soft)
     */
    @Transactional
    public void deleteVariation(UUID vId) {
        Variation variation = util.isEditable(vId);
        long subs = categoryRepo.countUsingVariation(vId);
        long prods = attributeRepo.countLiveUsingVariation(vId);
        //  throw if variation is in use (by sub-categories & products)
        if (subs > 0 || prods > 0) {
            throw new CatalogException(ErrorCode.IN_USE, "'" + variation.getVariationName() + "' is used by " + subs + " sub-categor"
                    + (subs == 1 ? "y" : "ies") + " and " + prods + " product" + (prods == 1 ? "" : "s") + ". Remove it from them first.");
        }
        LocalDateTime now = LocalDateTime.now();
        //  delete options first
        for (VariationOption o : optionRepo.findLiveByVariations(List.of(vId))) {
            o.setDeleted(true);
            o.setActive(false);
            o.setDeletedAt(now);
            o.setDeleteToken(Text.newDeleteToken());
        }
        //  delete variation
        variation.setDeleted(true);
        variation.setActive(false);
        variation.setDeletedAt(now);
        variation.setDeleteToken(Text.newDeleteToken());
        log.info("Variation soft-deleted, id={}", vId);
    }


    //  --------------------------------------------------------- query methods

    /**
     * Provide variations listing
     */
    @Transactional(readOnly = true)
    public PageData<VariationResponse> listVariations(String search,
                                                      Boolean active,
                                                      Integer pageNo,
                                                      Integer sizeNo) {
        //  normalize page & size
        int page = PageData.normalizePage(pageNo);
        int size = PageData.normalizeSize(sizeNo, 20, 100);

        //  building predicates
        Jpql query = new Jpql()
                .and("v.deleted = FALSE")
                .and("v.active = :active", "active", active);
        String s = Text.clean(search);
        if (s != null && !s.isEmpty()) {
            query.and("LOWER(v.variationName) LIKE :s escape '\\'",
                    "s",
                    "%" + Text.likeEscape(s.toLowerCase(Locale.ROOT)) + "%");
        }

        //  db access - get variations count & data
        long total = query.apply(manager.createQuery("SELECT COUNT(v) FROM Variation v" + query.where(), Long.class)).getSingleResult();
        List<Variation> variations = query.apply(manager.createQuery("SELECT v FROM Variation v" + query.where()
                        + " ORDER BY CASE WHEN v.systemKey IS NULL THEN 1 ELSE 0 END, v.variationName", Variation.class))
                .setFirstResult(page * size)
                .setMaxResults(size)
                .getResultList();
        Map<UUID, Long> optionCounts = multipleCountOptions(variations.stream()
                .map(Variation::getVariationId)
                .toList()
        );
        return PageData.of(
                variations.stream().map(v -> util.toVariationResponse(v, optionCounts.getOrDefault(v.getVariationId(), 0L))).toList(),
                page,
                size,
                total
        );
    }


    /**
     * Provide variation details for given variation ID (with options)
     */
    @Transactional(readOnly = true)
    public VariationDetailResponse variationDetails(UUID vId) {
        Variation variation = variation(vId);
        List<OptionResponse> opts = optionRepo.findLiveByVariations(List.of(vId)).stream()
                .map(o -> util.toOptionResponse(o, variation))
                .toList();
        return new VariationDetailResponse(util.toVariationResponse(variation, opts.size()), opts);
    }


    //  -------------------------------------------------------- helpers

    /**
     * save and flush variation
     */
    private void saveVariation(Variation variation) {
        try {
            variationRepo.saveAndFlush(variation);
        } catch (DataIntegrityViolationException ex) {
            throw new CatalogException(ErrorCode.DUPLICATE_NAME, "That variation was just added by someone else.", ex);
        }
    }


    /**
     * provide variation by variation ID
     */
    Variation variation(UUID vId) {
        return variationRepo.findLiveById(vId)
                .orElseThrow(() -> new CatalogException(ErrorCode.VARIATION_NOT_FOUND, "Variation not found."));
    }


    /**
     * provide option counts of given variation ID
     */
    private long countOptions(UUID vId) {
        return optionRepo.findLiveByVariations(List.of(vId)).size();
    }


    /**
     * provide option counts of given variation IDs:
     * List<variationId> -> Map<variationId, optionsCount>
     */
    private Map<UUID, Long> multipleCountOptions(List<UUID> vIds) {
        if (vIds.isEmpty()) {
            return Map.of();
        }
        //  grouping options by their variationId and getting their counts
        return optionRepo.findLiveByVariations(vIds).stream()
                .collect(Collectors.groupingBy(
                        option -> option.getVariation().getVariationId(),
                        Collectors.counting()
                ));
    }
}
