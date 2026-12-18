package com.menzo.Product_Service.repository.product;

import com.menzo.Product_Service.product.entity.product.StagedImage;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface StagedImageRepository extends JpaRepository<StagedImage, UUID> {

    /**
     * Find staged images by IDs, owned by admin (active/unexpired)
     * locked -> two requests can't attach the same staged image at the same time.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT s FROM StagedImage s 
                WHERE s.stagedImageId IN :ids 
                    AND s.adminId = :admin 
                    AND s.expiresAt > :now
            """)
    List<StagedImage> findUsableForUpdate(@Param("ids") Collection<UUID> ids,
                                          @Param("admin") UUID adminId,
                                          @Param("now") LocalDateTime now);


    /**
     * Find staged images by IDs, owned by admin
     */
    @Query("""
            SELECT s FROM StagedImage s 
                WHERE s.stagedImageId IN :ids 
                    AND s.adminId = :admin
            """)
    List<StagedImage> findOwned(@Param("ids") Collection<UUID> ids,
                                @Param("admin") UUID adminId);


    /**
     * Count active staged images for admin
     */
    @Query("""
            SELECT COUNT(s) FROM StagedImage s 
                WHERE s.adminId = :admin 
                    AND s.expiresAt > :now
            """)
    long countActive(@Param("admin") UUID adminId,
                     @Param("now") LocalDateTime now);


    /**
     * Find and provide expired staged images
     */
    @Query("""
            SELECT s FROM StagedImage s 
                WHERE s.expiresAt < :now 
                ORDER BY s.expiresAt
            """)
    List<StagedImage> findExpired(@Param("now") LocalDateTime now,
                                  Pageable pageable);
}
