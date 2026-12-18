package com.menzo.Product_Service.repository.discount;

import com.menzo.Product_Service.discount.DiscountTarget;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface DiscountTargetRepository extends JpaRepository<DiscountTarget, UUID> {

    @Query("select t from DiscountTarget t where t.discountId in :ids")
    List<DiscountTarget> findByDiscounts(@Param("ids") Collection<UUID> discountIds);

    @Modifying
    @Query("delete from DiscountTarget t where t.discountId = :id")
    int deleteByDiscount(@Param("id") UUID discountId);
}
