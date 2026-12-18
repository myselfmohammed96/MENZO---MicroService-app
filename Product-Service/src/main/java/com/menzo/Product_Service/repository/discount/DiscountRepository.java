package com.menzo.Product_Service.repository.discount;

import com.menzo.Product_Service.discount.Discount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DiscountRepository extends JpaRepository<Discount, UUID> {

    @Query("select d from Discount d where d.discountId = :id and d.deleted = false")
    Optional<Discount> findLiveById(@Param("id") UUID id);

    /** Everything that could apply right now. Evaluated again per item in DiscountMath. */
    @Query("select d from Discount d where d.deleted = false and d.active = true and d.startAt <= :now and (d.endAt is null or d.endAt > :now)")
    List<Discount> findRunning(@Param("now") LocalDateTime now);

    @Query("select count(d) from Discount d where d.deleted = false")
    long countLive();
}
