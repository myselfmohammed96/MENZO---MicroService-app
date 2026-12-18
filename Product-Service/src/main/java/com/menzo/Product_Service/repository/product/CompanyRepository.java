package com.menzo.Product_Service.repository.product;

import com.menzo.Product_Service.product.entity.product.Company;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface CompanyRepository extends JpaRepository<Company, UUID> {

    /**
     * Find live company by company ID
     */
    @Query("""
            SELECT c FROM Company c 
                WHERE c.companyId = :id 
                    AND c.deleted = FALSE
            """)
    Optional<Company> findLiveById(@Param("id") UUID id);


    /**
     * Find live company by name key
     */
    @Query("""
            SELECT c FROM Company c 
                WHERE c.nameKey = :key 
                    AND c.deleted = FALSE
            """)
    Optional<Company> findLiveByKey(@Param("key") String key);


    /**
     * Ensure live company with name key exists (excluding certain companies by ID)
     */
    //  TODO: should we use list of ids with NOT IN, instead of one ID with exclude
    @Query("""
            SELECT COUNT(c) > 0 FROM Company c 
                WHERE c.nameKey = :key 
                    AND c.deleted = FALSE 
                    AND c.companyId <> :exclude
            """)
    boolean existsLiveName(@Param("key") String key,
                           @Param("exclude") UUID exclude);
}
