package com.menzo.Product_Service.product.entity.category;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/** Per sub-category counter behind product codes (FSH-0007). Always read with a row lock. */
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "product_code_sequence")
public class CodeSequence {

    @Id
    @Column(name = "sub_category_id")
    private UUID subCategoryId;

    @Column(nullable = false)
    private long nextValue = 1;
}
