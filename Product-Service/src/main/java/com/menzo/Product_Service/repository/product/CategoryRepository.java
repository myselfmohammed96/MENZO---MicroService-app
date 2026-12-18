package com.menzo.Product_Service.repository.product;

import com.menzo.Product_Service.product.entity.category.ProductCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CategoryRepository extends JpaRepository<ProductCategory, UUID> {

    /**
     * Find category by ID, with its parent
     * Live -> not deleted
     */
    @Query("""
            SELECT c FROM ProductCategory c 
            LEFT JOIN FETCH c.parentCategory 
                WHERE c.categoryId = :id 
                    AND c.deleted = FALSE
            """)
    Optional<ProductCategory> findLiveById(@Param("id") UUID id);


    /**
     * Finds if category with nameKey within given parent scope exists or not
     * Live -> not deleted
     * Excludes specified category ID
     */
    @Query("""
            SELECT COUNT(c) > 0 FROM ProductCategory c 
                WHERE c.parentScope = :scope 
                    AND c.nameKey = :key 
                    AND c.deleted = FALSE 
                    AND c.categoryId <> :exclude
            """)
    boolean existsLiveName(@Param("scope") String scope,
                           @Param("key") String key,
                           @Param("exclude") UUID exclude);


    /**
     * Finds if category with abbreviation exists or not
     * Live -> not deleted
     * Excludes specified category ID
     */
    @Query("""
            SELECT COUNT(c) > 0 FROM ProductCategory c 
                WHERE c.abbreviation = :abbr 
                    AND c.deleted = FALSE 
                    AND c.categoryId <> :exclude
            """)
    boolean existsLiveAbbreviation(@Param("abbr") String abbr,
                                   @Param("exclude") UUID exclude);


    /**
     * Provide sub-category count for given parent category ID
     */
    @Query("""
            SELECT COUNT(c) FROM ProductCategory c 
                WHERE c.parentCategory.categoryId = :id 
                    AND c.deleted = FALSE
            """)
    long countLiveSubs(@Param("id") UUID parentId);


    /**
     * Provide parent category IDs and their sub-category counts
     */
    @Query("""
            SELECT c.parentCategory.categoryId, COUNT(c) FROM ProductCategory c 
                WHERE c.parentCategory.categoryId IN :ids 
                    AND c.deleted = FALSE 
                GROUP BY c.parentCategory.categoryId
            """)
    List<Object[]> countSubsFor(@Param("ids") List<UUID> ids);


    /**
     * Provide sub-categories by parent category ID
     */
    @Query("""
            SELECT c FROM ProductCategory c 
                WHERE c.parentCategory.categoryId = :id 
                    AND c.deleted = FALSE 
                    AND c.active = TRUE 
                ORDER BY c.categoryName
            """)
    List<ProductCategory> findActiveSubs(@Param("id") UUID parentId);


    /**
     * Provide active sub-categories by given parent category IDs
     */
    @Query("""
            SELECT c FROM ProductCategory c\s
            JOIN FETCH c.parentCategory p\s
                WHERE p.categoryId IN :ids\s
                    AND c.deleted = FALSE\s
                    AND c.active = TRUE\s
                ORDER BY c.categoryName
            """)
    List<ProductCategory> findActiveSubsOf(@Param("ids") List<UUID> parentIds);


    /**
     * Find all parent categories (live & active)
     */
    @Query("""
            SELECT c FROM ProductCategory c 
                WHERE c.parentCategory IS NULL 
                    AND c.deleted = FALSE 
                    AND c.active = TRUE 
                ORDER BY c.categoryName
            """)
    List<ProductCategory> findActiveRoots();


    /**
     * Provide category count by its respective variation ID
     */
    @Query("""
            SELECT COUNT(c) FROM ProductCategory c 
            JOIN c.variations v 
                WHERE v.variationId = :variationId 
                    AND c.deleted = FALSE
            """)
    long countUsingVariation(@Param("variationId") UUID variationId);
}
