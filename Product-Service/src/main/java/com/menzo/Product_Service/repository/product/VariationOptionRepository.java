package com.menzo.Product_Service.repository.product;

import com.menzo.Product_Service.product.entity.variation.VariationOption;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VariationOptionRepository extends JpaRepository<VariationOption, UUID> {

    /**
     * Find live option by option ID
     */
    @Query("""
            SELECT o FROM VariationOption o 
            JOIN FETCH o.variation 
                WHERE o.optionId = :id 
                    AND o.deleted = FALSE
            """)
    Optional<VariationOption> findLiveById(@Param("id") UUID optionId);


    /**
     * Find list of live options by option IDs
     */
    @Query("""
            SELECT o FROM VariationOption o 
            JOIN FETCH o.variation 
                WHERE o.optionId IN :ids 
                    AND o.deleted = FALSE
            """)
    List<VariationOption> findLiveByIds(@Param("ids") Collection<UUID> ids);


    /**
     * Provides live options list by variation IDs
     */
    @Query("""
            SELECT o FROM VariationOption o 
                WHERE o.variation.variationId IN :ids 
                    AND o.deleted = FALSE 
                ORDER BY o.sortOrder, o.optionValue
            """)
    List<VariationOption> findLiveByVariations(@Param("ids") Collection<UUID> vIds);


    /**
     * ensure if live option exists with
     *  - given variation ID
     *  - option value key
     *  - excluding the given option
     */
    @Query("""
            SELECT COUNT(o) > 0 FROM VariationOption o 
                WHERE o.variation.variationId = :vid 
                    AND o.valueKey = :key 
                    AND o.deleted = FALSE 
                    AND o.optionId <> :exclude
            """)
    boolean existsLiveValue(@Param("vid") UUID variationId,
                            @Param("key") String key,
                            @Param("exclude") UUID exclude);


    /**
     * Ensure option exists,
     *   with given variation ID,
     *   option code,
     *   excluding certain option
     */
    @Query("""
            SELECT COUNT(o) > 0 FROM VariationOption o 
                WHERE o.variation.variationId = :vid 
                    AND o.code = :code 
                    AND o.deleted = FALSE 
                    AND o.optionId <> :exclude
            """)
    boolean existsLiveCode(@Param("vid") UUID variationId,
                           @Param("code") String code,
                           @Param("exclude") UUID exclude);


    /**
     * Find live option by variation ID & option hex code
     */
    @Query("""
            SELECT o FROM VariationOption o 
                WHERE o.variation.variationId = :vid 
                    AND o.hexCode = :hex 
                    AND o.deleted = FALSE
            """)
    Optional<VariationOption> findLiveByHex(@Param("vid") UUID variationId,
                                            @Param("hex") String hex);


    /**
     *
     */
    @Query("""
            SELECT COALESCE(max(o.sortOrder), 0) FROM VariationOption o 
                WHERE o.variation.variationId = :vid
            """)
    int maxSortOrder(@Param("vid") UUID variationId);


    /**
     * Counts the live uses of an option:
     *  - 1st query -> (product attributes) ProductAttribute count which uses this option
     *  - 2nd query -> (color variants) ProductVariant count which uses this color option
     *  - 3rd query -> (size items) ProductItem count which uses this size option
     * only the live (no deleted records)
     */
    @Query("""
            SELECT 
                (SELECT COUNT(a) FROM ProductAttribute a WHERE a.option.optionId = :id AND a.product.deleted = FALSE)
                + 
                (SELECT COUNT(v) FROM ProductVariant v WHERE v.color.optionId = :id AND v.deleted = FALSE AND v.product.deleted = FALSE)
                + 
                (SELECT COUNT(i) FROM ProductItem i WHERE i.size.optionId = :id AND i.deleted = FALSE AND i.variant.product.deleted = FALSE) 
            FROM VariationOption x 
                WHERE x.optionId = :id
            """)
    Long liveUsage(@Param("id") UUID optionId);


    /**
     * Calculates total SKU usage count:
     *  - 1st query -> ProductVariant count which uses this color option
     *  - 2nd query -> ProductItem count which uses this size option
     * Even includes deleted rows
     */
    @Query("""
            SELECT 
                (SELECT COUNT(v) FROM ProductVariant v WHERE v.color.optionId = :id)
                + 
                (SELECT COUNT(i) FROM ProductItem i WHERE i.size.optionId = :id) 
            FROM VariationOption x 
                WHERE x.optionId = :id
            """)
    Long skuUsage(@Param("id") UUID optionId);
}
