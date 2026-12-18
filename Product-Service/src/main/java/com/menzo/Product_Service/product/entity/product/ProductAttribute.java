package com.menzo.Product_Service.product.entity.product;

import com.menzo.Product_Service.product.entity.variation.Variation;
import com.menzo.Product_Service.product.entity.variation.VariationOption;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/** "This product is Full sleeve": one option per non-colour/size variation. Replaces the product-level use of product_configurations. */
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "product_attributes",
        uniqueConstraints = @UniqueConstraint(name = "uk_product_attribute", columnNames = {"product_id", "variation_id"}))
public class ProductAttribute {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID attributeId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false, foreignKey = @ForeignKey(name = "fk_attr_product"))
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "variation_id", nullable = false, foreignKey = @ForeignKey(name = "fk_attr_variation"))
    private Variation variation;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "option_id", nullable = false, foreignKey = @ForeignKey(name = "fk_attr_option"))
    private VariationOption option;
}
