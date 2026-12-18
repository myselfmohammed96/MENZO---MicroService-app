package com.menzo.Product_Service.discount;

import com.example.productservice.catalog.common.*;
import com.example.productservice.commerce.config.CommerceProperties;
import com.example.productservice.commerce.discount.DiscountDtos.*;
import com.example.productservice.commerce.pricing.PriceResolver;
import com.menzo.Product_Service.repository.discount.DiscountRepository;
import com.menzo.Product_Service.repository.discount.DiscountTargetRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class DiscountService {

    private static final int PREVIEW_LIMIT = 5000;

    @PersistenceContext
    private EntityManager em;
    private final DiscountRepository discounts;
    private final DiscountTargetRepository targets;
    private final DiscountCache cache;
    private final CommerceProperties props;
    private final Clock clock;

    // ------------------------------------------------------------------ writes

    @Transactional
    public DiscountResponse create(UUID adminId, DiscountRequest r) {
        if (discounts.countLive() >= props.discount().maxLiveDiscounts()) {
            throw new CatalogException(CatalogErrorCode.LIMIT_REACHED, "There are too many discounts. Delete old ones first.");
        }
        Discount d = new Discount();
        d.setCreatedBy(adminId);
        apply(d, r, true);
        discounts.saveAndFlush(d);
        saveTargets(d, r.targetIds());
        cache.evict();
        log.info("Discount created id={} scope={} by={}", d.getDiscountId(), d.getScope(), adminId);
        return response(d);
    }

    @Transactional
    public DiscountResponse update(UUID id, DiscountRequest r) {
        Discount d = require(id);
        apply(d, r, false);
        discounts.saveAndFlush(d);
        targets.deleteByDiscount(id);
        targets.flush();
        saveTargets(d, r.targetIds());
        cache.evict();
        return response(d);
    }

    @Transactional
    public DiscountResponse setActive(UUID id, boolean active) {
        Discount d = require(id);
        d.setActive(active);
        discounts.saveAndFlush(d);
        cache.evict();
        return response(d);
    }

    @Transactional
    public void delete(UUID id) {
        discounts.findLiveById(id).ifPresent(d -> {
            d.setDeleted(true);
            d.setActive(false);
            d.setDeletedAt(LocalDateTime.now(clock));
            cache.evict();
        });
    }

    // ------------------------------------------------------------------ reads

    @Transactional(readOnly = true)
    public DiscountResponse get(UUID id) {
        return response(require(id));
    }

    @Transactional(readOnly = true)
    public PageData<DiscountResponse> list(String status, String scope, String kind, String search, Integer page, Integer size) {
        int sz = PageData.clampSize(size, 20, 100);
        int pg = PageData.clampPage(page);
        LocalDateTime now = LocalDateTime.now(clock);
        Jpql j = new Jpql().and("d.deleted = false");
        if (scope != null && !scope.isBlank()) {
            j.and("d.scope = :scope", "scope", parse(DiscountScope.class, scope, "scope"));
        }
        if (kind != null && !kind.isBlank()) {
            j.and("d.kind = :kind", "kind", parse(DiscountKind.class, kind, "kind"));
        }
        String term = Text.clean(search);
        if (term != null && !term.isEmpty()) {
            j.and("(lower(d.name) like :q escape '\\' or lower(d.label) like :q escape '\\')");
            j.param("q", "%" + Text.likeEscape(term.toLowerCase(Locale.ROOT)) + "%");
        }
        if (status != null && !status.isBlank() && !status.equalsIgnoreCase("ALL")) {
            switch (status.trim().toUpperCase(Locale.ROOT)) {
                case "RUNNING" -> j.and("d.active = true and d.startAt <= :now and (d.endAt is null or d.endAt > :now)").param("now", now);
                case "SCHEDULED" -> j.and("d.active = true and d.startAt > :now").param("now", now);
                case "EXPIRED" -> j.and("d.endAt is not null and d.endAt <= :now").param("now", now);
                case "INACTIVE" -> j.and("d.active = false");
                default -> throw CatalogException.invalid("status", "Use ALL, RUNNING, SCHEDULED, EXPIRED or INACTIVE.");
            }
        }
        long total = j.apply(em.createQuery("select count(d) from Discount d" + j.where(), Long.class)).getSingleResult();
        List<Discount> rows = j.apply(em.createQuery("select d from Discount d" + j.where() + " order by d.createdAt desc, d.discountId", Discount.class))
                .setFirstResult(pg * sz).setMaxResults(sz).getResultList();
        Map<UUID, List<TargetInfo>> targetInfo = targetInfos(rows);
        return PageData.of(rows.stream().map(d -> toResponse(d, targetInfo.getOrDefault(d.getDiscountId(), List.of()), now)).toList(), pg, sz, total);
    }

    /** "Why does this item cost what it costs?" - for support and for admins checking a price. */
    @Transactional(readOnly = true)
    public ItemExplain explain(UUID itemId) {
        Object[] row = em.createQuery("select i.itemId, v.variantId, v.color.optionId, i.size.optionId, p.productId, s.categoryId, c.categoryId, i.mrp, i.sellingPrice, i.minSellingPrice "
                + "from ProductItem i join i.variant v join v.product p join p.subCategory s join s.parentCategory c where i.itemId = :id", Object[].class)
                .setParameter("id", itemId).getResultStream().findFirst()
                .orElseThrow(() -> new CatalogException(CatalogErrorCode.ITEM_NOT_FOUND, "Size not found."));
        PriceResolver.Input in = input(row);
        DiscountMath.Outcome o = DiscountMath.resolve(in, cache.rules(), props.discount().maxPercentOfMrp(), props.discount().strategy());
        return new ItemExplain(itemId, in.mrp(), in.listPrice(), in.minSellingPrice(), DiscountMath.floor(in, props.discount().maxPercentOfMrp()), o.unitPrice(),
                DiscountMath.percentOffMrp(in.mrp(), o.unitPrice()), o.label(), o.discountId());
    }

    /** Dry run: nothing is saved. Shows how many items would get the discount and how many are held back by the seller's floor. */
    @Transactional(readOnly = true)
    public PreviewResponse preview(DiscountRequest r) {
        Discount d = new Discount();
        apply(d, r, true);
        validateTargets(d.getScope(), r.targetIds());
        Set<UUID> t = r.targetIds() == null ? Set.of() : new HashSet<>(r.targetIds());
        String where = switch (d.getScope()) {
            case GLOBAL -> "";
            case CATEGORY -> " and c.categoryId in :t";
            case SUB_CATEGORY -> " and s.categoryId in :t";
            case COLOR -> " and v.color.optionId in :t";
            case SIZE -> " and i.size.optionId in :t";
            case PRODUCT -> " and p.productId in :t";
            case ITEM -> " and i.itemId in :t";
        };
        var q = em.createQuery("select i.itemId, v.variantId, v.color.optionId, i.size.optionId, p.productId, s.categoryId, c.categoryId, i.mrp, i.sellingPrice, i.minSellingPrice "
                + "from ProductItem i join i.variant v join v.product p join p.subCategory s join s.parentCategory c "
                + "where i.deleted = false and v.deleted = false and p.deleted = false" + where, Object[].class);
        if (!where.isEmpty()) {
            q.setParameter("t", t);
        }
        List<Object[]> rows = q.setMaxResults(PREVIEW_LIMIT + 1).getResultList();
        boolean sampled = rows.size() > PREVIEW_LIMIT;
        if (sampled) {
            rows = rows.subList(0, PREVIEW_LIMIT);
        }
        DiscountMath.Rule rule = new DiscountMath.Rule(UUID.randomUUID(), d.getLabel(), d.getScope(), d.getType(), d.getValue(), d.getMaxDiscountAmount(), 0, null,
                d.getScope() == DiscountScope.GLOBAL ? Set.of() : t);
        long discounted = 0, clipped = 0, noRoom = 0;
        double sumPercent = 0;
        for (Object[] row : rows) {
            PriceResolver.Input in = input(row);
            DiscountMath.Outcome o = DiscountMath.resolve(in, List.of(rule), props.discount().maxPercentOfMrp(), props.discount().strategy());
            if (o.discountId() != null) {
                discounted++;
                sumPercent += DiscountMath.percentOffMrp(in.mrp(), o.unitPrice()) - DiscountMath.percentOffMrp(in.mrp(), in.listPrice());
            } else if (o.clippedByFloor()) {
                noRoom++;
            }
            if (o.clippedByFloor() && o.discountId() != null) {
                clipped++;
            }
        }
        List<String> warnings = new ArrayList<>();
        if (rows.isEmpty()) {
            warnings.add("No items match this discount.");
        }
        if (noRoom > 0) {
            warnings.add(noRoom + " item(s) are already at their lowest allowed price and will not get this discount.");
        }
        if (clipped > 0) {
            warnings.add(clipped + " item(s) will get a smaller discount than asked, to protect their minimum price.");
        }
        return new PreviewResponse(rows.size(), sampled, discounted, clipped, noRoom, discounted == 0 ? 0 : Math.round(sumPercent / discounted * 10) / 10.0, warnings);
    }

    // ------------------------------------------------------------------ internals

    private void apply(Discount d, DiscountRequest r, boolean creating) {
        d.setName(Validators.name("name", "Discount name", r.name(), 2, 100));
        d.setLabel(Validators.name("label", "Label", r.label(), 2, 60));
        d.setDescription(Validators.optionalText("description", "Description", r.description(), 500));
        d.setKind(r.kind() == null ? DiscountKind.GENERAL : r.kind());
        d.setType(r.type());
        BigDecimal value = r.value().setScale(2, java.math.RoundingMode.HALF_UP);
        if (r.type() == DiscountType.PERCENT && value.compareTo(props.discount().maxPercentValue()) > 0) {
            throw CatalogException.invalid("value", "A percentage discount can be at most " + props.discount().maxPercentValue().stripTrailingZeros().toPlainString() + "%.");
        }
        if (r.type() == DiscountType.PERCENT && value.compareTo(new BigDecimal("0.5")) < 0) {
            throw CatalogException.invalid("value", "A percentage discount must be at least 0.5%.");
        }
        d.setValue(value);
        d.setMaxDiscountAmount(r.maxDiscountAmount());
        d.setScope(r.scope());
        List<UUID> ids = r.targetIds() == null ? List.of() : r.targetIds().stream().distinct().toList();
        if (r.scope() == DiscountScope.GLOBAL && !ids.isEmpty()) {
            throw CatalogException.invalid("targetIds", "A global discount has no targets.");
        }
        if (r.scope() != DiscountScope.GLOBAL && ids.isEmpty()) {
            throw CatalogException.invalid("targetIds", "Choose at least one " + r.scope().name().toLowerCase(Locale.ROOT).replace('_', ' ') + ".");
        }
        if (ids.size() > props.discount().maxTargetsPerDiscount()) {
            throw CatalogException.invalid("targetIds", "At most " + props.discount().maxTargetsPerDiscount() + " targets per discount.");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime start = r.startAt() == null ? (creating ? now : d.getStartAt()) : r.startAt();
        if (r.endAt() != null && !r.endAt().isAfter(start)) {
            throw CatalogException.invalid("endAt", "The end must be after the start.");
        }
        if (creating && r.endAt() != null && !r.endAt().isAfter(now)) {
            throw CatalogException.invalid("endAt", "The end must be in the future.");
        }
        d.setStartAt(start);
        d.setEndAt(r.endAt());
        d.setPriority(r.priority() == null ? 0 : r.priority());
        d.setActive(r.active() == null || r.active());
        if (!creating || d.getDiscountId() != null) {
            validateTargets(r.scope(), ids);
        }
    }

    private void validateTargets(DiscountScope scope, List<UUID> ids) {
        if (scope == DiscountScope.GLOBAL || ids == null || ids.isEmpty()) {
            return;
        }
        List<UUID> unique = ids.stream().distinct().toList();
        String jpql = switch (scope) {
            case CATEGORY -> "select count(x) from ProductCategory x where x.categoryId in :ids and x.deleted = false and x.parentCategory is null";
            case SUB_CATEGORY -> "select count(x) from ProductCategory x where x.categoryId in :ids and x.deleted = false and x.parentCategory is not null";
            case COLOR -> "select count(x) from VariationOption x where x.optionId in :ids and x.deleted = false and x.variation.systemKey = 'COLOR'";
            case SIZE -> "select count(x) from VariationOption x where x.optionId in :ids and x.deleted = false and x.variation.systemKey = 'SIZE'";
            case PRODUCT -> "select count(x) from Product x where x.productId in :ids and x.deleted = false";
            case ITEM -> "select count(x) from ProductItem x where x.itemId in :ids and x.deleted = false";
            default -> null;
        };
        long found = em.createQuery(jpql, Long.class).setParameter("ids", unique).getSingleResult();
        if (found != unique.size()) {
            throw CatalogException.invalid("targetIds", (unique.size() - found) + " of the chosen " + scope.name().toLowerCase(Locale.ROOT).replace('_', ' ') + "(s) don't exist.");
        }
    }

    private void saveTargets(Discount d, List<UUID> ids) {
        if (ids == null) {
            return;
        }
        for (UUID id : ids.stream().distinct().toList()) {
            DiscountTarget t = new DiscountTarget();
            t.setDiscountId(d.getDiscountId());
            t.setTargetId(id);
            targets.save(t);
        }
        targets.flush();
    }

    private Discount require(UUID id) {
        return discounts.findLiveById(id).orElseThrow(() -> new CatalogException(CatalogErrorCode.PRODUCT_NOT_FOUND, "Discount not found."));
    }

    private DiscountResponse response(Discount d) {
        return toResponse(d, targetInfos(List.of(d)).getOrDefault(d.getDiscountId(), List.of()), LocalDateTime.now(clock));
    }

    private DiscountResponse toResponse(Discount d, List<TargetInfo> t, LocalDateTime now) {
        String status = !d.isActive() ? "INACTIVE" : d.getEndAt() != null && !d.getEndAt().isAfter(now) ? "EXPIRED" : d.getStartAt().isAfter(now) ? "SCHEDULED" : "RUNNING";
        return new DiscountResponse(d.getDiscountId(), d.getName(), d.getLabel(), d.getDescription(), d.getKind().name(), d.getType().name(), d.getValue(), d.getMaxDiscountAmount(),
                d.getScope().name(), t, d.getStartAt(), d.getEndAt(), d.getPriority(), d.isActive(), status, d.getVersion(), d.getCreatedAt());
    }

    private Map<UUID, List<TargetInfo>> targetInfos(List<Discount> rows) {
        if (rows.isEmpty()) {
            return Map.of();
        }
        List<DiscountTarget> all = targets.findByDiscounts(rows.stream().map(Discount::getDiscountId).toList());
        Map<UUID, String> names = new HashMap<>();
        Map<DiscountScope, Set<UUID>> idsByScope = new EnumMap<>(DiscountScope.class);
        Map<UUID, DiscountScope> scopeOf = rows.stream().collect(Collectors.toMap(Discount::getDiscountId, Discount::getScope));
        all.forEach(t -> idsByScope.computeIfAbsent(scopeOf.get(t.getDiscountId()), k -> new HashSet<>()).add(t.getTargetId()));
        idsByScope.forEach((scope, ids) -> {
            String jpql = switch (scope) {
                case CATEGORY, SUB_CATEGORY -> "select x.categoryId, x.categoryName from ProductCategory x where x.categoryId in :ids";
                case COLOR, SIZE -> "select x.optionId, x.optionValue from VariationOption x where x.optionId in :ids";
                case PRODUCT -> "select x.productId, x.productName from Product x where x.productId in :ids";
                case ITEM -> "select x.itemId, x.sku from ProductItem x where x.itemId in :ids";
                default -> null;
            };
            if (jpql != null) {
                em.createQuery(jpql, Object[].class).setParameter("ids", ids).getResultList().forEach(r -> names.put((UUID) r[0], (String) r[1]));
            }
        });
        Map<UUID, List<TargetInfo>> out = new HashMap<>();
        for (DiscountTarget t : all) {
            out.computeIfAbsent(t.getDiscountId(), k -> new ArrayList<>()).add(new TargetInfo(t.getTargetId(), names.get(t.getTargetId())));
        }
        return out;
    }

    private static PriceResolver.Input input(Object[] r) {
        return new PriceResolver.Input((UUID) r[0], (UUID) r[4], (UUID) r[1], (UUID) r[2], (UUID) r[3], (UUID) r[5], (UUID) r[6], (BigDecimal) r[7], (BigDecimal) r[8], (BigDecimal) r[9]);
    }

    private static <E extends Enum<E>> E parse(Class<E> type, String raw, String field) {
        try {
            return Enum.valueOf(type, raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw CatalogException.invalid(field, "Unknown " + field + ".");
        }
    }
}
