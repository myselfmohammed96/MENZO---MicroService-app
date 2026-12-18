package com.menzo.Product_Service.product.service;

import com.menzo.Product_Service.global.exception.CatalogException;
import com.menzo.Product_Service.product.common.Jpql;
import com.menzo.Product_Service.product.common.Text;
import com.menzo.Product_Service.product.dto.FilterDtos.AdminFilter;
import com.menzo.Product_Service.product.dto.FilterDtos.PublicFilter;
import com.menzo.Product_Service.product.dto.PageData;
import com.menzo.Product_Service.global.config.CatalogProperties;
import com.menzo.Product_Service.product.dto.ApprovalStatus;
import com.menzo.Product_Service.product.dto.product.response.admin.AdminProductPage;
import com.menzo.Product_Service.product.dto.product.response.admin.AdminProductRow;
import com.menzo.Product_Service.product.dto.product.response.customer.ProductCustomerResponses.PublicProductRow;
import com.menzo.Product_Service.product.dto.product.response.customer.ProductCustomerResponses.PublicProductPage;
import com.menzo.Product_Service.product.dto.product.response.customer.ProductCustomerResponses.ProductFilters;
import com.menzo.Product_Service.product.dto.product.response.customer.ProductCustomerResponses.FilterOption;
import com.menzo.Product_Service.product.dto.product.response.customer.ProductCustomerResponses.Swatch;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Product listings
 *  - contains images/swatches
 *  - aggregates (price range, stock, colors) are computed in DB
 */
@Service
@RequiredArgsConstructor
public class ProductQueryService {

    @PersistenceContext
    private EntityManager manager;
    private final CatalogProperties props;

    private static final String VISIBLE = """ 
            p.deleted = FALSE 
            AND p.active = TRUE 
            AND p.approvalStatus = :approved 
            AND s.deleted = FALSE 
            AND s.active = TRUE 
            AND c.deleted = FALSE 
            AND c.active = TRUE 
            """;
    private static final String LIVE_JOINS = """ 
            JOIN p.subCategory s 
            JOIN s.parentCategory c 
            JOIN ProductVariant v ON v.product = p 
                AND v.deleted = FALSE 
                AND v.active = TRUE 
            JOIN ProductItem i ON i.variant = v 
                AND i.deleted = FALSE 
                AND i.active = TRUE 
            """;


    //  ---------------------------------------------------------------------- admin

    /**
     * Provides admin product listing
     */
    @Transactional(readOnly = true)
    public AdminProductPage adminList(AdminFilter filter) {
        int size = PageData.normalizeSize(filter.size(), 10, 100);
        int page = PageData.normalizePage(filter.page());
        ApprovalStatus status = parseStatus(filter.approvalStatus());

        Jpql base = adminWhere(filter);
        Jpql main = adminWhere(filter)
                .and("p.approvalStatus = :st", "st", status);

        //  get page tab counts: every tab has its count, ignoring the provided approval filter
        Map<String, Long> counts = new LinkedHashMap<>();
        counts.put("ALL", 0L);
        for (ApprovalStatus s : ApprovalStatus.values()) {
            counts.put(s.name(), 0L);
        }
        @SuppressWarnings("unchecked")
        List<Object[]> grouped = base.apply(manager.createQuery("SELECT p.approvalStatus, COUNT(p) FROM Product p JOIN p.subCategory s JOIN s.parentCategory c"
                + base.where() + " GROUP BY p.approvalStatus")).getResultList();
        long all = 0;
        for (Object[] g : grouped) {
            counts.put(((ApprovalStatus) g[0]).name(), (Long) g[1]);
            all += (Long) g[1];
        }
        counts.put("ALL", all);

        //  get total products count
        long totalProducts = main.apply(manager.createQuery("SELECT COUNT(p) FROM Product p JOIN p.subCategory s JOIN s.parentCategory c" + main.where(), Long.class)).getSingleResult();

        String select = """
                SELECT 
                    p.productId, 
                    p.productName, 
                    p.productCode, 
                    c.categoryName, 
                    s.categoryName, 
                    MIN(i.sellingPrice), 
                    MAX(i.sellingPrice), 
                    MIN(i.qtyInStock), 
                    MAX(i.qtyInStock), 
                    COALESCE(SUM(i.qtyInStock), 0), 
                    COUNT(DISTINCT v.variantId), 
                    p.active, 
                    p.approvalStatus, 
                    p.createdAt, 
                    MIN(v.createdAt), 
                    MAX(v.createdAt) 
                FROM Product p 
                    JOIN p.subCategory s 
                    JOIN s.parentCategory c 
                    LEFT JOIN ProductVariant v ON v.product = p AND v.deleted = FALSE 
                    LEFT JOIN ProductItem i ON i.variant = v ADN i.deleted = FALSE 
                """;
        String group = """
                 GROUP BY 
                    p.productId, 
                    p.productName, 
                    p.productCode, 
                    c.categoryName, 
                    s.categoryName, 
                    p.active, 
                    p.approvalStatus, 
                    p.createdAt 
                """;

        //  get product rows
        Query query = main.apply(manager.createQuery(select + main.where() + group + adminOrder(filter.sort())));
        query.setFirstResult(page * size).setMaxResults(size);
        @SuppressWarnings("unchecked")
        List<Object[]> productRows = query.getResultList();

        //  get product icon images
        List<UUID> productIds = productRows.stream()
                .map(r -> (UUID) r[0])
                .toList();
        Map<UUID, String> icons = productIds.isEmpty()
                ? Map.of()
                : icons(productIds);

        //  build admin product rows
        List<AdminProductRow> out = new ArrayList<>();
        for (Object[] r : productRows) {
            UUID id = (UUID) r[0];
            out.add(new AdminProductRow(
                    id,
                    (String) r[1],
                    (String) r[2],
                    (String) r[3],
                    (String) r[4],
                    (BigDecimal) r[5],
                    (BigDecimal) r[6],
                    (Integer) r[7],
                    (Integer) r[8],
                    ((Number) r[9]).longValue(),
                    ((Number) r[10]).longValue(),
                    Boolean.TRUE.equals(r[11]) ? "ACTIVE" : "INACTIVE",
                    ((ApprovalStatus) r[12]).name(),
                    icons.get(id),
                    (LocalDateTime) r[14],
                    (LocalDateTime) r[15],
                    (LocalDateTime) r[13]
            ));
        }

        //  paginate & return the data
        PageData<AdminProductRow> pd = PageData.of(out, page, size, totalProducts);
        return new AdminProductPage(
                pd.items(),
                pd.page(),
                pd.size(),
                pd.totalItems(),
                pd.totalPages(),
                counts
        );
    }


    //  ---------------------------------------------------------------------- admin helpers

    /**
     * add predicates to the admin WHERE clause
     * predicates for:
     * - product live & active
     * - parent & sub categories
     * - search query
     */
    private Jpql adminWhere(AdminFilter filter) {
        //  adding predicates for product delete, parent & sub category IDs and product active status
        Jpql jpql = new Jpql().and("p.deleted = FALSE");
        jpql.and("c.parentCategoryId = :cid", "cid", filter.categoryId());      //  TODO: review this.. c.parentCategoryId
        jpql.and("s.parentCategoryId = :sid", "sid", filter.subCategoryId());
        jpql.and("p.active = :active", "active", filter.active());

        //  search applied for: productName, productCode, every variant super SKU of the product
        String searchQuery = Text.clean(filter.search());
        if (searchQuery != null && !searchQuery.isEmpty()) {
            jpql.and("""
                    (
                        LOWER(p.productName) LIKE :q escape '\\' 
                        OR LOWER(p.productCode) LIKE :q escape '\\' 
                        OR EXISTS (
                            SELECT 1 FROM ProductVariant sv 
                                WHERE sv.product = p 
                                    AND sv.deleted = false 
                                    AND LOWER(sv.superSku) LIKE :q escape '\\'
                        )
                    )
                    """);
            jpql.param("q", "%" + Text.likeEscape(searchQuery.toLowerCase(Locale.ROOT)) + "%");
        }
        return jpql;
    }


    /**
     * provide sorting order, for admin sorting preference
     */
    private String adminOrder(String sort) {
        String key = sort == null ? "newest" : sort.trim().toLowerCase(Locale.ROOT);
        String by = switch (key) {
            case "oldest" -> "p.createdAt ASC";
            case "name_asc" -> "p.productName ASC";
            case "name_desc" -> "p.productName DESC";
            case "price_asc" -> "MIN(i.sellingPrice) ASC";
            case "price_desc" -> "MAX(i.sellingPrice) DESC";
            case "stock_asc" -> "COALESCE(SUM(i.qtyInStock), 0) ASC";
            case "stock_desc" -> "COALESCE(SUM(i.qtyInStock), 0) DESC";
            default -> "p.createdAt DESC";
        };
        return " ORDER BY " + by + ", p.productId";
    }


    /**
     * Provide ApprovalStatus enum for String
     */
    private ApprovalStatus parseStatus(String status) {
        if (status == null || status.isBlank() || status.equalsIgnoreCase("ALL")) {
            return null;
        }
        try {
            return ApprovalStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw CatalogException.invalid("approvalStatus", "Use ALL, PENDING_APPROVAL, APPROVED or REJECTED.");
        }
    }


    /**
     * provide product icon images for admin listing:
     * first color's primary image (thumb) for each product
     */
    private Map<UUID, String> icons(Collection<UUID> productIds) {
        @SuppressWarnings("unchecked")
        List<Object[]> iconRows = manager.createQuery("""
                        SELECT 
                            v.product.productId, 
                            img.thumbUrl 
                        FROM ProductVariant v 
                        JOIN ProductImage img ON img.variant = v AND img.primaryImage = TRUE 
                        WHERE v.product.productId IN :ids 
                            AND v.deleted = FALSE 
                        ORDER BY v.createdAt ASC
                        """).setParameter("ids", productIds)
                .getResultList();
        Map<UUID, String> icons = new HashMap<>();
        for (Object[] r : iconRows) {
            icons.putIfAbsent((UUID) r[0], (String) r[1]);
        }
        return icons;
    }


    //  ----------------------------------------------------------------------------- customer

    /**
     * Provides public product listing
     */
    @Transactional(readOnly = true)
    public PublicProductPage publicList(PublicFilter filter) {
        int size = PageData.normalizeSize(filter.size(), 20, 60);
        int page = PageData.normalizePage(filter.page());

        //  building predicates
        Jpql jpql = new Jpql().and(VISIBLE)
                .param("approved", ApprovalStatus.APPROVED);
        jpql.and("c.parentCategoryId = :cid", "cid", filter.categoryId());
        jpql.and("s.parentCategoryId = :sid", "sid", filter.subCategoryId());
        if (filter.colorIds() != null && !filter.colorIds().isEmpty()) {
            jpql.and("v.color.optionId in :colors", "colors", filter.colorIds());
        }
        if (filter.sizeIds() != null && !filter.sizeIds().isEmpty()) {
            jpql.and("i.size.optionId in :sizes", "sizes", filter.sizeIds());
        }
        jpql.and("i.sellingPrice >= :minP", "minP", filter.minPrice());
        jpql.and("i.sellingPrice <= :maxP", "maxP", filter.maxPrice());
        if (Boolean.TRUE.equals(filter.inStock())) {
            jpql.and("i.qtyInStock > 0");
        }
        //  search applied for: productName, parent & sub categories
        String searchQuery = Text.clean(filter.search());
        if (searchQuery != null && !searchQuery.isEmpty()) {
            jpql.and("""
                    (
                        LOWER(p.productName) LIKE :q ESCAPE '\\' 
                        OR LOWER(s.categoryName) LIKE :q ESCAPE '\\' 
                        OR LOWER(c.categoryName) LIKE :q ESCAPE '\\'
                    )
                    """);
            jpql.param("q", "%" + Text.likeEscape(searchQuery.toLowerCase(Locale.ROOT)) + "%");
        }

        //  get total products count
        long totalProducts = jpql.apply(manager.createQuery("SELECT COUNT(DISTINCT p.productId) FROM Product p" + LIVE_JOINS + jpql.where(), Long.class)).getSingleResult();

        String select = """
                SELECT 
                    p.productId, 
                    p.productName, 
                    p.productCode, 
                    s.categoryName, 
                    c.categoryName, 
                    MIN(i.sellingPrice), 
                    MAX(i.sellingPrice), 
                    MAX((i.mrp - i.sellingPrice) * 100 / i.mrp), 
                    COALESCE(SUM(i.qtyInStock), 0), 
                    p.createdAt 
                FROM Product p
                """ + LIVE_JOINS;
        String group = """
                 GROUP BY 
                    p.productId, 
                    p.productName, 
                    p.productCode, 
                    s.categoryName, 
                    c.categoryName, 
                    p.createdAt 
                """;

        Query query = jpql.apply(manager.createQuery(select + jpql.where() + group + publicOrder(filter.sort())));
        query.setFirstResult(page * size)
                .setMaxResults(size);
        @SuppressWarnings("unchecked")
        List<Object[]> productRows = query.getResultList();

        //  get product IDs
        List<UUID> productIds = productRows.stream()
                .map(r -> (UUID) r[0]).toList();

        //  get product swatches (for every available variant)
        Map<UUID, List<Swatch>> swatches = productIds.isEmpty()
                ? Map.of()
                : swatches(productIds);

        //  get product icon images
        Map<UUID, String> icon = productIds.isEmpty()
                ? Map.of()
                : fullIcons(productIds);

        //  build public product rows
        List<PublicProductRow> out = new ArrayList<>();
        for (Object[] r : productRows) {
            UUID id = (UUID) r[0];
            long stock = ((Number) r[8]).longValue();
            List<Swatch> sw = swatches.getOrDefault(id, List.of());
            out.add(new PublicProductRow(
                    id,
                    (String) r[1],
                    (String) r[2],
                    (String) r[3],
                    (String) r[4],
                    (BigDecimal) r[5],
                    (BigDecimal) r[6],
                    r[7] == null ? 0 : Math.max(0, ((Number) r[7]).intValue()),
                    stock > 0,
                    stock > 0 && stock <= props.lowStockThreshold() ? (int) stock : null,
                    icon.get(id),
                    sw.isEmpty() ? null : sw.get(0).superSku(),
                    sw
            ));
        }

        //  paginate & return the data
        PageData<PublicProductRow> pd = PageData.of(out, page, size, totalProducts);
        return new PublicProductPage(
                pd.items(),
                pd.page(),
                pd.size(),
                pd.totalItems(),
                pd.totalPages()
        );
    }


    //  ---------------------------------------------------------------------- customer helpers

    /**
     * provide sorting order, for public user sorting preference
     */
    private String publicOrder(String sort) {
        String key = sort == null ? "newest" : sort.trim().toLowerCase(Locale.ROOT);
        String by = switch (key) {
            case "price_asc" -> "min(i.sellingPrice) asc";
            case "price_desc" -> "max(i.sellingPrice) desc";
            case "discount" -> "max((i.mrp - i.sellingPrice) * 100 / i.mrp) desc";
            case "name" -> "p.productName asc";
            default -> "p.createdAt desc";
        };
        return " order by " + by + ", p.productId";
    }


    /**
     * provide swatch icons (sample thumb icons) for every available color variants
     */
    private Map<UUID, List<Swatch>> swatches(Collection<UUID> productIds) {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = manager.createQuery("""
                        SELECT 
                            v.product.productId, 
                            v.color.optionId, 
                            v.color.optionValue, 
                            v.color.hexCode, 
                            v.superSku, 
                            img.thumbUrl 
                        FROM ProductVariant v 
                        LEFT JOIN ProductImage img ON img.variant = v AND img.primaryImage = TRUE 
                        WHERE v.product.productId IN :ids 
                            AND v.deleted = FALSE 
                            AND v.active = TRUE 
                            AND EXISTS (
                                SELECT 1 FROM ProductItem i 
                                WHERE i.variant = v 
                                    AND i.deleted = FALSE 
                                    AND i.active = TRUE
                                ) 
                            ORDER BY v.createdAt ASC
                        """)
                .setParameter("ids", productIds)
                .getResultList();
        Map<UUID, List<Swatch>> swatches = new LinkedHashMap<>();
        for (Object[] r : rows) {
            swatches.computeIfAbsent((UUID) r[0], k -> new ArrayList<>())
                    .add(new Swatch(
                            (UUID) r[1],
                            (String) r[2],
                            (String) r[3],
                            (String) r[4],
                            (String) r[5]
                    ));
        }
        return swatches;
    }


    /**
     * provide product icon images for public listing:
     * first color's primary image for each product
     */
    private Map<UUID, String> fullIcons(Collection<UUID> productIds) {
        @SuppressWarnings("unchecked")
        List<Object[]> iconRows = manager.createQuery("""
                        SELECT 
                            v.product.productId, 
                            img.imageUrl 
                        FROM ProductVariant v 
                        JOIN ProductImage img ON img.variant = v AND img.primaryImage = TRUE 
                        WHERE v.product.productId IN :ids 
                            AND v.deleted = FALSE 
                            AND v.active = TRUE 
                        ORDER BY v.createdAt ASC
                        """).setParameter("ids", productIds)
                .getResultList();
        Map<UUID, String> icons = new HashMap<>();
        for (Object[] r : iconRows) {
            icons.putIfAbsent((UUID) r[0], (String) r[1]);
        }
        return icons;
    }


    //  ----------------------------------------------------------------- filters

    /**
     * Provide filter options for filter sidebar.
     * colors, sizes & price range that exists among visible products
     * (optionally with a category)
     */
    @Transactional(readOnly = true)
    public ProductFilters filters(UUID categoryId, UUID subCategoryId) {
        Jpql jpql = new Jpql().and(VISIBLE)
                .param("approved", ApprovalStatus.APPROVED);
        jpql.and("c.parentCategoryId = :cid", "cid", categoryId);
        jpql.and("s.parentCategoryId = :sid", "sid", subCategoryId);

        @SuppressWarnings("unchecked")
        List<Object[]> colors = jpql.apply(manager.createQuery("SELECT DISTINCT v.color.optionId, v.color.optionValue, v.color.hexCode, v.color.sortOrder FROM Product p" + LIVE_JOINS + jpql.where()
                + " ORDER BY v.color.sortOrder, v.color.optionValue")).getResultList();
        @SuppressWarnings("unchecked")
        List<Object[]> sizes = jpql.apply(manager.createQuery("SELECT DISTINCT i.size.optionId, i.size.optionValue, i.size.sortOrder FROM Product p" + LIVE_JOINS + jpql.where()
                + " ORDER BY i.size.sortOrder, i.size.optionValue")).getResultList();
        Object[] range = (Object[]) jpql.apply(manager.createQuery("SELECT MIN(i.sellingPrice), MAX(i.sellingPrice) FROM Product p" + LIVE_JOINS + jpql.where())).getSingleResult();

        return new ProductFilters(
                colors.stream().map(r -> new FilterOption((UUID) r[0], (String) r[1], (String) r[2])).toList(),
                sizes.stream().map(r -> new FilterOption((UUID) r[0], (String) r[1], null)).toList(),
                (BigDecimal) range[0],
                (BigDecimal) range[1]
        );
    }
}
