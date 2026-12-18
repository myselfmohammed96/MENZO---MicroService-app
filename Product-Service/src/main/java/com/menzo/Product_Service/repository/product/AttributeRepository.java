package com.menzo.Product_Service.repository.product;

import com.menzo.Product_Service.product.entity.product.ProductAttribute;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface AttributeRepository extends JpaRepository<ProductAttribute, UUID> {

    /**
     * Find product attributes by product ID
     */
    @Query("""
            SELECT a FROM ProductAttribute a 
            JOIN FETCH a.variation 
            JOIN FETCH a.option 
                WHERE a.product.productId = :pid 
                ORDER BY a.variation.variationName
            """)
    List<ProductAttribute> findByProduct(@Param("pid") UUID productId);


    /**
     * Find product attributes by product IDs
     */
    @Query("""
            SELECT a FROM ProductAttribute a 
            JOIN FETCH a.variation 
            JOIN FETCH a.option 
                WHERE a.product.productId IN :pids
            """)
    List<ProductAttribute> findByProducts(@Param("pids") Collection<UUID> productIds);


    /**
     * Count product attributes for live product, using variation ID
     */
    @Query("""
            SELECT COUNT(a) FROM ProductAttribute a 
                WHERE a.variation.variationId = :vid 
                    AND a.product.deleted = FALSE
            """)
    long countLiveUsingVariation(@Param("vid") UUID variationId);


    /**
     * Count product attributes for live products, using variation in sub-category
     */
    @Query("""
            SELECT COUNT(a) FROM ProductAttribute a 
                WHERE a.variation.variationId = :vid 
                    AND a.product.subCategory.categoryId = :sid 
                    AND a.product.deleted = FALSE
            """)
    long countLiveUsingVariationInSubCategory(@Param("vid") UUID variationId,
                                              @Param("sid") UUID subCategoryId);
}
