package com.menzo.Product_Service.repository.product;

import com.menzo.Product_Service.product.entity.product.ProductVariant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VariantRepository extends JpaRepository<ProductVariant, UUID> {

    /**
     * Find live variant by variant ID
     */
    @Query("""
            SELECT v FROM ProductVariant v 
            JOIN FETCH v.color 
            JOIN FETCH v.product 
                WHERE v.variantId = :id 
                    AND v.deleted = FALSE 
                    AND v.product.deleted = FALSE
            """)
    Optional<ProductVariant> findLiveById(@Param("id") UUID id);


    /**
     * Find live variants by product ID
     */
    @Query("""
            SELECT v FROM ProductVariant v 
            JOIN FETCH v.color 
                WHERE v.product.productId = :pid 
                    AND v.deleted = FALSE 
                ORDER BY v.createdAt
            """)
    List<ProductVariant> findLiveByProduct(@Param("pid") UUID productId);


    /**
     * Find live variants by product IDs
     */
    @Query("""
            SELECT v FROM ProductVariant v 
            JOIN FETCH v.color 
                WHERE v.product.productId IN :pids 
                    AND v.deleted = FALSE 
                ORDER BY v.createdAt
            """)
    List<ProductVariant> findLiveByProducts(@Param("pids") Collection<UUID> productIds);


    /**
     * Find variant by product ID and color option ID (includes deleted variant)
     */
    @Query("""
            SELECT v FROM ProductVariant v 
            JOIN FETCH v.color 
                WHERE v.product.productId = :pid 
                    AND v.color.optionId = :cid
            """)
    Optional<ProductVariant> findByProductAndColor(@Param("pid") UUID productId,
                                                   @Param("cid") UUID colorOptionId);


    /**
     * Check if variant with given super SKU exists
     */
    boolean existsBySuperSku(String superSku);


    /**
     * Count variant by product ID
     */
    @Query("""
            SELECT COUNT(v) FROM ProductVariant v 
                WHERE v.product.productId = :pid 
                    AND v.deleted = FALSE
            """)
    long countLiveByProduct(@Param("pid") UUID productId);
}
