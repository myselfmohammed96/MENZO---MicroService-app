package com.menzo.Product_Service.repository.product;

import com.menzo.Product_Service.product.entity.product.ProductItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ItemRepository extends JpaRepository<ProductItem, UUID> {

    /**
     * Find live product item by item ID
     */
    @Query("""
            SELECT i FROM ProductItem i 
            JOIN FETCH i.size 
            JOIN FETCH i.variant v 
            JOIN FETCH v.product 
                WHERE i.itemId = :id 
                    AND i.deleted = FALSE 
                    AND v.deleted = FALSE 
                    AND v.product.deleted = FALSE
            """)
    Optional<ProductItem> findLiveById(@Param("id") UUID id);


    /**
     * Find live product items by variant IDs
     */
    @Query("""
            SELECT i FROM ProductItem i 
            JOIN FETCH i.size s 
                WHERE i.variant.variantId IN :vids 
                    AND i.deleted = FALSE 
                ORDER BY s.sortOrder, s.optionValue
            """)
    List<ProductItem> findLiveByVariants(@Param("vids") Collection<UUID> variantIds);


    /**
     * Find all product items for given variant & given sizes
     */
    @Query("""
            SELECT i FROM ProductItem i 
            JOIN FETCH i.size 
                WHERE i.variant.variantId = :vid 
                    AND i.size.optionId IN :sizeIds
            """)
    List<ProductItem> findByVariantAndSizes(@Param("vid") UUID variantId,
                                            @Param("sizeIds") Collection<UUID> sizeOptionIds);


    /**
     * Check if item with given SKU exists
     */
    boolean existsBySku(String sku);


    /**
     * Count live items by variant ID
     */
    @Query("""
            SELECT COUNT(i) FROM ProductItem i 
                WHERE i.variant.variantId = :vid 
                    AND i.deleted = FALSE
            """)
    long countLiveByVariant(@Param("vid") UUID variantId);
}
