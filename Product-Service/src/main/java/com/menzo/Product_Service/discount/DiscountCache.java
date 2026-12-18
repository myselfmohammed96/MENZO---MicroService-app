package com.menzo.Product_Service.discount;

import com.example.productservice.commerce.config.CommerceProperties;
import com.menzo.Product_Service.repository.discount.DiscountRepository;
import com.menzo.Product_Service.repository.discount.DiscountTargetRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * The running discounts, kept in memory for a few seconds so that a product listing of 20 items doesn't hit the database 20 times.
 * Changes made in this instance show immediately (evict); other instances catch up within cacheTtl.
 */
@Component
@RequiredArgsConstructor
public class DiscountCache {

    private final DiscountRepository discounts;
    private final DiscountTargetRepository targets;
    private final CommerceProperties props;
    private final Clock clock;

    private volatile List<DiscountMath.Rule> rules = List.of();
    private volatile Instant loadedAt = Instant.EPOCH;

    public List<DiscountMath.Rule> rules() {
        if (Instant.now(clock).isAfter(loadedAt.plus(props.discount().cacheTtl()))) {
            reload();
        }
        return rules;
    }

    public void evict() {
        loadedAt = Instant.EPOCH;
    }

    private synchronized void reload() {
        if (Instant.now(clock).isBefore(loadedAt.plus(props.discount().cacheTtl()))) {
            return;                                                                   // another thread just did it
        }
        rules = load();
        loadedAt = Instant.now(clock);
    }

    @Transactional(readOnly = true)
    public List<DiscountMath.Rule> load() {
        List<Discount> running = discounts.findRunning(LocalDateTime.now(clock));
        if (running.isEmpty()) {
            return List.of();
        }
        Map<UUID, Set<UUID>> byDiscount = targets.findByDiscounts(running.stream().map(Discount::getDiscountId).toList()).stream()
                .collect(Collectors.groupingBy(DiscountTarget::getDiscountId, Collectors.mapping(DiscountTarget::getTargetId, Collectors.toSet())));
        List<DiscountMath.Rule> out = new ArrayList<>();
        for (Discount d : running) {
            Set<UUID> t = byDiscount.getOrDefault(d.getDiscountId(), Set.of());
            if (d.getScope() != DiscountScope.GLOBAL && t.isEmpty()) {
                continue;                                                             // broken data must never become a global discount
            }
            out.add(new DiscountMath.Rule(d.getDiscountId(), d.getLabel(), d.getScope(), d.getType(), d.getValue(), d.getMaxDiscountAmount(),
                    d.getPriority(), d.getCreatedAt(), t));
        }
        return out;
    }
}
