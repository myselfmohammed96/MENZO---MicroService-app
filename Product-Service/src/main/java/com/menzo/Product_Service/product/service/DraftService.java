package com.menzo.Product_Service.product.service;

//import com.example.productservice.catalog.common.*;
import com.menzo.Product_Service.global.config.CatalogProperties;
//import com.example.productservice.catalog.dto.DraftDtos.*;
import com.menzo.Product_Service.global.exception.CatalogException;
import com.menzo.Product_Service.global.exception.ErrorCode;
import com.menzo.Product_Service.product.common.Text;
import com.menzo.Product_Service.product.dto.DraftDtos;
import com.menzo.Product_Service.product.entity.product.ProductDraft;
import com.menzo.Product_Service.product.entity.product.StagedImage;
import com.menzo.Product_Service.repository.product.DraftRepository;
import com.menzo.Product_Service.repository.product.StagedImageRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * "Save the add-product form and continue later". The payload is opaque JSON owned by the front end (no product rules are applied until
 * the real create call). Images referenced by a draft are kept alive: every save pushes their expiry forward.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DraftService {

    private final DraftRepository drafts;
    private final StagedImageRepository stagedImages;
    private final CatalogProperties props;
    private final ObjectMapper mapper;
    private final Clock clock;


    /**
     *
     */
    @Transactional(readOnly = true)
    public List<DraftDtos.DraftSummary> list(UUID adminId) {
        return drafts.findActiveByAdmin(adminId, now()).stream()
                .map(d -> new DraftDtos.DraftSummary(d.getDraftId(), d.getTitle(), d.getStep(), d.getUpdatedAt(), d.getExpiresAt())).toList();
    }


    /**
     *
     */
    @Transactional
    public DraftDtos.DraftResponse get(UUID adminId, UUID draftId) {
        ProductDraft d = owned(adminId, draftId);
        return response(d, adminId);
    }


    /**
     *
     */
    @Transactional
    public DraftDtos.DraftResponse create(UUID adminId, DraftDtos.DraftRequest r) {
        if (drafts.countActive(adminId, now()) >= props.maxDraftsPerAdmin()) {
            throw new CatalogException(ErrorCode.LIMIT_REACHED, "You can keep at most " + props.maxDraftsPerAdmin() + " drafts. Delete an old one first.");
        }
        ProductDraft d = new ProductDraft();
        d.setAdminId(adminId);
        fill(d, r, adminId);
        drafts.saveAndFlush(d);
        return response(d, adminId);
    }


    /**
     *
     */
    @Transactional
    public DraftDtos.DraftResponse update(UUID adminId, UUID draftId, DraftDtos.DraftRequest r) {
        ProductDraft d = owned(adminId, draftId);
        if (r.version() != null && !r.version().equals(d.getVersion())) {
            throw new CatalogException(ErrorCode.VERSION_CONFLICT, "This draft was saved from another window. Reload it before saving again.");
        }
        fill(d, r, adminId);
        drafts.saveAndFlush(d);
        return response(d, adminId);
    }


    /**
     *
     */
    @Transactional
    public void delete(UUID adminId, UUID draftId) {
        drafts.findActiveOwned(draftId, adminId, now()).ifPresent(drafts::delete);       // idempotent
    }


    /**
     *
     */
    @Transactional
    public int purgeExpired(int batch) {
        List<ProductDraft> expired = drafts.findExpired(now(), org.springframework.data.domain.PageRequest.of(0, batch));
        drafts.deleteAll(expired);
        return expired.size();
    }

    // ------------------------------------------------------------------


    /**
     *
     */
    private void fill(ProductDraft d, DraftDtos.DraftRequest r, UUID adminId) {
        JsonNode payload = r.payload();
        if (payload == null || !payload.isObject()) {
            throw CatalogException.invalid("payload", "payload must be a JSON object.");
        }
        String json;
        try {
            json = mapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            throw CatalogException.invalid("payload", "payload is not valid JSON.");
        }
        if (json.getBytes(StandardCharsets.UTF_8).length > props.maxDraftSize().toBytes()) {
            throw CatalogException.invalid("payload", "The draft is too large to save.");
        }
        Set<UUID> ids = r.stagedImageIds() == null ? Set.of() : new LinkedHashSet<>(r.stagedImageIds());
        d.setTitle(Optional.ofNullable(Text.clean(r.title())).filter(t -> !t.isEmpty()).map(t -> t.length() > 150 ? t.substring(0, 150) : t)
                .orElseGet(() -> titleFrom(payload)));
        d.setStep(r.step() == null ? 1 : r.step());
        d.setPayload(json);
        d.setStagedImageIds(ids.stream().map(UUID::toString).collect(Collectors.joining(",")));
        d.setExpiresAt(now().plus(props.draftTtl()));
        keepAlive(ids, adminId);
    }


    /**
     *
     */
    /** Referenced images (still owned and unexpired) get a fresh expiry, so a draft never loses its pictures silently. */
    private void keepAlive(Collection<UUID> ids, UUID adminId) {
        if (ids.isEmpty()) {
            return;
        }
        LocalDateTime until = now().plus(props.stagedImageTtl());
        for (StagedImage s : stagedImages.findOwned(ids, adminId)) {
            if (s.getExpiresAt().isAfter(now()) && s.getExpiresAt().isBefore(until)) {
                s.setExpiresAt(until);
            }
        }
    }


    /**
     *
     */
    private DraftDtos.DraftResponse response(ProductDraft d, UUID adminId) {
        List<UUID> ids = parseIds(d.getStagedImageIds());
        List<UUID> missing = new ArrayList<>(ids);
        if (!ids.isEmpty()) {
            Set<UUID> alive = stagedImages.findOwned(ids, adminId).stream().filter(s -> s.getExpiresAt().isAfter(now())).map(StagedImage::getStagedImageId).collect(Collectors.toSet());
            missing.removeAll(alive);
            keepAlive(alive, adminId);
        }
        JsonNode payload;
        try {
            payload = mapper.readTree(d.getPayload());
        } catch (JsonProcessingException e) {
            log.error("Draft {} has unreadable payload", d.getDraftId(), e);
            payload = mapper.createObjectNode();
        }
        return new DraftDtos.DraftResponse(d.getDraftId(), d.getTitle(), d.getStep(), payload, ids, missing, d.getVersion(), d.getUpdatedAt(), d.getExpiresAt());
    }


    /**
     *
     */
    private List<UUID> parseIds(String csv) {
        if (csv == null || csv.isBlank()) {
            return List.of();
        }
        List<UUID> out = new ArrayList<>();
        for (String s : csv.split(",")) {
            try {
                out.add(UUID.fromString(s.trim()));
            } catch (IllegalArgumentException ignored) {
                // skip corrupt entry
            }
        }
        return out;
    }


    /**
     *
     */
    private String titleFrom(JsonNode payload) {
        for (String key : new String[]{"name", "productName"}) {
            JsonNode n = payload.path(key);
            if (n.isTextual() && !n.asText().isBlank()) {
                String t = Text.clean(n.asText());
                return t.length() > 150 ? t.substring(0, 150) : t;
            }
        }
        return "Untitled product";
    }


    /**
     *
     */
    private ProductDraft owned(UUID adminId, UUID draftId) {
        return drafts.findActiveOwned(draftId, adminId, now()).orElseThrow(() -> new CatalogException(ErrorCode.DRAFT_NOT_FOUND, "Draft not found or expired."));
    }


    /**
     *
     */
    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
