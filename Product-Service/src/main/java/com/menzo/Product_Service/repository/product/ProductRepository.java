package com.menzo.Product_Service.repository.product;

import com.menzo.Product_Service.product.entity.product.Product;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface ProductRepository extends JpaRepository<Product, UUID> {

    /**
     *
     */
    @Query("""
            SELECT p FROM Product p 
            JOIN FETCH p.subCategory s 
            JOIN FETCH s.parentCategory 
            JOIN FETCH p.manufacturer 
            LEFT JOIN FETCH p.packer 
                WHERE p.productId = :id 
                    AND p.deleted = FALSE
            """)
    Optional<Product> findLiveById(@Param("id") UUID id);


    /**
     * Provide live product by product ID for update (with transaction lock)
     * every structural change (variants, sizes, images, approval) runs under this lock so counts and states stay consistent.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT p FROM Product p 
                WHERE p.productId = :id 
                    AND p.deleted = FALSE
            """)
    Optional<Product> findLiveByIdForUpdate(@Param("id") UUID id);


    /**
     *
     */
    @Query("""
            SELECT COUNT(p) FROM Product p 
                WHERE p.subCategory.categoryId = :sid 
                    AND p.deleted = FALSE
            """)
    long countLiveBySubCategory(@Param("sid") UUID subCategoryId);


    /**
     *
     */
    @Query("""
            SELECT COUNT(p) FROM Product p 
                WHERE (p.manufacturer.companyId = :cid OR p.packer.companyId = :cid) 
                    AND p.deleted = FALSE
            """)
    long countLiveByCompany(@Param("cid") UUID companyId);


    /**
     * Ensure live product with given style exists or not
     * checks count for products with given sub-category ID, name key and attributes
     * excluding the product with given product ID
     */
    @Query("""
            SELECT count(p) > 0 FROM Product p 
                WHERE p.subCategory.categoryId = :sid 
                    AND p.nameKey = :key 
                    AND p.attributesHash = :hash 
                    AND p.deleted = FALSE 
                    AND p.productId <> :exclude
            """)
    boolean existsLiveStyle(@Param("sid") UUID subCategoryId,
                            @Param("key") String nameKey,
                            @Param("hash") String attributesHash,
                            @Param("exclude") UUID exclude);


    /**
     * Find product by variant ID with transaction lock
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT p FROM Product p 
                WHERE p.deleted = FALSE 
                    AND p.productId = (
                        SELECT v.product.productId FROM ProductVariant v 
                            WHERE v.variantId = :id
                    )
            """)
    Optional<Product> lockByVariantId(@Param("id") UUID variantId);


    /**
     *
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT p FROM Product p 
                WHERE p.deleted = FALSE 
                    AND p.productId = (
                        SELECT i.variant.product.productId FROM ProductItem i 
                            WHERE i.itemId = :id
                    )
            """)
    Optional<Product> lockByItemId(@Param("id") UUID itemId);


    /**
     *
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT p FROM Product p 
                WHERE p.deleted = FALSE 
                    AND p.productId = (
                        SELECT im.variant.product.productId FROM ProductImage im 
                            WHERE im.productImageId = :id
                    )
            """)
    Optional<Product> lockByImageId(@Param("id") UUID imageId);


    /**
     *
     */
    /**
     * What a customer may see: approved, active, not deleted, active sub-category and category, and at least one active colour with an active size.
     */
    @Query("""
            SELECT p FROM Product p 
            JOIN FETCH p.subCategory s 
            JOIN FETCH s.parentCategory c 
            JOIN FETCH p.manufacturer 
            LEFT JOIN FETCH p.packer 
                WHERE p.productId = :id 
                    AND p.deleted = FALSE 
                    AND p.active = TRUE 
                    AND p.approvalStatus = com.example.productservice.catalog.entity.ApprovalStatus.APPROVED 
                    AND s.deleted = FALSE 
                    AND s.active = TRUE 
                    AND c.deleted = FALSE 
                    AND c.active = TRUE 
                    AND EXISTS (
                        SELECT 1 FROM ProductItem i 
                            WHERE i.variant.product = p 
                                AND i.deleted = FALSE 
                                AND i.active = TRUE 
                                AND i.variant.deleted = FALSE 
                                AND i.variant.active = TRUE
                    )
            """)
    Optional<Product> findVisibleById(@Param("id") UUID id);
}
