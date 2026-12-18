package com.menzo.Product_Service.product.entity.product;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/** Manufacturers and packers (the same company can be both), replacing the bare manufacturerId / packersId UUIDs. */
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "companies",
        uniqueConstraints = @UniqueConstraint(name = "uk_company_name", columnNames = {"name_key", "delete_token"}))
public class Company {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "company_id")
    private UUID companyId;

    @Column(nullable = false, length = 120)
    private String companyName;

    @Column(name = "name_key", nullable = false, length = 120)
    private String nameKey;

    @Column(length = 300)
    private String address;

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
}
