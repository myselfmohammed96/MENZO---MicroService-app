package com.menzo.Product_Service.repository.product;

import com.menzo.Product_Service.product.entity.product.ProductDraft;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DraftRepository extends JpaRepository<ProductDraft, UUID> {

    @Query("select d from ProductDraft d where d.adminId = :admin and d.expiresAt > :now order by d.updatedAt desc")
    List<ProductDraft> findActiveByAdmin(@Param("admin") UUID adminId, @Param("now") LocalDateTime now);

    @Query("select d from ProductDraft d where d.draftId = :id and d.adminId = :admin and d.expiresAt > :now")
    Optional<ProductDraft> findActiveOwned(@Param("id") UUID id, @Param("admin") UUID adminId, @Param("now") LocalDateTime now);

    @Query("select count(d) from ProductDraft d where d.adminId = :admin and d.expiresAt > :now")
    long countActive(@Param("admin") UUID adminId, @Param("now") LocalDateTime now);

    @Query("select d from ProductDraft d where d.expiresAt < :now order by d.expiresAt")
    List<ProductDraft> findExpired(@Param("now") LocalDateTime now, Pageable pageable);
}
