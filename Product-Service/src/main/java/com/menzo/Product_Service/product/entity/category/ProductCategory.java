package com.menzo.Product_Service.product.entity.category;

import com.menzo.Product_Service.product.entity.variation.Variation;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Category (parent = null) or sub-category (parent = a category). Two levels only (enforced in the service).
 * Changes vs your entity: UUID generator (IDENTITY can't generate a UUID); names are unique PER PARENT (parent_scope + name_key),
 * not globally ("Formal" can exist under Shirt and under Pant); delete_token lets a deleted name/abbreviation be used again
 * while the old row is kept; Hibernate @Filter removed (explicit queries are clearer and can't be forgotten).
 * variations = the extra variations that apply to a SUB-category (colour and size apply to every product and aren't stored).
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "product_categories",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_category_name_scope", columnNames = {"parent_scope", "name_key", "delete_token"}),
                @UniqueConstraint(name = "uk_category_abbreviation", columnNames = {"abbreviation", "delete_token"})
        },
        indexes = @Index(name = "idx_category_parent", columnList = "parent_category_id, is_deleted, is_active"))
public class ProductCategory {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "category_id")
    private UUID categoryId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_category_id", foreignKey = @ForeignKey(name = "fk_parent_category"))
    private ProductCategory parentCategory;

    /** "ROOT" for categories, the parent's id for sub-categories. */
    @Column(name = "parent_scope", nullable = false, length = 36)
    private String parentScope;

    @Column(nullable = false, length = 100)
    private String categoryName;

    @Column(name = "name_key", nullable = false, length = 100)
    private String nameKey;

    @Column(nullable = false, length = 8)
    private String abbreviation;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "is_deleted", nullable = false)
    private boolean deleted = false;

    private LocalDateTime deletedAt;

    @Column(name = "delete_token", nullable = false)
    private long deleteToken = 0L;

    private UUID createdBy;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;

    @Version
    private Long version;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "category_variation_configuration",
            joinColumns = @JoinColumn(name = "category_id", referencedColumnName = "category_id"),
            inverseJoinColumns = @JoinColumn(name = "variation_id", referencedColumnName = "variation_id"))
    private Set<Variation> variations = new HashSet<>();

    public boolean isSubCategory() {
        return parentCategory != null;
    }
}
