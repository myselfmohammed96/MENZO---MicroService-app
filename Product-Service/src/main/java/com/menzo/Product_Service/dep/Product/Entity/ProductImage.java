package com.menzo.Product_Service.dep.Product.Entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Table(
        name = "product_images",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_image_url_for_super_sku",
                        columnNames = {"super_sku", "image_url"}
                ),
                @UniqueConstraint(
                        name = "uk_image_order_for_super_sku",
                        columnNames = {"super_sku", "image_order"}
                )
        }
)
public class ProductImage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "product_image_id")
    private UUID productImageId;

    @Column(nullable = false)
    private String imageFilename;

    @Column(nullable = false)
    private String imageUrl;

    @Column(nullable = false)
    private String superSku;

    @Column(nullable = false)
    private int imageOrder;

    @Column(nullable = false)
    private boolean isPrimaryImage;

    @ManyToMany
    @JoinTable(
            name = "item_image_configuration",
            joinColumns = @JoinColumn(name = "image_id", referencedColumnName = "product_image_id"),
            inverseJoinColumns = @JoinColumn(name = "item_id", referencedColumnName = "item_id")
    )
    private List<ProductItem> productItems = new ArrayList<>();

}