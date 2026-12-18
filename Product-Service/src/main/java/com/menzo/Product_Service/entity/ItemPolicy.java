package com.menzo.Product_Service.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/** Per-item override of the product policy; a null field means "use the product's". */
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "item_policies")
public class ItemPolicy {

    @Id
    @Column(name = "item_id")
    private UUID itemId;

    private Boolean returnable;

    private Boolean replaceable;

    @Column(name = "window_days")
    private Integer windowDays;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
