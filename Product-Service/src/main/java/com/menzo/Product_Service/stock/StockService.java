package com.menzo.Product_Service.stock;

import com.menzo.Product_Service.stock.StockDtos.StockLine;
import com.menzo.Product_Service.stock.StockDtos.ReserveResult;
import com.menzo.Product_Service.entity.stock.StockMovement;
import com.menzo.Product_Service.entity.stock.StockReservation;
import com.menzo.Product_Service.global.config.CommerceProperties;
import com.menzo.Product_Service.global.exception.CatalogException;
import com.menzo.Product_Service.global.exception.ErrorCode;
import com.menzo.Product_Service.product.dto.ApprovalStatus;
import com.menzo.Product_Service.repository.stock.StockMovementRepository;
import com.menzo.Product_Service.repository.stock.StockReservationRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Stock for checkouts. Each unit is taken with one guarded UPDATE (stock >= wanted), so two shoppers can never take the last piece:
 * the database decides, not our code. Reserve / release / restock are idempotent and leave a movement row each.
 * Everything happens in the caller's single transaction - a failure on the 3rd item rolls back the 1st and 2nd.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StockService {

    @PersistenceContext
    private EntityManager manager;

    private final StockReservationRepository reservationRepo;
    private final StockMovementRepository movementRepo;
    private final CommerceProperties props;
    private final Clock clock;


    /**
     *
     */
    @Transactional
    public ReserveResult reserve(String checkoutRef, List<StockLine> requested) {
        Map<UUID, Integer> wanted = merge(requested);
        //  getting existing live reservation
        List<StockReservation> existing = reservationRepo.findByCheckoutRef(checkoutRef);
        LocalDateTime expires = LocalDateTime.now(clock)
                .plus(props.stock().reservationTtl());
        Map<UUID, StockReservation> live = existing.stream()
                .filter(r -> r.getStatus() != StockReservation.Status.RELEASED)
                .collect(Collectors.toMap(StockReservation::getItemId, r -> r));

        boolean same = live.size() == wanted.size() && wanted.entrySet().stream().allMatch(e -> live.containsKey(e.getKey()) && live.get(e.getKey()).getQuantity() == e.getValue());

        if (same && live.values().stream().allMatch(r -> r.getStatus() == StockReservation.Status.COMMITTED)) {
            return result(checkoutRef, live.values(), live.values().iterator().next().getExpiresAt());
        }
        if (same && live.values().stream().allMatch(r -> r.getStatus() == StockReservation.Status.RESERVED)) {
            live.values().forEach(r -> r.setExpiresAt(expires));                 // same cart again: just keep the hold alive
            return result(checkoutRef, live.values(), expires);
        }
        if (existing.stream().anyMatch(r -> r.getStatus() == StockReservation.Status.COMMITTED)) {
            throw new CatalogException(ErrorCode.INVALID_STATE, "This order's stock is already confirmed and can't be changed.");
        }
        existing.stream().filter(r -> r.getStatus() == StockReservation.Status.RESERVED).forEach(this::giveBack);          // a changed cart replaces the old hold
        manager.flush();

        List<UUID> order = new ArrayList<>(wanted.keySet());
        Collections.sort(order);                                                  // fixed order = no deadlocks between two checkouts
        List<StockReservation> made = new ArrayList<>();
        for (UUID itemId : order) {
            int qty = wanted.get(itemId);
            requirePurchasable(itemId);
            int updated = manager.createQuery("update ProductItem i set i.qtyInStock = i.qtyInStock - :q, i.version = i.version + 1 where i.itemId = :id and i.qtyInStock >= :q")
                    .setParameter("q", qty).setParameter("id", itemId).executeUpdate();
            if (updated == 0) {
                Integer left = manager.createQuery("select i.qtyInStock from ProductItem i where i.itemId = :id", Integer.class).setParameter("id", itemId).getResultStream().findFirst().orElse(0);
                throw new CatalogException(ErrorCode.OUT_OF_STOCK, left <= 0 ? "An item in your order just went out of stock." : "Only " + left + " left of an item in your order.")
                        .withData(Map.of("itemId", itemId, "available", left));
            }
            StockReservation r = existing.stream().filter(x -> x.getItemId().equals(itemId)).findFirst().orElseGet(StockReservation::new);
            r.setCheckoutRef(checkoutRef);
            r.setItemId(itemId);
            r.setQuantity(qty);
            r.setStatus(StockReservation.Status.RESERVED);
            r.setExpiresAt(expires);
            reservationRepo.save(r);
            made.add(r);
            move(itemId, -qty, StockMovement.Reason.RESERVE, "reserve:" + checkoutRef + ":" + itemId + ":" + UUID.randomUUID());
        }
        reservationRepo.flush();
        return result(checkoutRef, made, expires);
    }













    /** The order is placed: the stock is now sold. If the hold lapsed meanwhile it is taken again, if the stock is still there. */
    @Transactional
    public void commit(String checkoutRef) {
        List<StockReservation> list = reservationRepo.findByCheckoutRef(checkoutRef);
        if (list.isEmpty()) {
            throw new CatalogException(ErrorCode.RESERVATION_NOT_FOUND, "No stock was set aside for this order.");
        }
        List<StockReservation> lapsed = list.stream().filter(r -> r.getStatus() == StockReservation.Status.RELEASED).toList();
        if (!lapsed.isEmpty() && list.stream().noneMatch(r -> r.getStatus() == StockReservation.Status.RESERVED)) {
            reserve(checkoutRef, lapsed.stream().map(r -> new StockDtos.StockLine(r.getItemId(), r.getQuantity())).toList());
            list = reservationRepo.findByCheckoutRef(checkoutRef);
        }
        for (StockReservation r : list) {
            if (r.getStatus() == StockReservation.Status.RESERVED) {
                r.setStatus(StockReservation.Status.COMMITTED);
            }
        }
    }

    /** Checkout dropped or payment failed: the stock goes back on the shelf. Repeating it is harmless. */
    @Transactional
    public int release(String checkoutRef) {
        int n = 0;
        for (StockReservation r : reservationRepo.findByCheckoutRef(checkoutRef)) {
            if (r.getStatus() == StockReservation.Status.RESERVED) {
                giveBack(r);
                n++;
            }
        }
        return n;
    }

    /** A returned item passed the warehouse check and goes back to stock (or an order was cancelled before it shipped). */
    @Transactional
    public int restock(String refKey, List<StockDtos.StockLine> lines) {
        if (movementRepo.existsByRefKey("restock:" + refKey)) {
            return 0;
        }
        Map<UUID, Integer> wanted = merge(lines);
        for (var e : new TreeMap<>(wanted).entrySet()) {
            manager.createQuery("update ProductItem i set i.qtyInStock = i.qtyInStock + :q, i.version = i.version + 1 where i.itemId = :id")
                    .setParameter("q", e.getValue()).setParameter("id", e.getKey()).executeUpdate();
            move(e.getKey(), e.getValue(), StockMovement.Reason.RESTOCK, "restock:" + refKey + ":" + e.getKey());
        }
        // marker row so the whole call is recognised as done even if a single movement key is looked up
        StockMovement marker = new StockMovement();
        marker.setItemId(wanted.keySet().iterator().next());
        marker.setDelta(0);
        marker.setReason(StockMovement.Reason.RESTOCK);
        marker.setRefKey("restock:" + refKey);
        movementRepo.save(marker);
        return wanted.size();
    }


    // ----------------------------------------------------------------------------------- helpers

    /**
     *
     */
    private void giveBack(StockReservation r) {
        manager.createQuery("update ProductItem i set i.qtyInStock = i.qtyInStock + :q, i.version = i.version + 1 where i.itemId = :id")
                .setParameter("q", r.getQuantity()).setParameter("id", r.getItemId()).executeUpdate();
        r.setStatus(StockReservation.Status.RELEASED);
        move(r.getItemId(), r.getQuantity(), StockMovement.Reason.RELEASE, "release:" + r.getCheckoutRef() + ":" + r.getItemId() + ":" + UUID.randomUUID());
    }


    /**
     *
     */
    private void requirePurchasable(UUID itemId) {
        Long ok = manager.createQuery("select count(i) from ProductItem i join i.variant v join v.product p join p.subCategory s join s.parentCategory c "
                + "where i.itemId = :id and i.deleted = false and i.active = true and v.deleted = false and v.active = true "
                + "and p.deleted = false and p.active = true and p.approvalStatus = :approved and s.deleted = false and s.active = true and c.deleted = false and c.active = true", Long.class)
                .setParameter("id", itemId).setParameter("approved", ApprovalStatus.APPROVED).getSingleResult();
        if (ok == 0) {
            throw new CatalogException(ErrorCode.OUT_OF_STOCK, "An item in your order is no longer available.").withData(Map.of("itemId", itemId, "available", 0));
        }
    }


    /**
     *
     */
    private void move(UUID itemId, int delta, StockMovement.Reason reason, String key) {
        StockMovement m = new StockMovement();
        m.setItemId(itemId);
        m.setDelta(delta);
        m.setReason(reason);
        m.setRefKey(key);
        movementRepo.save(m);
    }


    /**
     * Merges the stock lines together
     * (if to stock line entry is given for the same item)
     */
    private static Map<UUID, Integer> merge(List<StockLine> lines) {
        Map<UUID, Integer> merged = new LinkedHashMap<>();
        lines.forEach(l -> merged.merge(l.itemId(), l.quantity(), Integer::sum));
        return merged;
    }


    /**
     *
     */
    private static StockDtos.ReserveResult result(String ref, Collection<StockReservation> rs, LocalDateTime expires) {
        return new StockDtos.ReserveResult(ref, rs.stream().map(r -> new StockLine(r.getItemId(), r.getQuantity())).toList(), expires);
    }
}
