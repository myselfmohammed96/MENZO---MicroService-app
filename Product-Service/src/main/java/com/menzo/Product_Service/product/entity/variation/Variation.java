package com.menzo.Product_Service.product.entity.variation;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/** Colour, Size, Sleeve length, Collar type ... COLOR and SIZE are system variations (system_key): their options can be managed, they cannot. */
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "variations",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_variation_name",
                        columnNames = {"name_key", "delete_token"}
                ),
                @UniqueConstraint(
                        name = "uk_variation_system_key",
                        columnNames = "system_key"
                )
        })
public class Variation {

    public static final String COLOR = "COLOR";
    public static final String SIZE = "SIZE";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "variation_id")
    private UUID variationId;

    @Column(nullable = false, length = 60)
    private String variationName;

    @Column(name = "name_key", nullable = false, length = 60)
    private String nameKey;

    @Column(name = "system_key", length = 10)
    private String systemKey;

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

    public boolean isSystem() {
        return systemKey != null;
    }
}
