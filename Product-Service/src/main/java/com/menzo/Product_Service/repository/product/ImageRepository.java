package com.menzo.Product_Service.repository.product;

import com.menzo.Product_Service.product.entity.product.ProductImage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ImageRepository extends JpaRepository<ProductImage, UUID> {

    @Query("select i from ProductImage i where i.variant.variantId = :vid order by i.imageOrder")
    List<ProductImage> findByVariant(@Param("vid") UUID variantId);

    @Query("select i from ProductImage i where i.variant.variantId in :vids order by i.imageOrder")
    List<ProductImage> findByVariants(@Param("vids") Collection<UUID> variantIds);

    @Query("select i from ProductImage i join fetch i.variant v join fetch v.product where i.productImageId = :id and v.deleted = false and v.product.deleted = false")
    Optional<ProductImage> findLiveById(@Param("id") UUID id);

    @Query("select i from ProductImage i where i.primaryImage = true and i.variant.variantId in :vids")
    List<ProductImage> findPrimaryOf(@Param("vids") Collection<UUID> variantIds);
}
