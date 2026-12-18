package com.menzo.Product_Service.product.entity.variation;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * One value of a variation: Black / XL / Full sleeve.
 * Changes vs your model: the separate color_code table is merged in (hex_code is just a nullable column used by colour options),
 * and every option has a short `code` (BK, XL, FS) that SKUs are built from. The code of a colour/size can't be changed once a
 * product uses it, because SKUs already contain it.
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "variation_options",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_option_value",
                        columnNames = {"variation_id", "value_key", "delete_token"}
                ),
                @UniqueConstraint(
                        name = "uk_option_code",
                        columnNames = {"variation_id", "code", "delete_token"}
                ),
                @UniqueConstraint(
                        name = "uk_option_hex",
                        columnNames = {"variation_id", "hex_code", "delete_token"}
                )
        },
        indexes = @Index(
                name = "idx_option_variation",
                columnList = "variation_id, is_deleted, is_active"
        ))
public class VariationOption {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "option_id")
    private UUID optionId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "variation_id", nullable = false, foreignKey = @ForeignKey(name = "fk_option_variation"))
    private Variation variation;

    @Column(nullable = false, length = 60)
    private String optionValue;

    @Column(name = "value_key", nullable = false, length = 60)
    private String valueKey;

    @Column(nullable = false, length = 8)
    private String code;

    /**
     * "#RRGGBB", only for color options.
     */
    @Column(name = "hex_code", length = 7)
    private String hexCode;

    @Column(nullable = false)
    private int sortOrder = 0;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "is_deleted", nullable = false)
    private boolean deleted = false;

    private LocalDateTime deletedAt;

    @Column(name = "delete_token", nullable = false)
    private long deleteToken = 0L;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;
}
