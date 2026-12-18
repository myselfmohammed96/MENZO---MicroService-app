package com.menzo.Product_Service.repository.product;

import com.menzo.Product_Service.product.entity.category.CodeSequence;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface CodeSequenceRepository extends JpaRepository<CodeSequence, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT s FROM CodeSequence s 
                WHERE s.subCategoryId = :id
            """)
    Optional<CodeSequence> findForUpdate(@Param("id") UUID subCategoryId);
}
