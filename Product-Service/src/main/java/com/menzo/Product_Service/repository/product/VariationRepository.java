package com.menzo.Product_Service.repository.product;

import com.menzo.Product_Service.product.entity.variation.Variation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VariationRepository extends JpaRepository<Variation, UUID> {

    /**
     * Find live variation by variation ID
     */
    @Query("""
            SELECT v FROM Variation v 
                WHERE v.variationId = :id 
                    AND v.deleted = FALSE
            """)
    Optional<Variation> findLiveById(@Param("id") UUID vId);


    /**
     * Find variation by System key
     */
    Optional<Variation> findBySystemKey(String systemKey);


    /**
     * Find live variations by variation IDs
     */
    @Query("""
            SELECT v FROM Variation v 
                WHERE v.variationId IN :ids 
                    AND v.deleted = FALSE
            """)
    List<Variation> findLiveByIds(@Param("ids") Collection<UUID> ids);


    /**
     * Find if live variation exists by name key (excluding given variation ID)
     */
    @Query("""
            SELECT count(v) > 0 FROM Variation v 
                WHERE v.nameKey = :key 
                    AND v.deleted = FALSE 
                    AND v.variationId <> :exclude
            """)
    boolean existsLiveName(@Param("key") String key,
                           @Param("exclude") UUID exclude);
}
